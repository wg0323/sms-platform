package com.company.sms.captcha.service;

public interface CaptchaTokenService {

    String issue(long appId, String phoneHash, String scene);

    boolean consume(long appId, String phoneHash, String scene, String token);
}
