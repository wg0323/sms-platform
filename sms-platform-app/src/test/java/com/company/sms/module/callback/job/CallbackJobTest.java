package com.company.sms.module.callback.job;

import com.company.sms.module.callback.support.WebhookClient;
import com.company.sms.module.app.service.AppService;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.send.model.SmsSendRecord;
import com.company.sms.module.send.mapper.SendRecordMapper;
import com.company.sms.infra.crypto.SecretCipher;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.Base64;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CallbackJobTest {

    private final SendRecordMapper records = mock(SendRecordMapper.class);
    private final AppService appService = mock(AppService.class);
    private final WebhookClient webhook = mock(WebhookClient.class);
    private final SecretCipher cipher = new SecretCipher(Base64.getEncoder().encodeToString(new byte[32]));
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T02:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private CallbackJob job;
    private SmsSendRecord record;
    private SmsApp app;

    @BeforeEach
    void setUp() {
        job = new CallbackJob(records, appService, webhook, cipher, new ObjectMapper(), clock);
        record = new SmsSendRecord();
        record.id = 7L;
        record.appId = 1L;
        record.messageId = "M1";
        record.requestId = "r1";
        record.phoneMask = "138****1234";
        record.status = "SUCCESS";
        record.callbackRetries = 0;
        app = new SmsApp();
        app.id = 1L;
        app.callbackUrl = "https://biz/callback";
        app.callbackSecretEnc = cipher.encrypt("csec");
        when(records.dueCallbacks(50)).thenReturn(List.of(record));
        when(appService.requireById(1L)).thenReturn(app);
    }

    @Test
    void success_marks_callback_success() {
        when(webhook.post(anyString(), anyString(), anyString(), anyString())).thenReturn(true);
        job.run();
        verify(records).updateCallback(eq(7L), eq("SUCCESS"), eq(1),
            eq(null), any(LocalDateTime.class));
    }

    @Test
    void failure_schedules_next_retry_per_schedule() {
        when(webhook.post(anyString(), anyString(), anyString(), anyString())).thenReturn(false);
        job.run();
        verify(records).updateCallback(eq(7L), eq("PENDING"), eq(1),
            eq(LocalDateTime.now(clock).plusSeconds(60)), eq(null));
    }

    @Test
    void fifth_failure_marks_callback_failed() {
        record.callbackRetries = 4;
        when(webhook.post(anyString(), anyString(), anyString(), anyString())).thenReturn(false);
        job.run();
        verify(records).updateCallback(eq(7L), eq("FAILED"), eq(5), eq(null), eq(null));
    }
}
