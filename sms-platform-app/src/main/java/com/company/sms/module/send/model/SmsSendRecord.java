package com.company.sms.module.send.model;

import java.time.LocalDateTime;

public class SmsSendRecord {
    public Long id;
    public String messageId;
    public String requestId;
    public Long appId;
    public String batchId;
    public Long templateId;
    public String type;
    public String phoneEnc;
    public String phoneMask;
    public String phoneHash;
    public String params;
    public Long channelId;
    public String providerMsgId;
    public String status;
    public Integer segmentCount;
    public String errorCode;
    public String errorMsg;
    public Integer retryCount;
    public String requestIp;
    public String callbackStatus;
    public Integer callbackRetries;
    public LocalDateTime callbackNextAt;
    public LocalDateTime createTime;
    public LocalDateTime acceptedAt;
    public LocalDateTime callbackAt;
}
