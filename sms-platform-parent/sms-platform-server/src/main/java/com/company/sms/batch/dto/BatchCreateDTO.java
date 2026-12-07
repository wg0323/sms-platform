package com.company.sms.batch.dto;

import java.util.List;

public record BatchCreateDTO(String requestId, String templateId, List<BatchTarget> targets) {
}
