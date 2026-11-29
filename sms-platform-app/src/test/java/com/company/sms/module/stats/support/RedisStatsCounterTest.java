package com.company.sms.module.stats.support;

import com.company.sms.common.model.SmsType;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RedisStatsCounterTest {

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> ops = mock(ValueOperations.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T02:00:00Z"), ZoneId.of("Asia/Shanghai"));
    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private RedisStatsCounter counter;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.increment(anyString())).thenReturn(1L);
        counter = new RedisStatsCounter(redis, clock, registry);
    }

    @Test
    void accepted_increments_daily_key_with_ttl_and_metric() {
        counter.onAccepted(1L, SmsType.VERIFY);

        verify(ops).increment("stat:d:20261128:1:VERIFY:accepted");
        verify(redis).expire(eq("stat:d:20261128:1:VERIFY:accepted"), eq(Duration.ofDays(35)));
        org.assertj.core.api.Assertions.assertThat(
            registry.get("sms_send_total").tags("type", "VERIFY", "result", "accepted")
                .counter().count()).isEqualTo(1.0);
    }

    @Test
    void terminal_success_and_failure_use_separate_buckets() {
        counter.onTerminal(1L, SmsType.MARKETING, true);
        counter.onTerminal(1L, SmsType.MARKETING, false);

        verify(ops).increment("stat:d:20261128:1:MARKETING:success");
        verify(ops).increment("stat:d:20261128:1:MARKETING:failed");
    }
}
