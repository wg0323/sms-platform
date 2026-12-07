package com.company.sms.batch.dto;

import java.util.Map;

public record BatchTarget(String phone, Map<String, String> params) {
}
