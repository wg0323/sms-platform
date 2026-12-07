package com.company.sms.openapi.security;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class OpenApiSignerTest {

    private final byte[] body = "{\"a\":1}".getBytes(StandardCharsets.UTF_8);

    @Test
    void sign_is_deterministic_and_sensitive_to_body() {
        String s1 = OpenApiSigner.sign("secret", "app_key", "1764300000000", "n1", body);
        String s2 = OpenApiSigner.sign("secret", "app_key", "1764300000000", "n1", body);
        String s3 = OpenApiSigner.sign("secret", "app_key", "1764300000000", "n1",
            "{}".getBytes(StandardCharsets.UTF_8));
        assertThat(s1).isEqualTo(s2).isNotEqualTo(s3).hasSize(64);
    }
}
