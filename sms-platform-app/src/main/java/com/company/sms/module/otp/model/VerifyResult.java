package com.company.sms.module.otp.model;

import com.company.sms.common.ErrorCode;

public record VerifyResult(boolean ok, ErrorCode errorCode, int remainingAttempts) {
}
