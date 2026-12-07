package com.company.sms.otp.dto;

public record OtpSendDTO(String requestId, String phone, String templateId, String scene,
                             String captchaToken, String requestIp) {
}
