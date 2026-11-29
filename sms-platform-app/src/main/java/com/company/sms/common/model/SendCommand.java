package com.company.sms.common.model;

import java.util.Map;

public record SendCommand(String messageId, String phone, String vendorTemplateId,
                          String signName, Map<String, String> params) {
}
