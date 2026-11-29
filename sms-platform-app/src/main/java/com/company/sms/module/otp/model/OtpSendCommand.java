package com.company.sms.module.otp.model;

public record OtpSendCommand(String requestId, String phone, String templateId, String scene,
                             String captchaToken, String requestIp) {
}
