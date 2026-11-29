package com.company.sms.module.app.controller;

import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.GlobalExceptionHandler;
import com.company.sms.module.app.model.AppDtos.AppSecretView;
import com.company.sms.module.app.service.AppService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class AppAdminControllerTest {

    private final AppService service = mock(AppService.class);
    private final MockMvc mvc = MockMvcBuilders
        .standaloneSetup(new AppAdminController(service))
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();

    @Test
    void create_returns_plaintext_secret_once() throws Exception {
        when(service.create(any())).thenReturn(new AppSecretView(1, "app_x", "secret_x"));
        mvc.perform(post("/admin/api/apps")
                .contentType("application/json")
                .content("{\"appName\":\"A\",\"quotaVerifyDaily\":1,\"quotaNotifyDaily\":1," +
                    "\"quotaMarketingDaily\":1,\"qpsLimit\":10,\"captchaMode\":\"REQUIRED\"}"))
            .andExpect(jsonPath("$.code").value(0))
            .andExpect(jsonPath("$.data.appSecret").value("secret_x"));
    }

    @Test
    void invalid_captcha_mode_returns_40005() throws Exception {
        mvc.perform(post("/admin/api/apps")
                .contentType("application/json")
                .content("{\"appName\":\"A\",\"quotaVerifyDaily\":1,\"quotaNotifyDaily\":1," +
                    "\"quotaMarketingDaily\":1,\"qpsLimit\":10,\"captchaMode\":\"BAD\"}"))
            .andExpect(jsonPath("$.code").value(40005));
    }

    @Test
    void delete_rejected_when_app_in_use() throws Exception {
        doThrow(new BizException(ErrorCode.APP_IN_USE)).when(service).delete(1L);

        mvc.perform(delete("/admin/api/apps/1"))
            .andExpect(jsonPath("$.code").value(40006));
    }

    @Test
    void update_status_passes_value_to_service() throws Exception {
        mvc.perform(put("/admin/api/apps/1/status")
                .contentType("application/json")
                .content("{\"status\":0}"))
            .andExpect(jsonPath("$.code").value(0));
        verify(service).updateStatus(1L, 0);
    }

    @Test
    void invalid_status_returns_40005() throws Exception {
        mvc.perform(put("/admin/api/apps/1/status")
                .contentType("application/json")
                .content("{\"status\":2}"))
            .andExpect(jsonPath("$.code").value(40005));
    }
}
