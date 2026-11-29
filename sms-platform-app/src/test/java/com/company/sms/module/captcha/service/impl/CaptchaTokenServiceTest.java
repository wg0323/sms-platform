package com.company.sms.module.captcha.service.impl;

import com.company.sms.module.captcha.service.CaptchaTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CaptchaTokenServiceTest {

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> ops = mock(ValueOperations.class);
    private final DefaultRedisScript<Long> consumeScript = mock(DefaultRedisScript.class);
    private CaptchaTokenService service;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(ops);
        service = new CaptchaTokenServiceImpl(redis, consumeScript, 120);
    }

    @Test
    void issue_stores_bound_value_with_ttl() {
        String token = service.issue(1L, "ph", "login");
        assertThat(token).hasSize(36);
        verify(ops).set(eq("ct:" + token), eq("1|ph|login"), eq(Duration.ofSeconds(120)));
    }

    @Test
    void consume_is_atomic_and_returns_false_when_mismatch() {
        when(redis.execute(eq(consumeScript), anyList(), any(Object[].class))).thenReturn(0L);
        assertThat(service.consume(1L, "ph", "login", "tok")).isFalse();
        when(redis.execute(eq(consumeScript), anyList(), any(Object[].class))).thenReturn(1L);
        assertThat(service.consume(1L, "ph", "login", "tok")).isTrue();
    }

    @Test
    void consume_passes_expected_value_to_lua() {
        service.consume(2L, "ph2", "register", "token-x");
        verify(redis).execute(eq(consumeScript), eq(List.of("ct:token-x")), eq("2|ph2|register"));
    }
}
