package com.company.sms.module.batch.model;

import java.time.LocalDateTime;

public class SmsBatch {
    public Long id;
    public String batchId;
    public String requestId;
    public Long appId;
    public Long templateId;
    public String type;
    public Integer totalCount;
    public Integer acceptedCount;
    public Integer rejectedCount;
    public String status;
    public LocalDateTime createTime;
    public LocalDateTime finishedAt;
}
