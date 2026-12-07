package com.company.sms.stats.support;

import com.company.sms.common.enums.SmsType;

public interface StatsCounter {

    void onAccepted(long appId, SmsType type);

    void onTerminal(long appId, SmsType type, boolean success);
}
