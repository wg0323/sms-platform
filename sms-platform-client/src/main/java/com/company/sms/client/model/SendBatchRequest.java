package com.company.sms.client.model;

import java.util.List;

public class SendBatchRequest {

    public final String requestId;
    public final String templateId;
    public final List<BatchTarget> targets;

    public SendBatchRequest(String requestId, String templateId, List<BatchTarget> targets) {
        this.requestId = requestId;
        this.templateId = templateId;
        this.targets = targets;
    }
}
