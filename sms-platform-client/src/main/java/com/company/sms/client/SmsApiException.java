package com.company.sms.client;

public class SmsApiException extends RuntimeException {

    private final int code;

    public SmsApiException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
