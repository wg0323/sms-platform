package com.company.sms.module.send.guard;

import com.company.sms.common.ErrorCode;
import com.company.sms.common.model.SmsType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RedisFrequencyGuardTest {

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> ops = mock(ValueOperations.class);
    private final DefaultRedisScript<Long> lua = mock(DefaultRedisScript.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T02:00:00Z"), ZoneId.of("Asia/Shanghai"));

    private RedisFrequencyGuard guard;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(ops);
        when(redis.execute(eq(lua), anyList(), any(Object[].class))).thenReturn(1L);
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        when(ops.increment(anyString())).thenReturn(1L);
        guard = new RedisFrequencyGuard(redis, lua, clock, 60, 10, 15, 20, 1, 3);
    }

    @Test
    void interval_denies_when_setnx_fails() {
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(false);
        GuardResult result = guard.check(new GuardContext(1, SmsType.VERIFY, "ph", "login", 50, 100));
        assertThat(result.allowed()).isFalse();
        assertThat(result.denyCode()).isEqualTo(ErrorCode.FREQ_INTERVAL);
    }

    @Test
    void phone_daily_limit_denies_verify() {
        when(ops.increment(startsWith("freq:d:pa:"))).thenReturn(11L);
        GuardResult result = guard.check(new GuardContext(1, SmsType.VERIFY, "ph", "login", 50, 100));
        assertThat(result.denyCode()).isEqualTo(ErrorCode.PHONE_DAILY_LIMIT);
    }

    @Test
    void global_phone_limit_denies_across_apps() {
        when(ops.increment(startsWith("freq:d:pg:"))).thenReturn(16L);
        GuardResult result = guard.check(new GuardContext(1, SmsType.VERIFY, "ph", "login", 50, 100));
        assertThat(result.denyCode()).isEqualTo(ErrorCode.GLOBAL_LIMIT);
    }

    @Test
    void app_quota_denies() {
        when(ops.increment("freq:q:1:VERIFY:20261128")).thenReturn(101L);
        GuardResult result = guard.check(new GuardContext(1, SmsType.VERIFY, "ph", "login", 50, 100));
        assertThat(result.denyCode()).isEqualTo(ErrorCode.APP_QUOTA_EXCEEDED);
    }

    @Test
    void zero_daily_quota_means_unlimited() {
        when(ops.increment("freq:q:1:VERIFY:20261128")).thenReturn(999L);
        GuardResult result = guard.check(new GuardContext(1, SmsType.VERIFY, "ph", "login", 50, 0));
        assertThat(result.allowed()).isTrue();
    }

    @Test
    void qps_denies_when_lua_returns_zero() {
        when(redis.execute(eq(lua), anyList(), any(Object[].class))).thenReturn(0L);
        GuardResult result = guard.check(new GuardContext(1, SmsType.NOTIFY, "ph", "order", 50, 100));
        assertThat(result.denyCode()).isEqualTo(ErrorCode.APP_QPS_EXCEEDED);
    }
}
