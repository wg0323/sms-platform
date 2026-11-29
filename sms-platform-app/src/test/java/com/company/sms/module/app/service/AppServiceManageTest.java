package com.company.sms.module.app.service;

import com.company.sms.common.BizException;
import com.company.sms.infra.crypto.SecretCipher;
import com.company.sms.module.app.mapper.SmsAppMapper;
import com.company.sms.module.app.model.AppDtos.AppCreateRequest;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.app.service.impl.AppServiceImpl;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.assertThat;

class AppServiceManageTest {

    private final SmsAppMapper mapper = mock(SmsAppMapper.class);
    private final SecretCipher cipher = new SecretCipher(Base64.getEncoder().encodeToString(new byte[32]));
    private final AppService service = new AppServiceImpl(mapper, cipher);

    private SmsApp storedApp(int status) {
        SmsApp app = new SmsApp();
        app.id = 9L;
        app.appKey = "app_existing";
        app.status = status;
        return app;
    }

    private AppCreateRequest req() {
        return new AppCreateRequest("订单中心", "[]", 30000, 30000, 10000, 50,
            "REQUIRED", "", "[]", "主业务");
    }

    @Test
    void delete_without_references_removes_app() {
        when(mapper.findById(9L)).thenReturn(storedApp(1));
        when(mapper.countReferences(9L)).thenReturn(0L);

        service.delete(9L);

        verify(mapper).delete(9L);
    }

    @Test
    void delete_with_references_throws_40006_and_keeps_app() {
        when(mapper.findById(9L)).thenReturn(storedApp(1));
        when(mapper.countReferences(9L)).thenReturn(3L);

        assertThatThrownBy(() -> service.delete(9L))
            .isInstanceOf(BizException.class)
            .extracting("code.code").isEqualTo(40006);
        verify(mapper, never()).delete(anyLong());
    }

    @Test
    void updateStatus_changes_status() {
        when(mapper.findById(9L)).thenReturn(storedApp(1));

        service.updateStatus(9L, 0);

        verify(mapper).updateStatus(9L, 0);
    }

    @Test
    void disabled_app_can_still_be_updated_and_reset() {
        when(mapper.findById(9L)).thenReturn(storedApp(0));

        service.update(9L, req());
        var secret = service.resetSecret(9L);

        assertThat(secret.appKey()).isEqualTo("app_existing");
        verify(mapper).update(argThat(app -> app.id.equals(9L)));
        verify(mapper).updateSecret(eq(9L), anyString());
    }

    @Test
    void manage_unknown_app_throws_40003() {
        when(mapper.findById(404L)).thenReturn(null);

        assertThatThrownBy(() -> service.updateStatus(404L, 0))
            .isInstanceOf(BizException.class)
            .extracting("code.code").isEqualTo(40003);
        assertThatThrownBy(() -> service.delete(404L))
            .isInstanceOf(BizException.class)
            .extracting("code.code").isEqualTo(40003);
    }
}
