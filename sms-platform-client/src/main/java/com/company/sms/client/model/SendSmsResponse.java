package com.company.sms.client.model;

public class SendSmsResponse {

    public final String messageId;
    public final String status;

    public SendSmsResponse(String messageId, String status) {
        this.messageId = messageId;
        this.status = status;
    }
}
