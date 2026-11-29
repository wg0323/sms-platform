package com.company.sms.module.app.service;
import com.company.sms.module.app.service.AppService;
import com.company.sms.module.app.service.impl.AppServiceImpl;
import com.company.sms.module.app.mapper.SmsAppMapper;
import com.company.sms.module.app.model.SmsApp;

import com.company.sms.common.BizException;
import com.company.sms.infra.crypto.SecretCipher;
import com.company.sms.module.app.model.AppDtos.AppCreateRequest;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AppServiceCreateTest {

    private final SmsAppMapper mapper = mock(SmsAppMapper.class);
    private final SecretCipher cipher = new SecretCipher(Base64.getEncoder().encodeToString(new byte[32]));
    private final AppService service = new AppServiceImpl(mapper, cipher);

    private AppCreateRequest req() {
        return new AppCreateRequest("订单中心", "[]", 30000, 30000, 10000, 50,
            "REQUIRED", "https://order.internal/sms/callback", "[]", "主业务");
    }

    @Test
    void create_generates_keys_and_stores_encrypted_secret() {
        doAnswer(inv -> {
            ((SmsApp) inv.getArgument(0)).id = 9L;
            return 1;
        }).when(mapper).insert(any(SmsApp.class));

        var view = service.create(req());

        assertThat(view.id()).isEqualTo(9L);
        assertThat(view.appKey()).startsWith("app_").hasSize(36);
        assertThat(view.appSecret()).hasSize(64);
        verify(mapper).insert(argThat(app ->
            cipher.decrypt(app.appSecretEnc).equals(view.appSecret())
                && app.captchaMode.equals("REQUIRED")));
    }

    @Test
    void blank_json_fields_are_stored_as_null() {
        doAnswer(inv -> {
            ((SmsApp) inv.getArgument(0)).id = 9L;
            return 1;
        }).when(mapper).insert(any(SmsApp.class));

        service.create(new AppCreateRequest("空配置", "", 30000, 30000, 10000, 50,
            "OPTIONAL", "", "", ""));

        verify(mapper).insert(argThat(app -> app.routePolicy == null && app.allowedIps == null));
    }

    @Test
    void invalid_json_fields_throw_40005() {
        assertThatThrownBy(() -> service.create(new AppCreateRequest("非法路由", "PRIORITY", 30000, 30000, 10000, 50,
            "OPTIONAL", "", "", "")))
            .isInstanceOf(BizException.class)
            .extracting("code.code").isEqualTo(40005);
        assertThatThrownBy(() -> service.create(new AppCreateRequest("非法白名单", "", 30000, 30000, 10000, 50,
            "OPTIONAL", "", "10.0.0.1,10.0.0.2", "")))
            .isInstanceOf(BizException.class)
            .extracting("code.code").isEqualTo(40005);
        verify(mapper, never()).insert(any(SmsApp.class));
    }

    @Test
    void reset_secret_returns_new_plaintext_and_updates_enc() {
        SmsApp app = new SmsApp();
        app.id = 9L;
        app.status = 1;
        app.appKey = "app_existing";
        when(mapper.findById(9L)).thenReturn(app);

        var view = service.resetSecret(9L);

        assertThat(view.appSecret()).hasSize(64);
        verify(mapper).updateSecret(eq(9L), argThat(enc -> cipher.decrypt(enc).equals(view.appSecret())));
    }

    @Test
    void update_unknown_app_throws_40003() {
        when(mapper.findById(404L)).thenReturn(null);
        assertThatThrownBy(() -> service.update(404L, req()))
            .isInstanceOf(BizException.class)
            .extracting("code.code").isEqualTo(40003);
    }
}
