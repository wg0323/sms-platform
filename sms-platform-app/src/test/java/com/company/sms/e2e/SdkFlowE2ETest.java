package com.company.sms.e2e;

import com.company.sms.client.ClientSigner;
import com.company.sms.client.SmsApiException;
import com.company.sms.client.SmsClient;
import com.company.sms.client.SmsClientConfig;
import com.company.sms.client.model.BatchTarget;
import com.company.sms.client.model.SendBatchRequest;
import com.company.sms.client.model.SendSmsRequest;
import com.company.sms.client.model.SendSmsResponse;
import com.company.sms.client.model.VerifyCodeSendRequest;
import com.company.sms.client.model.VerifyCodeVerifyRequest;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.PhoneTools;
import com.company.sms.infra.crypto.SecretCipher;
import com.company.sms.module.batch.job.BatchSendWorker;
import com.company.sms.module.captcha.support.CaptchaFacade;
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
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.StringRedisTemplate;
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
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.containing;
import static com.github.tomakehurst.wiremock.client.WireMock.exactly;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * SDK 接入全链路验证：真实 {@link SmsClient} 打真实平台实例（Testcontainers MySQL + Redis，
 * WireMock 模拟厂商通道），覆盖文档 sdk-integration.md 的两种接入方式。
 *
 * <p>唯一桩点：AJ-Captcha 的滑动轨迹校验无法自动化，{@link CaptchaFacade#check} 被替换为恒真，
 * 换取令牌之后的环节（签发、绑定、核销、发送）全部走真实代码与真实 HTTP。</p>
 */
@Tag("integration")
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class SdkFlowE2ETest {

    private static final String PEPPER = "sdk-e2e-pepper";
    private static final String SCENE_LOGIN = "login";
    private static final String CODE_SAMPLE = "123456";
    private static final String OTP_CODE = "654321";
    private static final String OTP_SALT = "sdk-e2e-salt";
    private static final int OTP_TTL_SECONDS = 300;
    private static final String STATUS_ACCEPTED = "ACCEPTED";
    private static final String STATUS_FINISHED = "FINISHED";
    private static final String PATH_CAPTCHA_CHECK = "/openapi/v1/captcha/check";

    @Container
    static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.0")
        .withDatabaseName("sms").withUsername("sms").withPassword("sms123456");

    @Container
    static final GenericContainer<?> REDIS =
        new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);

    static WireMockServer channel;

    @LocalServerPort
    int port;

    @Autowired
    TestRestTemplate rest;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    SecretCipher cipher;

    @Autowired
    ObjectMapper json;

    @Autowired
    StringRedisTemplate redis;

    @Autowired
    BatchSendWorker batchWorker;

    @MockBean
    CaptchaFacade captchaFacade;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("sms.crypto.master-key", () -> Base64.getEncoder().encodeToString(new byte[32]));
        registry.add("sms.crypto.phone-pepper", () -> PEPPER);
        DbScripts.apply(new DriverManagerDataSource(
            MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword()));
    }

    @BeforeAll
    static void startChannel() {
        channel = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        channel.start();
        channel.stubFor(post(urlEqualTo("/")).atPriority(5).willReturn(okJson(
            "{\"Code\":\"OK\",\"Message\":\"OK\",\"BizId\":\"biz-sdk-e2e\",\"RequestId\":\"r\"}")));
    }

    @AfterAll
    static void stopChannel() {
        channel.stop();
    }

    @Test
    void sdkSendWithoutCaptchaIsAcceptedAndIdempotent() {
        String appKey = "app-sdk-off-send";
        String secret = "secret-sdk-off-send";
        long appId = insertApp(appKey, secret, "OFF");
        long templateId = insertTemplate(appId, "NOTIFY", "订单{orderNo}已发货");
        bindChannel(templateId);
        String phone = "13800001001";
        String requestId = newRequestId();
        String template = String.valueOf(templateId);
        Map<String, String> params = Map.of("orderNo", "SO-20261129-1");

        SendSmsResponse first;
        try (SmsClient sdk = newClient(appKey, secret)) {
            first = sdk.send(new SendSmsRequest(requestId, phone, template, params, "order-notify", null));
            SendSmsResponse replay =
                sdk.send(new SendSmsRequest(requestId, phone, template, params, "order-notify", null));
            assertThat(replay.messageId).isEqualTo(first.messageId);
        }

        assertThat(first.status).isEqualTo(STATUS_ACCEPTED);
        assertThat(first.messageId).isNotBlank();
        assertThat(jdbc.queryForObject("SELECT status FROM sms_send_record WHERE message_id = ?",
            String.class, first.messageId)).isEqualTo(STATUS_ACCEPTED);
        channel.verify(exactly(1),
            postRequestedFor(urlEqualTo("/")).withRequestBody(containing(phone)));
    }

    @Test
    void sdkBatchWithoutCaptchaIsDispatchedToAllTargets() {
        String appKey = "app-sdk-off-batch";
        String secret = "secret-sdk-off-batch";
        long appId = insertApp(appKey, secret, "OFF");
        long templateId = insertTemplate(appId, "NOTIFY", "活动通知：{name}");
        bindChannel(templateId);
        String phoneA = "13800002001";
        String phoneB = "13800002002";
        String template = String.valueOf(templateId);

        String batchId;
        try (SmsClient sdk = newClient(appKey, secret)) {
            batchId = sdk.sendBatch(new SendBatchRequest(newRequestId(), template,
                List.of(new BatchTarget(phoneA, Map.of("name", "张三")),
                    new BatchTarget(phoneB, Map.of("name", "李四")))));
        }
        assertThat(batchId).isNotBlank();

        batchWorker.run();

        assertThat(jdbc.queryForList("SELECT status FROM sms_send_record WHERE batch_id = ?",
            String.class, batchId)).hasSize(2).containsOnly(STATUS_ACCEPTED);
        assertThat(jdbc.queryForObject("SELECT status FROM sms_batch WHERE batch_id = ?",
            String.class, batchId)).isEqualTo(STATUS_FINISHED);
        channel.verify(exactly(2),
            postRequestedFor(urlEqualTo("/")).withRequestBody(containing("13800002")));
    }

    @Test
    void sdkOtpWithoutCaptchaSendsAndVerifies() {
        String appKey = "app-sdk-off-otp";
        String secret = "secret-sdk-off-otp";
        long appId = insertApp(appKey, secret, "OFF");
        long templateId = insertTemplate(appId, "VERIFY", "验证码{code}，5分钟内有效");
        bindChannel(templateId);
        String phone = "13800003001";
        String template = String.valueOf(templateId);

        try (SmsClient sdk = newClient(appKey, secret)) {
            String messageId = sdk.verifyCodeSend(
                new VerifyCodeSendRequest(newRequestId(), phone, template, SCENE_LOGIN, null));
            assertThat(messageId).isNotBlank();
            assertThat(jdbc.queryForObject("SELECT status FROM sms_send_record WHERE message_id = ?",
                String.class, messageId)).isEqualTo(STATUS_ACCEPTED);

            seedOtp(appId, SCENE_LOGIN, phone, OTP_CODE);
            assertThat(sdk.verifyCodeVerify(new VerifyCodeVerifyRequest(phone, SCENE_LOGIN, OTP_CODE)))
                .isTrue();

            seedOtp(appId, SCENE_LOGIN, phone, OTP_CODE);
            assertThatThrownBy(() -> sdk.verifyCodeVerify(
                new VerifyCodeVerifyRequest(phone, SCENE_LOGIN, "000000")))
                .isInstanceOf(SmsApiException.class)
                .extracting("code").isEqualTo(ErrorCode.OTP_CODE_ERROR.code);
        }
    }

    @Test
    void sdkSendWithCaptchaTokenIssuesConsumesAndRejectsReuse() throws Exception {
        String appKey = "app-sdk-captcha";
        String secret = "secret-sdk-captcha";
        long appId = insertApp(appKey, secret, "REQUIRED");
        long templateId = insertTemplate(appId, "VERIFY", "验证码{code}，5分钟内有效");
        bindChannel(templateId);
        String phone = "13800004001";
        String template = String.valueOf(templateId);
        Map<String, String> params = Map.of("code", CODE_SAMPLE);
        when(captchaFacade.check(any(), any())).thenReturn(true);

        try (SmsClient sdk = newClient(appKey, secret)) {
            assertThatThrownBy(() -> sdk.send(
                new SendSmsRequest(newRequestId(), phone, template, params, SCENE_LOGIN, null)))
                .isInstanceOf(SmsApiException.class)
                .extracting("code").isEqualTo(ErrorCode.TOKEN_INVALID.code);

            // 真实 /captcha/check 换令牌（仅 AJ-Captcha 校验被桩为通过），再经 SDK 携带令牌发送
            String token = issueCaptchaToken(appKey, secret, phone, SCENE_LOGIN);
            SendSmsResponse accepted = sdk.send(
                new SendSmsRequest(newRequestId(), phone, template, params, SCENE_LOGIN, token));
            assertThat(accepted.status).isEqualTo(STATUS_ACCEPTED);

            assertThatThrownBy(() -> sdk.send(
                new SendSmsRequest(newRequestId(), phone, template, params, SCENE_LOGIN, token)))
                .isInstanceOf(SmsApiException.class)
                .extracting("code").isEqualTo(ErrorCode.TOKEN_INVALID.code);

            String sceneToken = issueCaptchaToken(appKey, secret, phone, SCENE_LOGIN);
            assertThatThrownBy(() -> sdk.send(
                new SendSmsRequest(newRequestId(), phone, template, params, "register", sceneToken)))
                .isInstanceOf(SmsApiException.class)
                .extracting("code").isEqualTo(ErrorCode.TOKEN_INVALID.code);

            String otpPhone = "13800004002";
            String otpToken = issueCaptchaToken(appKey, secret, otpPhone, SCENE_LOGIN);
            String otpMessageId = sdk.verifyCodeSend(
                new VerifyCodeSendRequest(newRequestId(), otpPhone, template, SCENE_LOGIN, otpToken));
            assertThat(otpMessageId).isNotBlank();
        }
    }

    private SmsClient newClient(String appKey, String secret) {
        return new SmsClient(new SmsClientConfig("http://localhost:" + port, appKey, secret));
    }

    private String newRequestId() {
        return UUID.randomUUID().toString();
    }

    private long insertApp(String appKey, String secret, String captchaMode) {
        jdbc.update("INSERT INTO sms_app(app_name, app_key, app_secret_enc, status, qps_limit, captcha_mode, "
                + "quota_verify_daily, quota_notify_daily, quota_marketing_daily) "
                + "VALUES(?,?,?,1,50,?,100,100,100)",
            appKey, appKey, cipher.encrypt(secret), captchaMode);
        return jdbc.queryForObject("SELECT id FROM sms_app WHERE app_key = ?", Long.class, appKey);
    }

    private long insertTemplate(long appId, String type, String content) {
        String name = "sdk-e2e-" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("INSERT INTO sms_template(app_id, name, type, content, status) VALUES(?,?,?,?,1)",
            appId, name, type, content);
        return jdbc.queryForObject(
            "SELECT id FROM sms_template WHERE app_id = ? AND name = ?", Long.class, appId, name);
    }

    private void bindChannel(long templateId) {
        String config = "{\"accessKeyId\":\"ak\",\"accessKeySecret\":\"sk\",\"endpoint\":\""
            + channel.baseUrl() + "\",\"regionId\":\"cn-hangzhou\"}";
        String name = "sdk-e2e-" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("INSERT INTO sms_channel(provider, name, config_enc, supported_types, priority, "
                + "qps_limit, status) VALUES('ALIYUN', ?, ?, 'VERIFY,NOTIFY', 10, 50, 1)",
            name, cipher.encrypt(config));
        long channelId = jdbc.queryForObject(
            "SELECT id FROM sms_channel WHERE name = ?", Long.class, name);
        jdbc.update("INSERT INTO sms_template_channel(template_id, channel_id, provider_template_id, "
            + "sign_name) VALUES(?,?,?,?)", templateId, channelId, "SMS_SDK_E2E", "测试签名");
    }

    private String issueCaptchaToken(String appKey, String secret, String phone, String scene)
        throws Exception {
        String body = "{\"captchaType\":\"blockPuzzle\",\"captchaVerification\":\"stub\",\"phone\":\""
            + phone + "\",\"scene\":\"" + scene + "\"}";
        JsonNode root = json.readTree(signedPost(PATH_CAPTCHA_CHECK, body, appKey, secret).getBody());
        assertThat(root.path("code").asInt()).isZero();
        String token = root.path("data").path("captchaToken").asText();
        assertThat(token).isNotBlank();
        return token;
    }

    private ResponseEntity<String> signedPost(String path, String body, String appKey, String secret) {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String nonce = UUID.randomUUID().toString();
        String sign = ClientSigner.sign(secret, appKey, timestamp, nonce,
            body.getBytes(StandardCharsets.UTF_8));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.add("X-App-Key", appKey);
        headers.add("X-Timestamp", timestamp);
        headers.add("X-Nonce", nonce);
        headers.add("X-Sign", sign);
        return rest.postForEntity(path, new HttpEntity<>(body, headers), String.class);
    }

    private void seedOtp(long appId, String scene, String phone, String code) {
        String key = "otp:" + appId + ":" + scene + ":" + PhoneTools.hash(phone, PEPPER);
        String value = "{\"codeHash\":\"" + sha256Hex(code + ":" + OTP_SALT) + "\",\"salt\":\""
            + OTP_SALT + "\",\"attempts\":0}";
        redis.opsForValue().set(key, value, Duration.ofSeconds(OTP_TTL_SECONDS));
    }

    private String sha256Hex(String input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
