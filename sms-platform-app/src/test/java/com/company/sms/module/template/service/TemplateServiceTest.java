package com.company.sms.module.template.service;
import com.company.sms.module.template.service.TemplateService;
import com.company.sms.module.template.service.impl.TemplateServiceImpl;
import com.company.sms.module.template.mapper.SmsTemplateMapper;
import com.company.sms.module.template.mapper.SmsTemplateChannelMapper;
import com.company.sms.module.template.model.SmsTemplate;

import com.company.sms.common.BizException;
import com.company.sms.common.model.SmsType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class TemplateServiceTest {

    private final SmsTemplateMapper templateMapper = mock(SmsTemplateMapper.class);
    private final SmsTemplateChannelMapper bindingMapper = mock(SmsTemplateChannelMapper.class);
    private final TemplateService service = new TemplateServiceImpl(templateMapper, bindingMapper);

    @Test
    void create_rejects_null_type() {
        assertThatThrownBy(() -> service.create(1L, "登录验证码", null, "您的验证码是{code}"))
            .isInstanceOf(BizException.class);
    }

    @Test
    void create_rejects_unbalanced_placeholders() {
        assertThatThrownBy(() -> service.create(1L, "登录验证码", SmsType.VERIFY, "验证码{code"))
            .isInstanceOf(BizException.class)
            .extracting("code.code").isEqualTo(40005);
    }

    @Test
    void bind_channel_inserts_binding() {
        SmsTemplate template = new SmsTemplate();
        template.id = 5L;
        template.appId = 1L;
        template.status = 1;
        when(templateMapper.findById(5L)).thenReturn(template);

        service.bindChannel(5L, 9L, "SMS_123", "公司签名");

        verify(bindingMapper).insert(argThat(b ->
            b.templateId == 5L && b.channelId == 9L && b.providerTemplateId.equals("SMS_123")
                && b.signName.equals("公司签名")));
    }

    @Test
    void require_enabled_template_of_app_throws_40401_when_missing() {
        when(templateMapper.findById(77L)).thenReturn(null);
        assertThatThrownBy(() -> service.require(1L, 77L, SmsType.VERIFY))
            .isInstanceOf(BizException.class)
            .extracting("code.code").isEqualTo(40401);
    }

    @Test
    void require_enabled_rejects_template_of_other_app() {
        SmsTemplate template = new SmsTemplate();
        template.id = 5L;
        template.appId = 2L;
        template.status = 1;
        when(templateMapper.findById(5L)).thenReturn(template);
        assertThatThrownBy(() -> service.requireEnabled(1L, 5L))
            .extracting("code.code").isEqualTo(40401);
    }
}
