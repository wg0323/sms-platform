package com.company.sms.module.send.guard;

import com.company.sms.common.ErrorCode;
import com.company.sms.common.model.SmsType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class RedisFrequencyGuard implements FrequencyGuard {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final DateTimeFormatter WEEK = DateTimeFormatter.ofPattern("yyyy-ww");

    private final StringRedisTemplate redis;
    private final DefaultRedisScript<Long> qpsScript;
    private final Clock clock;
    private final int verifyIntervalSeconds;
    private final int verifyDailyPerApp;
    private final int verifyGlobalDaily;
    private final int notifyDailyPerApp;
    private final int marketingDaily;
    private final int marketingWeekly;

    public RedisFrequencyGuard(StringRedisTemplate redis, DefaultRedisScript<Long> qpsScript, Clock clock,
                               @Value("${sms.limits.verify-interval-seconds}") int verifyIntervalSeconds,
                               @Value("${sms.limits.verify-daily-per-app}") int verifyDailyPerApp,
                               @Value("${sms.limits.verify-global-daily}") int verifyGlobalDaily,
                               @Value("${sms.limits.notify-daily-per-app}") int notifyDailyPerApp,
                               @Value("${sms.limits.marketing-daily}") int marketingDaily,
                               @Value("${sms.limits.marketing-weekly}") int marketingWeekly) {
        this.redis = redis;
        this.qpsScript = qpsScript;
        this.clock = clock;
        this.verifyIntervalSeconds = verifyIntervalSeconds;
        this.verifyDailyPerApp = verifyDailyPerApp;
        this.verifyGlobalDaily = verifyGlobalDaily;
        this.notifyDailyPerApp = notifyDailyPerApp;
        this.marketingDaily = marketingDaily;
        this.marketingWeekly = marketingWeekly;
    }

    @Override
    public GuardResult check(GuardContext context) {
        String day = LocalDate.now(clock).format(DAY);
        if (context.qpsLimit() > 0) {
            Long allowed = redis.execute(qpsScript, List.of("freq:tb:" + context.appId()),
                String.valueOf(context.qpsLimit()), String.valueOf(context.qpsLimit()));
            if (allowed == null || allowed == 0L) {
                return GuardResult.deny(ErrorCode.APP_QPS_EXCEEDED);
            }
        }
        if (context.type() == SmsType.VERIFY) {
            Boolean fresh = redis.opsForValue().setIfAbsent(
                "freq:iv:" + context.appId() + ":" + context.scene() + ":" + context.phoneHash(),
                "1", Duration.ofSeconds(verifyIntervalSeconds));
            if (!Boolean.TRUE.equals(fresh)) {
                return GuardResult.deny(ErrorCode.FREQ_INTERVAL);
            }
        }
        switch (context.type()) {
            case VERIFY -> {
                long perApp = incr("freq:d:pa:" + context.appId() + ":" + context.scene()
                    + ":" + context.phoneHash() + ":" + day);
                if (perApp > verifyDailyPerApp) {
                    return GuardResult.deny(ErrorCode.PHONE_DAILY_LIMIT);
                }
                long global = incr("freq:d:pg:" + context.phoneHash() + ":" + day);
                if (global > verifyGlobalDaily) {
                    return GuardResult.deny(ErrorCode.GLOBAL_LIMIT);
                }
            }
            case NOTIFY -> {
                long perApp = incr("freq:d:pa:" + context.appId() + ":" + context.scene()
                    + ":" + context.phoneHash() + ":" + day);
                if (perApp > notifyDailyPerApp) {
                    return GuardResult.deny(ErrorCode.PHONE_DAILY_LIMIT);
                }
            }
            case MARKETING -> {
                long daily = incr("freq:d:m:" + context.appId() + ":" + context.phoneHash() + ":" + day);
                if (daily > marketingDaily) {
                    return GuardResult.deny(ErrorCode.PHONE_DAILY_LIMIT);
                }
                String week = LocalDate.now(clock).format(WEEK);
                long weekly = incr("freq:w:m:" + context.appId() + ":" + context.phoneHash() + ":" + week);
                if (weekly > marketingWeekly) {
                    return GuardResult.deny(ErrorCode.PHONE_DAILY_LIMIT);
                }
            }
        }
        long used = incr("freq:q:" + context.appId() + ":" + context.type().name() + ":" + day);
        // 日配额 0 表示不限
        if (context.dailyQuota() > 0 && used > context.dailyQuota()) {
            return GuardResult.deny(ErrorCode.APP_QUOTA_EXCEEDED);
        }
        return GuardResult.ok();
    }

    private long incr(String key) {
        Long value = redis.opsForValue().increment(key);
        redis.expire(key, Duration.ofDays(35));
        return value == null ? Long.MAX_VALUE : value;
    }
}
