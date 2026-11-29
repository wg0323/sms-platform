package com.company.sms.module.template.service;

import com.company.sms.common.model.SmsType;
import com.company.sms.module.template.model.SmsTemplate;
import com.company.sms.module.template.model.SmsTemplateChannel;

import java.util.List;

public interface TemplateService {

    long create(long appId, String name, SmsType type, String content);

    List<SmsTemplate> listByApp(long appId);

    void bindChannel(long templateId, long channelId, String providerTemplateId, String signName);

    List<SmsTemplateChannel> bindingsOf(long templateId);

    SmsTemplate require(long appId, long templateId, SmsType type);

    SmsTemplate requireEnabled(long appId, long templateId);
}
