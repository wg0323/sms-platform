package com.company.sms.module.send.service;
import com.company.sms.module.send.service.SendService;
import com.company.sms.module.send.service.impl.SendServiceImpl;
import com.company.sms.module.send.mapper.SendRecordMapper;
import com.company.sms.module.send.model.SendRequest;
import com.company.sms.module.send.model.SendOutcome;
import com.company.sms.module.send.model.SmsSendRecord;

import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.PhoneTools;
import com.company.sms.common.model.*;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.blacklist.service.BlacklistService;
import com.company.sms.module.captcha.service.CaptchaTokenService;
import com.company.sms.module.send.guard.*;
import com.company.sms.module.send.model.RouteTarget;
import com.company.sms.module.send.service.RoutingService;
import com.company.sms.module.template.model.SmsTemplate;
import com.company.sms.module.template.service.TemplateService;
import com.company.sms.infra.crypto.SecretCipher;
import com.company.sms.module.channel.spi.SmsChannelAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

import java.util.*;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SendServiceTest {

    private final TemplateService templates = mock(TemplateService.class);
    private final RoutingService routing = mock(RoutingService.class);
    private final BlacklistService blacklist = mock(BlacklistService.class);
    private final FrequencyGuard freq = mock(FrequencyGuard.class);
    private final CaptchaTokenService captchaTokens = mock(CaptchaTokenService.class);
    private final SendRecordMapper records = mock(SendRecordMapper.class);
    private final SecretCipher cipher = new SecretCipher(Base64.getEncoder().encodeToString(new byte[32]));
    private final SmsChannelAdapter aliyun = mock(SmsChannelAdapter.class);
    private final SmsChannelAdapter juhe = mock(SmsChannelAdapter.class);
    private SendService service;
    private SmsApp app;

    @BeforeEach
    void setUp() {
        when(aliyun.provider()).thenReturn(Provider.ALIYUN);
        when(juhe.provider()).thenReturn(Provider.JUHE);
        service = new SendServiceImpl(templates, routing, blacklist, freq, captchaTokens, records,
            List.of(aliyun, juhe), cipher, "pepper", Optional.empty());
        app = new SmsApp();
        app.id = 1L;
        app.qpsLimit = 50;
        app.captchaMode = "REQUIRED";
        app.quotaVerifyDaily = 100;
        app.quotaNotifyDaily = 100;
        app.quotaMarketingDaily = 100;
        SmsTemplate t = new SmsTemplate();
        t.id = 5L;
        t.appId = 1L;
        t.type = "VERIFY";
        t.status = 1;
        t.content = "验证码{code}";
        when(templates.requireEnabled(1L, 5L)).thenReturn(t);
        when(freq.check(any())).thenReturn(GuardResult.ok());
        when(records.insert(any())).thenAnswer(inv -> {
            SmsSendRecord r = inv.getArgument(0);
            r.id = 100L;
            return 1;
        });
        when(captchaTokens.consume(eq(1L), anyString(), eq("login"), eq("tk"))).thenReturn(true);
    }

    private SendRequest req(String captchaToken) {
        return new SendRequest("req-1", "13800001234", "5", Map.of("code", "123456"),
            "login", captchaToken, "127.0.0.1");
    }

    @Test
    void required_captcha_without_token_is_rejected_with_42302() {
        assertThatThrownBy(() -> service.send(app, req(null)))
            .isInstanceOf(BizException.class)
            .extracting("code").isEqualTo(ErrorCode.TOKEN_INVALID);
    }

    @Test
    void blacklisted_phone_is_rejected_with_40301() {
        when(blacklist.isBlocked(eq(1L), anyString(), eq(SmsType.VERIFY))).thenReturn(true);
        assertThatThrownBy(() -> service.send(app, req("tk")))
            .isInstanceOf(BizException.class)
            .extracting("code").isEqualTo(ErrorCode.BLACKLISTED);
    }

    @Test
    void frequency_deny_code_is_propagated() {
        when(freq.check(any())).thenReturn(GuardResult.deny(ErrorCode.FREQ_INTERVAL));
        assertThatThrownBy(() -> service.send(app, req("tk")))
            .extracting("code").isEqualTo(ErrorCode.FREQ_INTERVAL);
    }

    @Test
    void retryable_failure_fails_over_to_second_channel() {
        when(routing.candidates(app, 5L)).thenReturn(List.of(
            new RouteTarget(11L, Provider.ALIYUN, Map.of(), "SMS_1", "签名A"),
            new RouteTarget(12L, Provider.JUHE, Map.of(), "tpl-1", "签名B")));
        when(aliyun.send(any(), any())).thenReturn(
            new SendResult(false, null, ProviderErrorCode.TIMEOUT, "timeout"));
        when(juhe.send(any(), any())).thenReturn(
            new SendResult(true, "j-9001", ProviderErrorCode.SUCCESS, null));

        SendOutcome out = service.send(app, req("tk"));

        assertThat(out.status()).isEqualTo("ACCEPTED");
        verify(records).markAccepted(eq(100L), eq(12L), eq("j-9001"));
        verify(captchaTokens).consume(eq(1L), anyString(), eq("login"), eq("tk"));
    }

    @Test
    void non_retryable_failure_marks_failed_and_throws_50001() {
        when(routing.candidates(app, 5L)).thenReturn(List.of(
            new RouteTarget(11L, Provider.ALIYUN, Map.of(), "SMS_1", "签名A")));
        when(aliyun.send(any(), any())).thenReturn(
            new SendResult(false, null, ProviderErrorCode.TEMPLATE_ERROR, "tpl invalid"));

        assertThatThrownBy(() -> service.send(app, req("tk")))
            .isInstanceOf(BizException.class)
            .extracting("code").isEqualTo(ErrorCode.CHANNEL_UNAVAILABLE);
        verify(records).markFailed(eq(100L), eq("TEMPLATE_ERROR"), anyString());
    }

    @Test
    void duplicate_request_returns_first_outcome() {
        SmsSendRecord existing = new SmsSendRecord();
        existing.messageId = "M0";
        existing.requestId = "req-1";
        existing.appId = 1L;
        existing.templateId = 5L;
        existing.phoneHash = PhoneTools.hash("13800001234", "pepper");
        existing.params = "{\"code\":\"123456\"}";
        existing.status = "ACCEPTED";
        doThrow(new DuplicateKeyException("dup")).when(records).insert(any());
        when(records.findByRequest(1L, "req-1")).thenReturn(null, existing);

        SendOutcome outcome = service.send(app, req("tk"));

        assertThat(outcome.messageId()).isEqualTo("M0");
        assertThat(outcome.status()).isEqualTo("ACCEPTED");
    }
}
