package com.company.sms.otp.vo;

import com.company.sms.common.ErrorCode;

public record VerifyResultVO(boolean ok, ErrorCode errorCode, int remainingAttempts) {
}
