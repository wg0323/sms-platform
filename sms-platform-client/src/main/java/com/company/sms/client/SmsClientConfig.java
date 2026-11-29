package com.company.sms.client;

public class SmsClientConfig {

    public final String baseUrl;
    public final String appKey;
    public final String appSecret;

    public SmsClientConfig(String baseUrl, String appKey, String appSecret) {
        this.baseUrl = baseUrl;
        this.appKey = appKey;
        this.appSecret = appSecret;
    }
}
