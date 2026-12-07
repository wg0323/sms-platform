package com.company.sms.otp.service.impl;

import com.company.sms.common.ErrorCode;
import com.company.sms.common.enums.SmsType;
import com.company.sms.app.entity.SmsApp;
import com.company.sms.otp.mapper.VerifyRecordMapper;
import com.company.sms.otp.dto.*;
import com.company.sms.otp.entity.*;
import com.company.sms.otp.vo.*;
import com.company.sms.send.dto.*;
import com.company.sms.send.entity.*;
import com.company.sms.send.vo.*;
import com.company.sms.otp.service.OtpService;
import com.company.sms.send.service.SendService;
import com.company.sms.template.service.TemplateService;
import com.company.sms.framework.crypto.SecretCipher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.security.MessageDigest;
import java.time.*;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OtpServiceTest {

    private final SendService sendService = mock(SendService.class);
    private final TemplateService templates = mock(TemplateService.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> ops = mock(ValueOperations.class);
    @SuppressWarnings("unchecked")
    private final DefaultRedisScript<List> verify = mock(DefaultRedisScript.class);
    private final VerifyRecordMapper audit = mock(VerifyRecordMapper.class);
    private final SecretCipher cipher = new SecretCipher(Base64.getEncoder().encodeToString(new byte[32]));
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T02:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private OtpService service;
    private SmsApp app;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(ops);
        service = new OtpServiceImpl(sendService, templates, redis, verify,
            new com.fasterxml.jackson.databind.ObjectMapper(), audit, clock, cipher, "pepper", 300, 5);
        app = new SmsApp();
        app.id = 1L;
        app.captchaMode = "REQUIRED";
    }

    @Test
    void send_stores_hashed_code_and_delegates_to_pipeline() {
        when(sendService.send(eq(app), any())).thenReturn(new SendOutcomeVO("M1", "ACCEPTED"));

        service.send(app, new OtpSendDTO("r1", "13800001234", "5", "login", "tk", "127.0.0.1"));

        verify(templates).require(1L, 5L, SmsType.VERIFY);
        verify(ops).set(startsWith("otp:1:login:"), argThat(v -> !v.contains("\"code\"")),
            any(Duration.class));
        verify(sendService).send(eq(app), argThat(req -> req.params().containsKey("code")));
    }

    @Test
    void replay_request_returns_first_outcome_without_overwriting_code() {
        when(sendService.findReplay(1L, "r1", "13800001234", "5"))
            .thenReturn(Optional.of(new SendOutcomeVO("M0", "ACCEPTED")));

        SendOutcomeVO outcome = service.send(app,
            new OtpSendDTO("r1", "13800001234", "5", "login", "tk", "127.0.0.1"));

        assertThat(outcome.messageId()).isEqualTo("M0");
        verify(ops, never()).set(anyString(), anyString(), any(Duration.class));
        verify(sendService, never()).send(any(), any());
    }

    @Test
    void verify_success_consumes_key_and_audits() throws Exception {
        String stored = "{\"codeHash\":\"" + sha256("123456", "salt1") + "\",\"salt\":\"salt1\",\"attempts\":0}";
        when(ops.get(startsWith("otp:1:login:"))).thenReturn(stored);
        when(redis.execute(eq(verify), anyList(), any(Object[].class))).thenReturn(List.of(1L, 0L));

        VerifyResultVO result = service.verify(app, "13800001234", "login", "123456");

        assertThat(result.ok()).isTrue();
        verify(audit).insert(argThat(a -> "VERIFY".equals(a.action) && "OK".equals(a.result)));
    }

    @Test
    void wrong_code_reports_remaining_attempts() {
        String stored = "{\"codeHash\":\"" + sha256("123456", "s") + "\",\"salt\":\"s\",\"attempts\":1}";
        when(ops.get(startsWith("otp:1:login:"))).thenReturn(stored);
        when(redis.execute(eq(verify), anyList(), any(Object[].class))).thenReturn(List.of(-2L, 2L));

        VerifyResultVO result = service.verify(app, "13800001234", "login", "000000");

        assertThat(result.ok()).isFalse();
        assertThat(result.errorCode()).isEqualTo(ErrorCode.OTP_CODE_ERROR);
        assertThat(result.remainingAttempts()).isEqualTo(3);
        verify(audit).insert(argThat(a -> "VERIFY".equals(a.action) && "FAIL".equals(a.result)));
    }

    @Test
    void missing_key_reports_expired() {
        when(ops.get(anyString())).thenReturn(null);
        assertThat(service.verify(app, "13800001234", "login", "123456").errorCode())
            .isEqualTo(ErrorCode.OTP_EXPIRED);
    }

    @Test
    void locked_key_reports_locked() {
        String stored = "{\"codeHash\":\"" + sha256("123456", "s") + "\",\"salt\":\"s\",\"attempts\":4}";
        when(ops.get(startsWith("otp:1:login:"))).thenReturn(stored);
        when(redis.execute(eq(verify), anyList(), any(Object[].class))).thenReturn(List.of(-1L, 0L));

        VerifyResultVO result = service.verify(app, "13800001234", "login", "000000");

        assertThat(result.errorCode()).isEqualTo(ErrorCode.OTP_LOCKED);
        verify(audit).insert(argThat(a -> "VERIFY".equals(a.action) && "LOCKED".equals(a.result)));
    }

    private String sha256(String code, String salt) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest((code + ":" + salt).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
