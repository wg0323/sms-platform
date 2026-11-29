package com.company.sms.module.stats.support;

import com.company.sms.common.model.SmsType;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Service
public class RedisStatsCounter implements StatsCounter {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Duration RETENTION = Duration.ofDays(35);

    private final StringRedisTemplate redis;
    private final Clock clock;
    private final MeterRegistry registry;

    public RedisStatsCounter(StringRedisTemplate redis, Clock clock, MeterRegistry registry) {
        this.redis = redis;
        this.clock = clock;
        this.registry = registry;
    }

    @Override
    public void onAccepted(long appId, SmsType type) {
        increment(appId, type, "accepted");
    }

    @Override
    public void onTerminal(long appId, SmsType type, boolean success) {
        increment(appId, type, success ? "success" : "failed");
    }

    private void increment(long appId, SmsType type, String bucket) {
        String key = "stat:d:" + LocalDate.now(clock).format(DAY) + ":" + appId + ":"
            + type.name() + ":" + bucket;
        redis.opsForValue().increment(key);
        redis.expire(key, RETENTION);
        Counter.builder("sms_send_total")
            .tag("type", type.name())
            .tag("result", bucket)
            .register(registry)
            .increment();
    }
}
