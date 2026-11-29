package com.company.sms.common.model;

public enum ProviderErrorCode {
    SUCCESS,
    TIMEOUT,
    RATE_LIMIT,
    INVALID_PHONE,
    TEMPLATE_ERROR,
    SIGN_ERROR,
    BALANCE_INSUFFICIENT,
    SERVER_ERROR,
    UNKNOWN
}
