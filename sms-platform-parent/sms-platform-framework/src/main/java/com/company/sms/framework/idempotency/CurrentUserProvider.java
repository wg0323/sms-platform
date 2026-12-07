package com.company.sms.framework.idempotency;

public interface CurrentUserProvider {

    /** 返回当前调用方的稳定 ID；未登录返回 null */
    String getUserId();
}
