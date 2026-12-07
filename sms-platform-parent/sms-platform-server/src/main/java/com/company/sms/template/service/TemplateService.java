package com.company.sms.template.service;

import com.company.sms.common.enums.SmsType;
import com.company.sms.template.entity.SmsTemplate;
import com.company.sms.template.entity.SmsTemplateChannel;

import java.util.List;

public interface TemplateService {

    long create(long appId, String name, SmsType type, String content);

    List<SmsTemplate> listByApp(long appId);

    void bindChannel(long templateId, long channelId, String providerTemplateId, String signName);

    List<SmsTemplateChannel> bindingsOf(long templateId);

    SmsTemplate require(long appId, long templateId, SmsType type);

    SmsTemplate requireEnabled(long appId, long templateId);
}
