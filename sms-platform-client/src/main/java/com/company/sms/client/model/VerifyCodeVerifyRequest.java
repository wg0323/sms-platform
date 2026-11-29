package com.company.sms.client.model;

public class VerifyCodeVerifyRequest {

    public final String phone;
    public final String scene;
    public final String code;

    public VerifyCodeVerifyRequest(String phone, String scene, String code) {
        this.phone = phone;
        this.scene = scene;
        this.code = code;
    }
}
