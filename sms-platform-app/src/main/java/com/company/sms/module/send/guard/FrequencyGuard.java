package com.company.sms.module.send.guard;

public interface FrequencyGuard {

    GuardResult check(GuardContext context);
}
