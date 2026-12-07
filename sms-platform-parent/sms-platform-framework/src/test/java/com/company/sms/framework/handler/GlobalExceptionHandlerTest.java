package com.company.sms.framework.handler;

import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class GlobalExceptionHandlerTest {

    @RestController
    static class Demo {
        @GetMapping("/biz")
        String biz() { throw new BizException(ErrorCode.BLACKLISTED); }

        @GetMapping("/boom")
        String boom() { throw new IllegalStateException("x"); }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Demo())
        .setControllerAdvice(new GlobalExceptionHandler()).build();

    @Test
    void maps_biz_exception_to_error_body() throws Exception {
        mvc.perform(get("/biz")).andExpect(jsonPath("$.code").value(40301));
    }

    @Test
    void maps_unknown_exception_to_50003() throws Exception {
        mvc.perform(get("/boom")).andExpect(jsonPath("$.code").value(50003));
    }
}
