package com.company.sms.openapi.security;

import com.company.sms.openapi.support.OpenApiAppContext;
import com.company.sms.openapi.support.ReplayableRequestWrapper;

import com.company.sms.common.ApiResponse;
import com.company.sms.common.ErrorCode;
import com.company.sms.app.service.AppService;
import com.company.sms.app.entity.SmsApp;
import com.company.sms.framework.crypto.SecretCipher;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Component
public class OpenApiAuthFilter extends OncePerRequestFilter {

    private final AppService appService;
    private final StringRedisTemplate redis;
    private final ObjectMapper json;
    private final long skewSeconds;
    private final long nonceTtlSeconds;
    private final SecretCipher cipher;

    public OpenApiAuthFilter(AppService appService, StringRedisTemplate redis, ObjectMapper json,
                             @Value("${sms.openapi.timestamp-skew-seconds}") long skewSeconds,
                             @Value("${sms.openapi.nonce-ttl-seconds}") long nonceTtlSeconds,
                             SecretCipher cipher) {
        this.appService = appService;
        this.redis = redis;
        this.json = json;
        this.skewSeconds = skewSeconds;
        this.nonceTtlSeconds = nonceTtlSeconds;
        this.cipher = cipher;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/openapi/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse resp, FilterChain chain)
            throws ServletException, IOException {
        try {
            byte[] body = req.getInputStream().readAllBytes();
            doAuth(req, body);
            chain.doFilter(new ReplayableRequestWrapper(req, body), resp);
        } catch (AuthFailure e) {
            resp.setStatus(200);
            resp.setContentType(MediaType.APPLICATION_JSON_VALUE);
            resp.setCharacterEncoding(StandardCharsets.UTF_8.name());
            resp.getWriter().write(json.writeValueAsString(ApiResponse.fail(e.code, null)));
        }
    }

    private void doAuth(HttpServletRequest req, byte[] body) throws IOException, AuthFailure {
        String appKey = req.getHeader("X-App-Key");
        String timestamp = req.getHeader("X-Timestamp");
        String nonce = req.getHeader("X-Nonce");
        String sign = req.getHeader("X-Sign");
        if (appKey == null || timestamp == null || nonce == null || sign == null) {
            throw new AuthFailure(ErrorCode.SIGN_INVALID);
        }
        long now = System.currentTimeMillis();
        long ts;
        try {
            ts = Long.parseLong(timestamp);
        } catch (NumberFormatException e) {
            throw new AuthFailure(ErrorCode.SIGN_INVALID);
        }
        if (Math.abs(now - ts) > skewSeconds * 1000) {
            throw new AuthFailure(ErrorCode.TIMESTAMP_EXPIRED);
        }
        Boolean fresh = redis.opsForValue().setIfAbsent("nonce:" + appKey + ":" + nonce, "1",
            Duration.ofSeconds(nonceTtlSeconds));
        if (!Boolean.TRUE.equals(fresh)) {
            throw new AuthFailure(ErrorCode.SIGN_INVALID);
        }

        SmsApp app = appService.requireByKey(appKey);
        String secret = cipher.decrypt(app.appSecretEnc);
        String expected = OpenApiSigner.sign(secret, appKey, timestamp, nonce, body);
        if (!expected.equalsIgnoreCase(sign)) {
            throw new AuthFailure(ErrorCode.SIGN_INVALID);
        }
        checkIpWhitelist(app, req.getRemoteAddr());

        req.setAttribute(OpenApiAppContext.ATTR_APP, app);
        req.setAttribute(OpenApiAppContext.ATTR_BODY, body);
    }

    private void checkIpWhitelist(SmsApp app, String remoteAddr) throws AuthFailure {
        if (app.allowedIps == null || app.allowedIps.isBlank()) {
            return;
        }
        try {
            List<String> allowed = new ArrayList<>();
            json.readTree(app.allowedIps).forEach(n -> allowed.add(n.asText()));
            if (allowed.isEmpty()) {
                return;
            }
            if (!allowed.contains(remoteAddr)) {
                throw new AuthFailure(ErrorCode.IP_NOT_ALLOWED);
            }
        } catch (AuthFailure e) {
            throw e;
        } catch (Exception e) {
            throw new AuthFailure(ErrorCode.IP_NOT_ALLOWED);
        }
    }

    static class AuthFailure extends Exception {
        final ErrorCode code;

        AuthFailure(ErrorCode code) {
            this.code = code;
        }
    }
}
