package com.company.sms.module.callback.job;

import com.company.sms.module.callback.support.CallbackSigner;
import com.company.sms.module.callback.support.WebhookClient;
import com.company.sms.module.app.service.AppService;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.send.mapper.SendRecordMapper;
import com.company.sms.module.send.model.SmsSendRecord;
import com.company.sms.infra.crypto.SecretCipher;
import com.fasterxml.jackson.databind.ObjectMapper;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class CallbackJob {

    private static final Logger log = LoggerFactory.getLogger(CallbackJob.class);
    private static final long[] RETRY_SECONDS = {60, 300, 1800, 7200, 21600};
    private static final int BATCH_SIZE = 50;

    private final SendRecordMapper records;
    private final AppService appService;
    private final WebhookClient webhook;
    private final SecretCipher cipher;
    private final ObjectMapper json;
    private final Clock clock;

    @Scheduled(fixedDelay = 30_000)
    @SchedulerLock(name = "businessCallback", lockAtMostFor = "15m")
    public void run() {
        List<SmsSendRecord> due = records.dueCallbacks(BATCH_SIZE);
        for (SmsSendRecord record : due) {
            try {
                handle(record);
            } catch (Exception e) {
                log.warn("callback failed for record {}", record.id, e);
                scheduleRetry(record, record.callbackRetries + 1);
            }
        }
    }

    private void handle(SmsSendRecord record) {
        SmsApp app = appService.requireById(record.appId);
        if (app.callbackUrl == null || app.callbackUrl.isBlank()
            || app.callbackSecretEnc == null || app.callbackSecretEnc.isBlank()) {
            records.updateCallback(record.id, "SKIPPED", record.callbackRetries, null, null);
            return;
        }
        String body = payload(record);
        String timestamp = String.valueOf(clock.millis());
        String sign = CallbackSigner.sign(cipher.decrypt(app.callbackSecretEnc), timestamp, body);
        boolean ok = webhook.post(app.callbackUrl, body, timestamp, sign);
        int retries = record.callbackRetries + 1;
        if (ok) {
            records.updateCallback(record.id, "SUCCESS", retries, null, LocalDateTime.now(clock));
        } else {
            scheduleRetry(record, retries);
        }
    }

    private void scheduleRetry(SmsSendRecord record, int retries) {
        if (retries >= RETRY_SECONDS.length) {
            records.updateCallback(record.id, "FAILED", retries, null, null);
            return;
        }
        records.updateCallback(record.id, "PENDING", retries,
            LocalDateTime.now(clock).plusSeconds(RETRY_SECONDS[retries - 1]), null);
    }

    private String payload(SmsSendRecord record) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("messageId", record.messageId);
        body.put("requestId", record.requestId);
        body.put("phoneMask", record.phoneMask);
        body.put("status", record.status);
        body.put("providerMsgId", record.providerMsgId);
        body.put("errorCode", record.errorCode);
        body.put("timestamp", clock.millis());
        try {
            return json.writeValueAsString(body);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
