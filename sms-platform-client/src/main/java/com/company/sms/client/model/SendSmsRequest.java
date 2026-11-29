package com.company.sms.client.model;

import java.util.Map;

public class SendSmsRequest {

    public final String requestId;
    public final String phone;
    public final String templateId;
    public final Map<String, String> params;
    public final String scene;
    public final String captchaToken;

    public SendSmsRequest(String requestId, String phone, String templateId,
                          Map<String, String> params, String scene, String captchaToken) {
        this.requestId = requestId;
        this.phone = phone;
        this.templateId = templateId;
        this.params = params;
        this.scene = scene;
        this.captchaToken = captchaToken;
    }
}
