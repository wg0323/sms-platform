package com.company.sms.send.dto;

import java.util.Map;

public record SendRequestDTO(String requestId, String phone, String templateId,
                          Map<String, String> params, String scene, String captchaToken,
                          String requestIp) {
}
