package com.company.sms.module.template.service.impl;

import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.model.SmsType;
import com.company.sms.module.template.model.SmsTemplate;
import com.company.sms.module.template.model.SmsTemplateChannel;
import com.company.sms.module.template.mapper.SmsTemplateChannelMapper;
import com.company.sms.module.template.mapper.SmsTemplateMapper;
import com.company.sms.module.template.service.TemplateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TemplateServiceImpl implements TemplateService {

    private final SmsTemplateMapper templateMapper;
    private final SmsTemplateChannelMapper bindingMapper;

    @Override
    public long create(long appId, String name, SmsType type, String content) {
        if (type == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "type 不能为空");
        }
        validatePlaceholders(content);
        SmsTemplate template = new SmsTemplate();
        template.appId = appId;
        template.name = name;
        template.type = type.name();
        template.content = content;
        templateMapper.insert(template);
        return template.id;
    }

    @Override
    public List<SmsTemplate> listByApp(long appId) {
        return templateMapper.listByApp(appId);
    }

    @Override
    public void bindChannel(long templateId, long channelId, String providerTemplateId, String signName) {
        requireById(templateId);
        SmsTemplateChannel binding = new SmsTemplateChannel();
        binding.templateId = templateId;
        binding.channelId = channelId;
        binding.providerTemplateId = providerTemplateId;
        binding.signName = signName;
        bindingMapper.insert(binding);
    }

    @Override
    public List<SmsTemplateChannel> bindingsOf(long templateId) {
        return bindingMapper.listByTemplate(templateId);
    }

    @Override
    public SmsTemplate require(long appId, long templateId, SmsType type) {
        SmsTemplate template = requireEnabled(appId, templateId);
        if (!template.type.equals(type.name())) {
            throw new BizException(ErrorCode.TEMPLATE_NOT_FOUND);
        }
        return template;
    }

    @Override
    public SmsTemplate requireEnabled(long appId, long templateId) {
        SmsTemplate template = requireById(templateId);
        if (template.status == null || template.status != 1 || template.appId != appId) {
            throw new BizException(ErrorCode.TEMPLATE_NOT_FOUND);
        }
        return template;
    }

    private SmsTemplate requireById(long templateId) {
        SmsTemplate template = templateMapper.findById(templateId);
        if (template == null) {
            throw new BizException(ErrorCode.TEMPLATE_NOT_FOUND);
        }
        return template;
    }

    private void validatePlaceholders(String content) {
        if (content == null || content.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "content 不能为空");
        }
        int open = 0;
        int close = 0;
        for (char c : content.toCharArray()) {
            if (c == '{') {
                open++;
            }
            if (c == '}') {
                close++;
            }
        }
        if (open != close) {
            throw new BizException(ErrorCode.PARAM_INVALID, "模板占位符不匹配");
        }
    }
}
