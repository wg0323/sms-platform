package com.company.sms.module.send.guard;

import com.company.sms.common.ErrorCode;

public record GuardResult(boolean allowed, ErrorCode denyCode) {

    public static GuardResult ok() {
        return new GuardResult(true, null);
    }

    public static GuardResult deny(ErrorCode code) {
        return new GuardResult(false, code);
    }
}
