package com.company.sms.module.send.guard;

import com.company.sms.common.model.SmsType;

public record GuardContext(long appId, SmsType type, String phoneHash, String scene,
                           int qpsLimit, int dailyQuota) {
}
