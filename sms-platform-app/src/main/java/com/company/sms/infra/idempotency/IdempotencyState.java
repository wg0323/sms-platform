package com.company.sms.infra.idempotency;

public enum IdempotencyState {
    FIRST_TIME, DUPLICATE, CONFLICT, PAYLOAD_MISMATCH, RESULT_TOO_LARGE
}
