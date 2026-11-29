package com.company.sms.module.callback.support;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CallbackSignerTest {

    @Test
    void signature_is_stable_and_body_sensitive() {
        String a = CallbackSigner.sign("sec", "1764300000000", "{\"x\":1}");
        String b = CallbackSigner.sign("sec", "1764300000000", "{\"x\":1}");
        String c = CallbackSigner.sign("sec", "1764300000000", "{\"x\":2}");
        assertThat(a).isEqualTo(b).isNotEqualTo(c).hasSize(64);
    }
}
