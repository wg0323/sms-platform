package com.company.sms.framework.crypto;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class SecretCipherTest {

    private final SecretCipher cipher = new SecretCipher(Base64.getEncoder().encodeToString(new byte[32]));

    @Test
    void encrypt_then_decrypt_returns_original() {
        String plain = "{\"accessKeySecret\":\"abc+123/=\",\"signName\":\"测试签名\"}";
        String encrypted = cipher.encrypt(plain);
        assertThat(encrypted).isNotEqualTo(plain);
        assertThat(cipher.decrypt(encrypted)).isEqualTo(plain);
    }

    @Test
    void encrypt_uses_random_iv_so_ciphertext_differs() {
        assertThat(cipher.encrypt("same")).isNotEqualTo(cipher.encrypt("same"));
    }
}
