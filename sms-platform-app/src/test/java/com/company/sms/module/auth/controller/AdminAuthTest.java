package com.company.sms.module.auth.controller;

import com.company.sms.module.auth.security.SecurityConfig;
import com.company.sms.module.app.service.AppService;
import com.company.sms.infra.crypto.SecretCipher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminAuthController.class)
@Import(SecurityConfig.class)
class AdminAuthTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    UserDetailsService userDetailsService;

    @MockBean
    AppService appService;

    @MockBean
    StringRedisTemplate stringRedisTemplate;

    @MockBean
    SecretCipher secretCipher;

    @Test
    void anonymous_cannot_call_me() throws Exception {
        mvc.perform(get("/admin/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrong_password_returns_401() throws Exception {
        mvc.perform(post("/admin/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin\",\"password\":\"bad\"}"))
            .andExpect(status().isUnauthorized());
    }
}
