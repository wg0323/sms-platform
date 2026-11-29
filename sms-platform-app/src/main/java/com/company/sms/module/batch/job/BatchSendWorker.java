package com.company.sms.module.batch.job;

import com.company.sms.module.batch.mapper.BatchMapper;
import com.company.sms.module.batch.model.SmsBatch;
import com.company.sms.module.app.service.AppService;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.callback.support.CallbackSigner;
import com.company.sms.module.callback.support.WebhookClient;
import com.company.sms.module.send.mapper.SendRecordMapper;
import com.company.sms.module.send.service.SendService;
import com.company.sms.module.send.model.SendStatusTotals;
import com.company.sms.module.send.model.SmsSendRecord;
import com.company.sms.infra.crypto.SecretCipher;
import com.fasterxml.jackson.databind.ObjectMapper;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class BatchSendWorker {

    private static final Logger log = LoggerFactory.getLogger(BatchSendWorker.class);
    private static final int CLAIM_BATCH = 100;
    private static final int ERROR_MSG_MAX = 255;

    private final BatchMapper batches;
    private final SendRecordMapper records;
    private final AppService appService;
    private final SendService sendService;
    private final WebhookClient webhook;
    private final SecretCipher cipher;
    private final ObjectMapper json;
    private final Clock clock;
    private final int windowStart;
    private final int windowEnd;

    public BatchSendWorker(BatchMapper batches, SendRecordMapper records, AppService appService,
                           SendService sendService, WebhookClient webhook, SecretCipher cipher,
                           ObjectMapper json, Clock clock,
                           @Value("${sms.limits.marketing-window-start}") int windowStart,
                           @Value("${sms.limits.marketing-window-end}") int windowEnd) {
        this.batches = batches;
        this.records = records;
        this.appService = appService;
        this.sendService = sendService;
        this.webhook = webhook;
        this.cipher = cipher;
        this.json = json;
        this.clock = clock;
        this.windowStart = windowStart;
        this.windowEnd = windowEnd;
    }

    @Scheduled(fixedDelay = 2_000)
    @SchedulerLock(name = "batchSendWorker", lockAtMostFor = "2m")
    public void run() {
        for (SmsBatch batch : batches.activeBatches()) {
            if ("WAITING".equals(batch.status)) {
                if (!inWindow(batch.type)) {
                    continue;
                }
                batches.start(batch.id);
            }
            dispatchPending(batch);
            if (records.countPendingByBatch(batch.batchId) == 0) {
                batches.finish(batch.id);
                sendBatchSummary(batch);
            }
        }
    }

    private void dispatchPending(SmsBatch batch) {
        for (SmsSendRecord record : records.batchPending(batch.batchId, CLAIM_BATCH)) {
            if (records.claim(record.id) != 1) {
                continue;
            }
            try {
                sendService.dispatchExisting(appService.requireById(record.appId), record);
            } catch (RuntimeException e) {
                log.warn("batch dispatch failed for record {}", record.id, e);
                String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                records.markFailed(record.id, "DISPATCH_ERROR",
                    message.length() > ERROR_MSG_MAX ? message.substring(0, ERROR_MSG_MAX) : message);
            }
        }
    }

    private void sendBatchSummary(SmsBatch batch) {
        try {
            SmsApp app = appService.requireById(batch.appId);
            if (app.callbackUrl == null || app.callbackUrl.isBlank()
                || app.callbackSecretEnc == null || app.callbackSecretEnc.isBlank()) {
                return;
            }
            SendStatusTotals totals = records.statusTotals(batch.batchId);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("batchId", batch.batchId);
            body.put("total", nvl(batch.totalCount));
            body.put("accepted", nvl(batch.acceptedCount));
            body.put("rejected", nvl(batch.rejectedCount));
            body.put("success", totals == null ? 0 : nvl(totals.success));
            body.put("failed", totals == null ? 0 : nvl(totals.failed));
            body.put("expired", totals == null ? 0 : nvl(totals.expired));
            body.put("timestamp", clock.millis());
            String payload = json.writeValueAsString(body);
            String timestamp = String.valueOf(clock.millis());
            String sign = CallbackSigner.sign(cipher.decrypt(app.callbackSecretEnc), timestamp, payload);
            webhook.post(app.callbackUrl, payload, timestamp, sign);
        } catch (Exception e) {
            log.warn("batch summary callback failed for {}", batch.batchId, e);
        }
    }

    private boolean inWindow(String type) {
        if (!"MARKETING".equals(type)) {
            return true;
        }
        int hour = LocalTime.now(clock).getHour();
        return hour >= windowStart && hour < windowEnd;
    }

    private int nvl(Integer value) {
        return value == null ? 0 : value;
    }
}
