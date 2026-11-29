package com.company.sms.module.send.model;

import java.util.Map;

public record SendRequest(String requestId, String phone, String templateId,
                          Map<String, String> params, String scene, String captchaToken,
                          String requestIp) {
}
