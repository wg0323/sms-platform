package com.company.sms.channel.adapter.juhe;

import com.company.sms.common.enums.ProviderErrorCode;
import com.company.sms.common.spi.Provider;
import com.company.sms.common.dto.SendCommand;
import com.company.sms.common.dto.SendResult;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.*;
import org.springframework.web.client.RestClient;

import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

class JuheAdapterTest {

    static WireMockServer wm;

    @BeforeAll
    static void start() {
        wm = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        wm.start();
    }

    @AfterAll
    static void stop() {
        wm.stop();
    }

    private JuheAdapter adapter() {
        return new JuheAdapter(() -> RestClient.builder().build());
    }

    private Map<String, String> credential() {
        return Map.of("key", "juhe-key", "endpoint", wm.baseUrl());
    }

    @Test
    void maps_zero_error_code_to_accepted() {
        wm.stubFor(get(urlPathEqualTo("/sms/send")).willReturn(okJson(
            "{\"error_code\":0,\"reason\":\"ok\",\"result\":{\"sid\":\"t-1\"}}")));
        SendResult result = adapter().send(credential(),
            new SendCommand("m1", "13800001234", "tpl-1", "签名", Map.of("code", "1234")));
        assertThat(result.accepted()).isTrue();
        assertThat(result.providerMsgId()).isEqualTo("t-1");
    }

    @Test
    void maps_invalid_phone_code() {
        wm.stubFor(get(urlPathEqualTo("/sms/send")).willReturn(okJson(
            "{\"error_code\":205404,\"reason\":\"手机号码格式错误\"}")));
        SendResult result = adapter().send(credential(),
            new SendCommand("m2", "123", "tpl-1", "签名", Map.of()));
        assertThat(result.accepted()).isFalse();
        assertThat(result.errorCode()).isEqualTo(ProviderErrorCode.INVALID_PHONE);
        assertThat(result.retryable()).isFalse();
    }
}
