package com.company.sms.module.captcha.support;

import com.anji.captcha.service.CaptchaCacheService;
import com.anji.captcha.service.impl.CaptchaServiceFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * AJ-Captcha 1.4.0 开源版只自带本地内存缓存；多实例部署与挑战/校验跨请求一致性
 * 需要共享存储，这里用项目 Redis 实现其 CaptchaCacheService SPI。
 */
@Component
public class RedisCaptchaCacheService implements CaptchaCacheService {

    private static final String TYPE = "redis";

    private final StringRedisTemplate redis;

    public RedisCaptchaCacheService(StringRedisTemplate redis) {
        this.redis = redis;
        CaptchaServiceFactory.cacheService.put(TYPE, this);
    }

    @Override
    public void set(String key, String value, long expiresInSeconds) {
        if (expiresInSeconds > 0) {
            redis.opsForValue().set(key, value, Duration.ofSeconds(expiresInSeconds));
        } else {
            redis.opsForValue().set(key, value);
        }
    }

    @Override
    public boolean exists(String key) {
        return Boolean.TRUE.equals(redis.hasKey(key));
    }

    @Override
    public void delete(String key) {
        redis.delete(key);
    }

    @Override
    public String get(String key) {
        return redis.opsForValue().get(key);
    }

    @Override
    public String type() {
        return TYPE;
    }

    @Override
    public Long increment(String key, long delta) {
        return redis.opsForValue().increment(key, delta);
    }

    @Override
    public void setExpire(String key, long expiresInSeconds) {
        redis.expire(key, Duration.ofSeconds(expiresInSeconds));
    }
}
