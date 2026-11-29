package com.company.sms.module.app.service;
import com.company.sms.module.app.service.AppService;
import com.company.sms.module.app.service.impl.AppServiceImpl;
import com.company.sms.module.app.mapper.SmsAppMapper;
import com.company.sms.module.app.model.SmsApp;

import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.infra.crypto.SecretCipher;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AppServiceTest {

    private final SmsAppMapper mapper = mock(SmsAppMapper.class);
    private final AppService service = new AppServiceImpl(mapper,
        new SecretCipher(Base64.getEncoder().encodeToString(new byte[32])));

    @Test
    void missing_app_throws_40003() {
        when(mapper.findByKey("nope")).thenReturn(null);
        assertThatThrownBy(() -> service.requireByKey("nope"))
            .isInstanceOf(BizException.class)
            .extracting("code").isEqualTo(ErrorCode.APP_NOT_FOUND);
    }

    @Test
    void disabled_app_throws_40003() {
        SmsApp app = new SmsApp();
        app.status = 0;
        when(mapper.findByKey("app1")).thenReturn(app);
        assertThatThrownBy(() -> service.requireByKey("app1")).isInstanceOf(BizException.class);
    }

    @Test
    void active_app_is_returned() {
        SmsApp app = new SmsApp();
        app.status = 1;
        app.id = 1L;
        when(mapper.findByKey("app1")).thenReturn(app);
        assertThat(service.requireByKey("app1").id).isEqualTo(1L);
    }
}
