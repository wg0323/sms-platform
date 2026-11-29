package com.company.sms.module.app.model;

public class SmsApp {
    public Long id;
    public String appName;
    public String appKey;
    public String appSecretEnc;
    public Integer status;
    public String routePolicy;
    public Integer quotaVerifyDaily;
    public Integer quotaNotifyDaily;
    public Integer quotaMarketingDaily;
    public Integer qpsLimit;
    public String captchaMode;
    public String callbackUrl;
    public String callbackSecretEnc;
    public String allowedIps;
    public String remark;
}
