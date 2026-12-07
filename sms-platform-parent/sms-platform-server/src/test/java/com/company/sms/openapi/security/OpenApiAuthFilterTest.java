package com.company.sms.openapi.security;

import com.company.sms.openapi.support.OpenApiAppContext;

import com.company.sms.app.service.AppService;
import com.company.sms.app.entity.SmsApp;
import com.company.sms.framework.crypto.SecretCipher;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OpenApiAuthFilterTest {

    private final AppService appService = mock(AppService.class);
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> ops = mock(ValueOperations.class);
    private final SecretCipher cipher = new SecretCipher(Base64.getEncoder().encodeToString(new byte[32]));
    private OpenApiAuthFilter filter;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);
        SmsApp app = new SmsApp();
        app.id = 1L;
        app.appKey = "app1";
        app.status = 1;
        app.appSecretEnc = cipher.encrypt("secret1");
        when(appService.requireByKey("app1")).thenReturn(app);
        filter = new OpenApiAuthFilter(appService, redis, new ObjectMapper(), 300, 600, cipher);
    }

    @Test
    void valid_signature_passes_and_sets_app_attribute() throws Exception {
        MockHttpServletRequest req = request("{\"x\":1}", "secret1", true);
        MockHttpServletResponse resp = new MockHttpServletResponse();
        filter.doFilter(req, resp, new MockFilterChain());
        assertThat(req.getAttribute(OpenApiAppContext.ATTR_APP)).isNotNull();
    }

    @Test
    void bad_signature_returns_40001() throws Exception {
        MockHttpServletRequest req = request("{\"x\":1}", "wrong", true);
        MockHttpServletResponse resp = new MockHttpServletResponse();
        filter.doFilter(req, resp, new MockFilterChain());
        assertThat(resp.getContentAsString()).contains("\"code\":40001");
    }

    @Test
    void stale_timestamp_returns_40002() throws Exception {
        MockHttpServletRequest req = request("{}", "secret1", false);
        MockHttpServletResponse resp = new MockHttpServletResponse();
        filter.doFilter(req, resp, new MockFilterChain());
        assertThat(resp.getContentAsString()).contains("\"code\":40002");
    }

    private MockHttpServletRequest request(String body, String secret, boolean fresh) {
        String ts = String.valueOf(fresh ? System.currentTimeMillis() : System.currentTimeMillis() - 3_600_000);
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/openapi/v1/sms/send");
        String nonce = "n-" + System.nanoTime();
        req.addHeader("X-App-Key", "app1");
        req.addHeader("X-Timestamp", ts);
        req.addHeader("X-Nonce", nonce);
        req.addHeader("X-Sign", OpenApiSigner.sign(secret, "app1", ts, nonce,
            body.getBytes(StandardCharsets.UTF_8)));
        req.setContent(body.getBytes(StandardCharsets.UTF_8));
        return req;
    }
}
