package com.company.sms.module.channel.adapter.aliyun;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AliyunSignatureTest {

    @Test
    void percent_encode_follows_rpc_rules() {
        assertThat(AliyunSignature.percentEncode("a b*c~d")).isEqualTo("a%20b%2Ac~d");
    }

    @Test
    void signature_is_deterministic_for_same_params() {
        Map<String, String> params = Map.of(
            "AccessKeyId", "ak",
            "Action", "SendSms",
            "SignatureNonce", "n1",
            "Timestamp", "2026-11-28T00:00:00Z");
        String s1 = AliyunSignature.sign("POST", params, "sk");
        String s2 = AliyunSignature.sign("POST", params, "sk");
        assertThat(s1).isEqualTo(s2).isNotEmpty();
    }
}
