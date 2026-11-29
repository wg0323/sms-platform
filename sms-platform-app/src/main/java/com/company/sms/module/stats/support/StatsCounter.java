package com.company.sms.module.stats.support;

import com.company.sms.common.model.SmsType;

public interface StatsCounter {

    void onAccepted(long appId, SmsType type);

    void onTerminal(long appId, SmsType type, boolean success);
}
