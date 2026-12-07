package com.company.sms.captcha.controller;

import com.company.sms.captcha.support.CaptchaFacade;
import com.company.sms.framework.handler.GlobalExceptionHandler;
import com.company.sms.app.entity.SmsApp;
import com.company.sms.captcha.service.CaptchaTokenService;
import com.company.sms.openapi.support.OpenApiAppContext;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class CaptchaOpenApiControllerTest {

    private final CaptchaFacade facade = mock(CaptchaFacade.class);
    private final CaptchaTokenService tokens = mock(CaptchaTokenService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new CaptchaOpenApiController(facade, tokens, "pepper"))
        .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void failed_captcha_returns_42301() throws Exception {
        when(facade.check(any(), any())).thenReturn(false);
        mvc.perform(post("/openapi/v1/captcha/check")
                .requestAttr(OpenApiAppContext.ATTR_APP, app())
                .contentType("application/json")
                .content("{\"captchaType\":\"blockPuzzle\",\"captchaVerification\":\"v1\"," +
                         "\"phone\":\"13800001234\",\"scene\":\"login\"}"))
            .andExpect(jsonPath("$.code").value(42301));
    }

    @Test
    void passed_captcha_issues_bound_token() throws Exception {
        when(facade.check(any(), any())).thenReturn(true);
        when(tokens.issue(anyLong(), any(), any())).thenReturn("tk-1");
        mvc.perform(post("/openapi/v1/captcha/check")
                .requestAttr(OpenApiAppContext.ATTR_APP, app())
                .contentType("application/json")
                .content("{\"captchaType\":\"blockPuzzle\",\"captchaVerification\":\"v1\"," +
                         "\"phone\":\"13800001234\",\"scene\":\"login\"}"))
            .andExpect(jsonPath("$.data.captchaToken").value("tk-1"));
    }

    private SmsApp app() {
        SmsApp app = new SmsApp();
        app.id = 1L;
        return app;
    }
}
