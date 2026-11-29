package com.company.sms.module.send.controller;
import com.company.sms.module.send.service.SendService;

import com.company.sms.common.GlobalExceptionHandler;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.send.model.SendOutcome;
import com.company.sms.openapi.OpenApiAppContext;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class SmsOpenApiControllerTest {

    private final SendService service = mock(SendService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new SmsOpenApiController(service))
        .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void returns_message_id_and_status() throws Exception {
        when(service.send(any(), any())).thenReturn(new SendOutcome("M1", "ACCEPTED"));
        SmsApp app = new SmsApp();
        app.id = 1L;
        mvc.perform(post("/openapi/v1/sms/send")
                .requestAttr(OpenApiAppContext.ATTR_APP, app)
                .contentType("application/json")
                .content("{\"requestId\":\"r1\",\"phone\":\"13800001234\",\"templateId\":\"5\"," +
                         "\"params\":{\"code\":\"1234\"},\"scene\":\"login\"}"))
            .andExpect(jsonPath("$.data.messageId").value("M1"))
            .andExpect(jsonPath("$.data.status").value("ACCEPTED"));
    }
}
