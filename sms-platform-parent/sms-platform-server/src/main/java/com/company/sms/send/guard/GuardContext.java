package com.company.sms.send.guard;

import com.company.sms.common.enums.SmsType;

public record GuardContext(long appId, SmsType type, String phoneHash, String scene,
                           int qpsLimit, int dailyQuota) {
}
