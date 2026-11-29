package com.company.sms.common;

public class BizException extends RuntimeException {

    public final ErrorCode code;

    public BizException(ErrorCode code) {
        this(code, code.defaultMessage);
    }

    public BizException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }
}
