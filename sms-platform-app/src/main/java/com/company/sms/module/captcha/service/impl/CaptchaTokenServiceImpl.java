package com.company.sms.module.captcha.service.impl;

import com.company.sms.module.captcha.service.CaptchaTokenService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Service
public class CaptchaTokenServiceImpl implements CaptchaTokenService {

    private final StringRedisTemplate redis;
    private final DefaultRedisScript<Long> consumeScript;
    private final long ttlSeconds;

    @Autowired
    public CaptchaTokenServiceImpl(StringRedisTemplate redis,
                               @Value("${sms.captcha.token-ttl-seconds}") long ttlSeconds) {
        this.redis = redis;
        this.ttlSeconds = ttlSeconds;
        this.consumeScript = new DefaultRedisScript<>();
        this.consumeScript.setLocation(new ClassPathResource("lua/captcha_consume.lua"));
        this.consumeScript.setResultType(Long.class);
    }

    CaptchaTokenServiceImpl(StringRedisTemplate redis, DefaultRedisScript<Long> script, long ttlSeconds) {
        this.redis = redis;
        this.consumeScript = script;
        this.ttlSeconds = ttlSeconds;
    }

    @Override
    public String issue(long appId, String phoneHash, String scene) {
        String token = UUID.randomUUID().toString();
        redis.opsForValue().set("ct:" + token, appId + "|" + phoneHash + "|" + scene,
            Duration.ofSeconds(ttlSeconds));
        return token;
    }

    @Override
    public boolean consume(long appId, String phoneHash, String scene, String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        Long result = redis.execute(consumeScript, List.of("ct:" + token),
            appId + "|" + phoneHash + "|" + scene);
        return result != null && result == 1L;
    }
}
