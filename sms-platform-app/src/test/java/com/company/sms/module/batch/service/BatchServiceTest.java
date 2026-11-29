package com.company.sms.module.batch.service;
import com.company.sms.module.batch.service.BatchService;
import com.company.sms.module.batch.service.impl.BatchServiceImpl;

import com.company.sms.module.batch.mapper.BatchMapper;
import com.company.sms.module.batch.model.*;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.PhoneTools;
import com.company.sms.common.model.SmsType;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.blacklist.service.BlacklistService;
import com.company.sms.module.send.guard.*;
import com.company.sms.module.send.mapper.SendRecordMapper;
import com.company.sms.module.send.model.SmsSendRecord;
import com.company.sms.module.template.model.SmsTemplate;
import com.company.sms.module.template.service.TemplateService;
import com.company.sms.infra.crypto.SecretCipher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BatchServiceTest {

    private final TemplateService templates = mock(TemplateService.class);
    private final BlacklistService blacklist = mock(BlacklistService.class);
    private final FrequencyGuard freq = mock(FrequencyGuard.class);
    private final BatchMapper batches = mock(BatchMapper.class);
    private final SendRecordMapper records = mock(SendRecordMapper.class);
    private final SecretCipher cipher = new SecretCipher(
        java.util.Base64.getEncoder().encodeToString(new byte[32]));
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T02:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private BatchService service;
    private SmsApp app;
    private SmsTemplate template;

    @BeforeEach
    void setUp() {
        service = new BatchServiceImpl(templates, blacklist, freq, batches, records, cipher,
            clock, "pepper", 8, 21);
        app = new SmsApp();
        app.id = 1L;
        app.qpsLimit = 50;
        app.quotaMarketingDaily = 1000;
        app.quotaNotifyDaily = 1000;
        app.quotaVerifyDaily = 1000;
        template = new SmsTemplate();
        template.id = 5L;
        template.appId = 1L;
        template.type = "MARKETING";
        template.status = 1;
        template.content = "活动{name}";
        when(templates.requireEnabled(1L, 5L)).thenReturn(template);
        when(freq.check(any())).thenReturn(GuardResult.ok());
        when(batches.findByRequest(1L, "r1")).thenReturn(null);
        when(batches.insert(any())).thenAnswer(inv -> {
            ((SmsBatch) inv.getArgument(0)).id = 1L;
            return 1;
        });
        when(records.insert(any())).thenAnswer(inv -> {
            ((SmsSendRecord) inv.getArgument(0)).id = 1L;
            return 1;
        });
    }

    @Test
    void invalid_phone_and_blacklisted_are_rejected_without_stopping_batch() {
        String blockedHash = PhoneTools.hash("13800001235", "pepper");
        when(blacklist.isBlocked(1L, blockedHash, SmsType.MARKETING)).thenReturn(true);

        BatchView v = service.create(app, new BatchCreateCommand("r1", "5", List.of(
            new BatchTarget("13800001234", Map.of()),
            new BatchTarget("13800001235", Map.of()),
            new BatchTarget("123", Map.of()))));

        assertThat(v.total()).isEqualTo(3);
        assertThat(v.rejected()).isEqualTo(2);
        assertThat(v.accepted()).isEqualTo(1);
        verify(records, times(2)).insert(argThat(r -> "REJECTED".equals(r.status)));
        verify(records, times(1)).insert(argThat(r -> "PENDING".equals(r.status)));
    }

    @Test
    void marketing_batch_outside_window_waits() {
        Clock night = Clock.fixed(Instant.parse("2026-11-28T15:00:00Z"), ZoneId.of("Asia/Shanghai"));
        BatchService nightService = new BatchServiceImpl(templates, blacklist, freq, batches, records, cipher,
            night, "pepper", 8, 21);
        BatchView v = nightService.create(app, new BatchCreateCommand("r1", "5",
            List.of(new BatchTarget("13800001234", Map.of()))));
        assertThat(v.status()).isEqualTo("WAITING");
    }

    @Test
    void verify_type_batch_is_not_allowed() {
        template.type = "VERIFY";
        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                service.create(app, new BatchCreateCommand("r1", "5", List.of(
                    new BatchTarget("13800001234", Map.of())))))
            .extracting("code").isEqualTo(ErrorCode.PARAM_INVALID);
    }
}
