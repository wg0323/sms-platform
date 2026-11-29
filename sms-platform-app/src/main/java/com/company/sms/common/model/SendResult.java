package com.company.sms.common.model;

public record SendResult(boolean accepted, String providerMsgId,
                         ProviderErrorCode errorCode, String errorText) {

    public boolean retryable() {
        return errorCode == ProviderErrorCode.TIMEOUT
            || errorCode == ProviderErrorCode.RATE_LIMIT
            || errorCode == ProviderErrorCode.SERVER_ERROR;
    }
}
