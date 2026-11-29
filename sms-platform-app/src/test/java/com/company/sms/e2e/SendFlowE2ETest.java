package com.company.sms.e2e;

import com.company.sms.module.callback.job.CallbackJob;
import com.company.sms.module.reconcile.job.StatusReconcileJob;
import com.company.sms.infra.crypto.SecretCipher;
import com.company.sms.openapi.OpenApiSigner;
import com.company.sms.support.DbScripts;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

@Tag("integration")
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SendFlowE2ETest {

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
        .withDatabaseName("sms").withUsername("sms").withPassword("sms123456");

    @Container
    static final GenericContainer<?> REDIS =
        new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

    static WireMockServer CHANNEL;
    static WireMockServer BUSINESS;

    @Autowired
    TestRestTemplate rest;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    SecretCipher cipher;

    @Autowired
    ObjectMapper json;

    @Autowired
    StatusReconcileJob reconcileJob;

    @Autowired
    CallbackJob callbackJob;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("sms.crypto.master-key", () -> Base64.getEncoder().encodeToString(new byte[32]));
        registry.add("sms.crypto.phone-pepper", () -> "e2e-pepper");
        registry.add("SMS_ADMIN_INIT_USERNAME", () -> "admin");
        registry.add("SMS_ADMIN_INIT_PASSWORD", () -> "admin123");
        DbScripts.apply(new DriverManagerDataSource(
            MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword()));
    }

    @BeforeAll
    static void startStubs() {
        CHANNEL = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        CHANNEL.start();
        CHANNEL.stubFor(post(urlEqualTo("/")).atPriority(1)
            .withRequestBody(containing("Action=QuerySendDetails"))
            .willReturn(okJson("{\"Code\":\"OK\",\"SmsSendDetailDTOs\":{\"SmsSendDetailDTO\":[{\"SendStatus\":3}]}}")));
        CHANNEL.stubFor(post(urlEqualTo("/")).atPriority(5).willReturn(okJson(
            "{\"Code\":\"OK\",\"Message\":\"OK\",\"BizId\":\"biz-1\",\"RequestId\":\"r\"}")));
        BUSINESS = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        BUSINESS.start();
        BUSINESS.stubFor(post(urlEqualTo("/biz/callback")).willReturn(ok()));
    }

    @AfterAll
    static void stopStubs() {
        CHANNEL.stop();
        BUSINESS.stop();
    }

    @Test
    void send_is_accepted_reconciled_and_callback_delivered() throws Exception {
        String appKey = "app-e2e-send";
        String secret = "secret-e2e-send";
        long appId = insertApp(appKey, secret, BUSINESS.baseUrl() + "/biz/callback");
        long templateId = insertNotifyTemplate(appId, "你好{name}");
        long channelId = insertChannel("e2e-channel");
        jdbc.update("INSERT INTO sms_template_channel(template_id, channel_id, provider_template_id, sign_name) " +
            "VALUES(?,?,?,?)", templateId, channelId, "SMS_1", "测试签名");

        String body = "{\"requestId\":\"r-e2e-1\",\"phone\":\"13800001234\",\"templateId\":\""
            + templateId + "\",\"params\":{\"name\":\"张三\"},\"scene\":\"e2e\"}";
        ResponseEntity<String> response = signedPost("/openapi/v1/sms/send", body, appKey, secret);
        JsonNode root = json.readTree(response.getBody());
        assertThat(root.path("code").asInt()).isZero();
        assertThat(root.path("data").path("status").asText()).isEqualTo("ACCEPTED");
        String messageId = root.path("data").path("messageId").asText();
        assertThat(messageId).isNotBlank();

        jdbc.update("UPDATE sms_send_record SET create_time = DATE_SUB(NOW(), INTERVAL 15 MINUTE) " +
            "WHERE message_id = ?", messageId);
        reconcileJob.run();
        CHANNEL.verify(postRequestedFor(urlEqualTo("/"))
            .withRequestBody(containing("Action=QuerySendDetails")));
        String status = jdbc.queryForObject(
            "SELECT status FROM sms_send_record WHERE message_id = ?", String.class, messageId);
        assertThat(status).isEqualTo("SUCCESS");

        callbackJob.run();
        BUSINESS.verify(moreThanOrExactly(1), postRequestedFor(urlEqualTo("/biz/callback")));
    }

    @Test
    void captcha_get_issues_challenge_backed_by_redis() throws Exception {
        String appKey = "app-e2e-captcha";
        String secret = "secret-e2e-captcha";
        insertApp(appKey, secret, null);

        ResponseEntity<String> response = signedPost("/openapi/v1/captcha/get", "{}", appKey, secret);
        JsonNode data = json.readTree(response.getBody()).path("data");
        assertThat(data.path("repCode").asText()).isEqualTo("0000");
        assertThat(data.path("repData").path("captchaId").asText()).isNotBlank();
    }

    @Test
    void openapi_docs_cover_admin_and_openapi_paths() {
        ResponseEntity<String> docs = rest.getForEntity("/v3/api-docs", String.class);
        assertThat(docs.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(docs.getBody())
            .contains("\"openapi\"")
            .contains("/openapi/v1/sms/send")
            .contains("/admin/api/apps");
    }

    @Test
    void admin_can_create_app_with_blank_json_fields() throws Exception {
        ResponseEntity<String> login = rest.postForEntity("/admin/api/auth/login",
            java.util.Map.of("username", "admin", "password", "admin123"), String.class);
        assertThat(login.getStatusCode().is2xxSuccessful()).isTrue();
        String setCookie = login.getHeaders().getFirst(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).isNotNull();
        String cookie = setCookie.split(";", 2)[0];

        String body = "{\"appName\":\"ui-smoke\",\"routePolicy\":\"\",\"quotaVerifyDaily\":30000,"
            + "\"quotaNotifyDaily\":30000,\"quotaMarketingDaily\":10000,\"qpsLimit\":50,"
            + "\"captchaMode\":\"OPTIONAL\",\"callbackUrl\":\"\",\"allowedIps\":\"\",\"remark\":\"\"}";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.add(HttpHeaders.COOKIE, cookie);
        headers.add("Idempotency-Key", newIdempotencyKey());
        headers.add("Content-Digest", contentDigest(body));
        ResponseEntity<String> created = rest.postForEntity("/admin/api/apps",
            new HttpEntity<>(body, headers), String.class);
        JsonNode createdRoot = json.readTree(created.getBody());
        assertThat(createdRoot.path("code").asInt()).isZero();
        assertThat(createdRoot.path("data").path("appKey").asText()).isNotBlank();

        ResponseEntity<String> list = rest.exchange("/admin/api/apps?page=1&size=20",
            org.springframework.http.HttpMethod.GET, new HttpEntity<>(headers), String.class);
        boolean found = false;
        for (JsonNode row : json.readTree(list.getBody()).path("data").path("list")) {
            if ("ui-smoke".equals(row.path("appName").asText())) {
                found = true;
                break;
            }
        }
        assertThat(found).isTrue();
    }

    @Test
    void idempotency_replays_first_result_and_rejects_reuse() throws Exception {
        String appKey = "app-e2e-idem";
        String secret = "secret-e2e-idem";
        long appId = insertApp(appKey, secret, null);
        long templateId = insertNotifyTemplate(appId, "你好{name}");
        long channelId = insertChannel("e2e-idem-channel");
        jdbc.update("INSERT INTO sms_template_channel(template_id, channel_id, provider_template_id, sign_name) "
            + "VALUES(?,?,?,?)", templateId, channelId, "SMS_2", "测试签名");

        String body = "{\"requestId\":\"r-e2e-idem\",\"phone\":\"13800005678\",\"templateId\":\""
            + templateId + "\",\"params\":{\"name\":\"张三\"},\"scene\":\"e2e\"}";
        String key = "e2e-idem-key-0001";

        ResponseEntity<String> first = signedPost("/openapi/v1/sms/send", body, appKey, secret, key);
        assertThat(first.getStatusCode().value()).isEqualTo(200);
        String firstId = json.readTree(first.getBody()).path("data").path("messageId").asText();

        ResponseEntity<String> replay = signedPost("/openapi/v1/sms/send", body, appKey, secret, key);
        assertThat(replay.getStatusCode().value()).isEqualTo(200);
        assertThat(json.readTree(replay.getBody()).path("data").path("messageId").asText())
            .isEqualTo(firstId);
        Integer count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM sms_send_record WHERE app_id = ? AND request_id = 'r-e2e-idem'",
            Integer.class, appId);
        assertThat(count).isEqualTo(1);

        ResponseEntity<String> mismatch = signedPost("/openapi/v1/sms/send",
            body.replace("张三", "李四"), appKey, secret, key);
        assertThat(mismatch.getStatusCode().value()).isEqualTo(422);

        ResponseEntity<String> missing = signedPostWithoutIdempotency(
            "/openapi/v1/sms/send", body, appKey, secret);
        assertThat(missing.getStatusCode().value()).isEqualTo(400);
    }

    private long insertApp(String appKey, String secret, String callbackUrl) {
        jdbc.update("INSERT INTO sms_app(app_name, app_key, app_secret_enc, status, qps_limit, captcha_mode, " +
                "callback_url, callback_secret_enc, quota_verify_daily, quota_notify_daily, quota_marketing_daily) " +
                "VALUES(?,?,?,1,50,'OFF',?,?,100,100,100)",
            appKey, appKey, cipher.encrypt(secret), callbackUrl,
            callbackUrl == null ? null : cipher.encrypt("cb-secret"));
        return jdbc.queryForObject("SELECT id FROM sms_app WHERE app_key = ?", Long.class, appKey);
    }

    private long insertNotifyTemplate(long appId, String content) {
        jdbc.update("INSERT INTO sms_template(app_id, name, type, content, status) VALUES(?,?,?,?,1)",
            appId, "e2e-template", "NOTIFY", content);
        return jdbc.queryForObject(
            "SELECT id FROM sms_template WHERE app_id = ? AND name = 'e2e-template'", Long.class, appId);
    }

    private long insertChannel(String name) {
        String config = "{\"accessKeyId\":\"ak\",\"accessKeySecret\":\"sk\",\"endpoint\":\""
            + CHANNEL.baseUrl() + "\",\"regionId\":\"cn-hangzhou\"}";
        jdbc.update("INSERT INTO sms_channel(provider, name, config_enc, supported_types, priority, qps_limit, status) " +
                "VALUES('ALIYUN', ?, ?, 'NOTIFY', 10, 50, 1)",
            name, cipher.encrypt(config));
        return jdbc.queryForObject("SELECT id FROM sms_channel WHERE name = ?", Long.class, name);
    }

    private ResponseEntity<String> signedPost(String path, String body, String appKey, String secret) {
        return signedPost(path, body, appKey, secret, newIdempotencyKey());
    }

    private String newIdempotencyKey() {
        return "e2e-" + UUID.randomUUID();
    }

    private ResponseEntity<String> signedPost(String path, String body, String appKey, String secret,
                                              String idempotencyKey) {
        HttpHeaders headers = signedHeaders(body, appKey, secret);
        headers.add("Idempotency-Key", idempotencyKey);
        headers.add("Content-Digest", contentDigest(body));
        return rest.postForEntity(path, new HttpEntity<>(body, headers), String.class);
    }

    private ResponseEntity<String> signedPostWithoutIdempotency(String path, String body, String appKey,
                                                                String secret) {
        return rest.postForEntity(path, new HttpEntity<>(body, signedHeaders(body, appKey, secret)), String.class);
    }

    private HttpHeaders signedHeaders(String body, String appKey, String secret) {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String nonce = UUID.randomUUID().toString();
        String sign = OpenApiSigner.sign(secret, appKey, timestamp, nonce,
            body.getBytes(StandardCharsets.UTF_8));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.add("X-App-Key", appKey);
        headers.add("X-Timestamp", timestamp);
        headers.add("X-Nonce", nonce);
        headers.add("X-Sign", sign);
        return headers;
    }

    private String contentDigest(String body) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(body.getBytes(StandardCharsets.UTF_8));
            return "sha-256=:" + Base64.getEncoder().encodeToString(hash) + ":";
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
