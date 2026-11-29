package com.company.sms.module.blacklist.model;

import java.time.LocalDateTime;

public class SmsBlacklist {
    public Long id;
    public String scope;
    public Long appId;
    public String typeScope;
    public String phoneHash;
    public String reason;
    public LocalDateTime expiresAt;
}
