package com.company.sms.client;

import com.company.sms.client.model.BatchTarget;
import com.company.sms.client.model.SendBatchRequest;
import com.company.sms.client.model.SendSmsRequest;
import com.company.sms.client.model.SendSmsResponse;
import com.company.sms.client.model.VerifyCodeVerifyRequest;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SmsClientTest {

    @Test
    void send_signs_request_and_parses_result() throws Exception {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse().setBody(
            "{\"code\":0,\"message\":\"ok\",\"data\":{\"messageId\":\"M1\",\"status\":\"ACCEPTED\"}}"));
        server.start();
        try {
            SmsClientConfig config = new SmsClientConfig(server.url("/").toString(), "app1", "sec1");
            SmsClient client = new SmsClient(config);
            Map<String, String> params = new HashMap<String, String>();
            params.put("code", "1234");

            SendSmsResponse response = client.send(
                new SendSmsRequest("r1", "13800001234", "5", params, "login", null));

            RecordedRequest recorded = server.takeRequest();
            assertThat(recorded.getPath()).isEqualTo("/openapi/v1/sms/send");
            assertThat(recorded.getHeader("X-App-Key")).isEqualTo("app1");
            assertThat(recorded.getHeader("X-Sign")).hasSize(64);
            String expected = ClientSigner.sign("sec1", "app1",
                recorded.getHeader("X-Timestamp"), recorded.getHeader("X-Nonce"),
                recorded.getBody().readByteArray());
            assertThat(recorded.getHeader("X-Sign")).isEqualTo(expected);
            assertThat(response.messageId).isEqualTo("M1");
            assertThat(response.status).isEqualTo("ACCEPTED");
            client.close();
        } finally {
            server.shutdown();
        }
    }

    @Test
    void business_error_throws_api_exception() throws Exception {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse().setBody("{\"code\":40301,\"message\":\"号码在黑名单\"}"));
        server.start();
        try {
            SmsClient client = new SmsClient(
                new SmsClientConfig(server.url("/").toString(), "a", "s"));
            try {
                client.send(new SendSmsRequest("r1", "13800001234", "5",
                    new HashMap<String, String>(), "login", null));
                org.junit.jupiter.api.Assertions.fail("expected SmsApiException");
            } catch (SmsApiException e) {
                assertThat(e.getCode()).isEqualTo(40301);
            }
            client.close();
        } finally {
            server.shutdown();
        }
    }

    @Test
    void send_batch_returns_batch_id_and_sends_targets() throws Exception {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse().setBody(
            "{\"code\":0,\"message\":\"ok\",\"data\":{\"batchId\":\"B1\",\"status\":\"RUNNING\"}}"));
        server.start();
        try {
            SmsClient client = new SmsClient(
                new SmsClientConfig(server.url("/").toString(), "a", "s"));
            List<BatchTarget> targets = new ArrayList<BatchTarget>();
            targets.add(new BatchTarget("13800001234", new HashMap<String, String>()));

            String batchId = client.sendBatch(new SendBatchRequest("r1", "5", targets));

            RecordedRequest recorded = server.takeRequest();
            assertThat(recorded.getPath()).isEqualTo("/openapi/v1/sms/batch");
            assertThat(recorded.getBody().readUtf8()).contains("13800001234").contains("\"templateId\":\"5\"");
            assertThat(batchId).isEqualTo("B1");
            client.close();
        } finally {
            server.shutdown();
        }
    }

    @Test
    void verify_code_failure_is_reported_as_false() throws Exception {
        MockWebServer server = new MockWebServer();
        server.enqueue(new MockResponse().setBody(
            "{\"code\":0,\"message\":\"ok\",\"data\":{\"ok\":false,\"remainingAttempts\":3}}"));
        server.start();
        try {
            SmsClient client = new SmsClient(
                new SmsClientConfig(server.url("/").toString(), "a", "s"));
            assertThat(client.verifyCodeVerify(
                new VerifyCodeVerifyRequest("13800001234", "login", "000000"))).isFalse();
            client.close();
        } finally {
            server.shutdown();
        }
    }
}
