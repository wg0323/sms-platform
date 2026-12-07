package com.company.sms.common;

public enum ErrorCode {
    OK(0, "ok"),
    SIGN_INVALID(40001, "签名无效"),
    TIMESTAMP_EXPIRED(40002, "时间戳过期"),
    APP_NOT_FOUND(40003, "应用不存在或已禁用"),
    IP_NOT_ALLOWED(40004, "来源 IP 不在白名单"),
    PARAM_INVALID(40005, "参数校验失败"),
    APP_IN_USE(40006, "应用已有关联数据，请改用停用"),
    BLACKLISTED(40301, "号码在黑名单"),
    TEMPLATE_NOT_FOUND(40401, "模板不存在/未启用/不属于该应用"),
    TEMPLATE_PARAM_INVALID(40402, "模板变量缺失或非法"),
    IDEMPOTENT_CONFLICT(40901, "幂等冲突"),
    OTP_CODE_ERROR(42101, "验证码错误"),
    OTP_EXPIRED(42102, "验证码过期"),
    OTP_LOCKED(42103, "验证码失败次数超限"),
    CAPTCHA_FAILED(42301, "人机校验未通过"),
    TOKEN_INVALID(42302, "发送令牌无效或过期"),
    FREQ_INTERVAL(42901, "号码频控（发送间隔）"),
    PHONE_DAILY_LIMIT(42902, "号码日上限"),
    APP_QUOTA_EXCEEDED(42903, "应用日配额用尽"),
    GLOBAL_LIMIT(42904, "全平台限频"),
    APP_QPS_EXCEEDED(42905, "应用 QPS 超限"),
    CHANNEL_UNAVAILABLE(50001, "通道超时/不可用"),
    BALANCE_INSUFFICIENT(50002, "厂商余额不足"),
    INTERNAL_ERROR(50003, "平台内部错误"),
    CHANNEL_IN_USE(50004, "通道已有关联数据，请改用停用");

    public final int code;
    public final String defaultMessage;

    ErrorCode(int code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }
}
