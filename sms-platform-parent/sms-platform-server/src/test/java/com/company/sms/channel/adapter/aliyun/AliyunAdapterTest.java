package com.company.sms.channel.adapter.aliyun;

import com.company.sms.common.enums.ProviderErrorCode;
import com.company.sms.common.spi.Provider;
import com.company.sms.common.dto.SendCommand;
import com.company.sms.common.dto.SendResult;
import com.company.sms.common.dto.StatusResult;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.*;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

class AliyunAdapterTest {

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

    private AliyunAdapter adapter() {
        return new AliyunAdapter(() -> RestClient.builder().build());
    }

    private Map<String, String> credential() {
        return Map.of("accessKeyId", "ak", "accessKeySecret", "sk",
            "endpoint", wm.baseUrl(), "regionId", "cn-hangzhou");
    }

    @Test
    void maps_BizId_to_accepted() {
        wm.stubFor(post(urlEqualTo("/")).willReturn(okJson(
            "{\"Code\":\"OK\",\"Message\":\"OK\",\"BizId\":\"9001\",\"RequestId\":\"r1\"}")));
        SendResult result = adapter().send(credential(),
            new SendCommand("m1", "13800001234", "SMS_1", "签名", Map.of("code", "1234")));
        assertThat(result.accepted()).isTrue();
        assertThat(result.providerMsgId()).isEqualTo("9001");
    }

    @Test
    void maps_business_limit_to_retryable_rate_limit() {
        wm.stubFor(post(urlEqualTo("/")).willReturn(okJson(
            "{\"Code\":\"isv.BUSINESS_LIMIT_CONTROL\",\"Message\":\"limit\"}")));
        SendResult result = adapter().send(credential(),
            new SendCommand("m2", "13800001234", "SMS_1", "签名", Map.of()));
        assertThat(result.accepted()).isFalse();
        assertThat(result.errorCode()).isEqualTo(ProviderErrorCode.RATE_LIMIT);
        assertThat(result.retryable()).isTrue();
    }

    @Test
    void maps_query_status_success() {
        wm.stubFor(post(urlEqualTo("/")).willReturn(okJson(
            "{\"Code\":\"OK\",\"SmsSendDetailDTOs\":{\"SmsSendDetailDTO\":[{\"SendStatus\":3}]}}")));
        StatusResult result = adapter().queryStatus(credential(), "biz-1",
            "13800001234", LocalDate.of(2026, 11, 28));
        assertThat(result.state()).isEqualTo(StatusResult.State.SUCCESS);
    }

    @Test
    void maps_query_status_failed() {
        wm.stubFor(post(urlEqualTo("/")).willReturn(okJson(
            "{\"Code\":\"OK\",\"SmsSendDetailDTOs\":{\"SmsSendDetailDTO\":[{\"SendStatus\":2}]}}")));
        StatusResult result = adapter().queryStatus(credential(), "biz-2",
            "13800001234", LocalDate.of(2026, 11, 28));
        assertThat(result.state()).isEqualTo(StatusResult.State.FAILED);
    }
}
