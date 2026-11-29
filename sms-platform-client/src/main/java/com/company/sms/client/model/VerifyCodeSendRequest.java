package com.company.sms.client.model;

public class VerifyCodeSendRequest {

    public final String requestId;
    public final String phone;
    public final String templateId;
    public final String scene;
    public final String captchaToken;

    public VerifyCodeSendRequest(String requestId, String phone, String templateId,
                                 String scene, String captchaToken) {
        this.requestId = requestId;
        this.phone = phone;
        this.templateId = templateId;
        this.scene = scene;
        this.captchaToken = captchaToken;
    }
}
