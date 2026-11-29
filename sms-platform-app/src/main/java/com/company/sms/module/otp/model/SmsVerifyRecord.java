package com.company.sms.module.otp.model;

import java.time.LocalDateTime;

public class SmsVerifyRecord {
    public Long id;
    public Long appId;
    public String phoneEnc;
    public String phoneMask;
    public String phoneHash;
    public String scene;
    public String action;
    public String result;
    public LocalDateTime createTime;
}
