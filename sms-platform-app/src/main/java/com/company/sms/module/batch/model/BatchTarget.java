package com.company.sms.module.batch.model;

import java.util.Map;

public record BatchTarget(String phone, Map<String, String> params) {
}
