package com.company.sms.send.guard;

public interface FrequencyGuard {

    GuardResult check(GuardContext context);
}
