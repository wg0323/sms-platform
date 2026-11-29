package com.company.sms.module.batch.model;

import java.util.List;

public record BatchCreateCommand(String requestId, String templateId, List<BatchTarget> targets) {
}
