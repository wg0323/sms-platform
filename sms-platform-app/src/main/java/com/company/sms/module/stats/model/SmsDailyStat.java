package com.company.sms.module.stats.model;

import java.time.LocalDate;

public class SmsDailyStat {
    public Long id;
    public LocalDate statDate;
    public Long appId;
    public String type;
    public Long channelId;
    public Integer total;
    public Integer accepted;
    public Integer success;
    public Integer failed;
    public Integer expired;
}
