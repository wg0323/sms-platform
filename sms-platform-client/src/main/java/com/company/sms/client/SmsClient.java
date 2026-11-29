package com.company.sms.client;

import com.company.sms.client.model.BatchTarget;
import com.company.sms.client.model.SendBatchRequest;
import com.company.sms.client.model.SendSmsRequest;
import com.company.sms.client.model.SendSmsResponse;
import com.company.sms.client.model.VerifyCodeSendRequest;
import com.company.sms.client.model.VerifyCodeVerifyRequest;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.http.HttpEntity;
import org.apache.http.client.config.RequestConfig;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.util.EntityUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class SmsClient implements AutoCloseable {

    private static final int CONNECT_TIMEOUT_MS = 3000;
    private static final int SOCKET_TIMEOUT_MS = 5000;

    private final SmsClientConfig config;
    private final String baseUrl;
    private final CloseableHttpClient http;
    private final ObjectMapper json = new ObjectMapper();

    public SmsClient(SmsClientConfig config) {
        this.config = config;
        this.baseUrl = config.baseUrl.endsWith("/")
            ? config.baseUrl.substring(0, config.baseUrl.length() - 1) : config.baseUrl;
        this.http = HttpClients.custom()
            .setDefaultRequestConfig(RequestConfig.custom()
                .setConnectTimeout(CONNECT_TIMEOUT_MS).setSocketTimeout(SOCKET_TIMEOUT_MS).build())
            .build();
    }

    public SendSmsResponse send(SendSmsRequest req) {
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("requestId", req.requestId);
        body.put("phone", req.phone);
        body.put("templateId", req.templateId);
        body.put("params", req.params);
        body.put("scene", req.scene);
        body.put("captchaToken", req.captchaToken);
        JsonNode data = post("/openapi/v1/sms/send", body).path("data");
        return new SendSmsResponse(data.path("messageId").asText(), data.path("status").asText());
    }

    public String sendBatch(SendBatchRequest req) {
        List<Map<String, Object>> targets = new ArrayList<Map<String, Object>>();
        if (req.targets != null) {
            for (BatchTarget target : req.targets) {
                Map<String, Object> item = new LinkedHashMap<String, Object>();
                item.put("phone", target.phone);
                item.put("params", target.params);
                targets.add(item);
            }
        }
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("requestId", req.requestId);
        body.put("templateId", req.templateId);
        body.put("targets", targets);
        return post("/openapi/v1/sms/batch", body).path("data").path("batchId").asText();
    }

    public String verifyCodeSend(VerifyCodeSendRequest req) {
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("requestId", req.requestId);
        body.put("phone", req.phone);
        body.put("templateId", req.templateId);
        body.put("scene", req.scene);
        body.put("captchaToken", req.captchaToken);
        return post("/openapi/v1/verify-code/send", body).path("data").path("messageId").asText();
    }

    public boolean verifyCodeVerify(VerifyCodeVerifyRequest req) {
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("phone", req.phone);
        body.put("scene", req.scene);
        body.put("code", req.code);
        return post("/openapi/v1/verify-code/verify", body).path("data").path("ok").asBoolean();
    }

    private JsonNode post(String path, Map<String, Object> body) {
        String payload = toJson(body);
        byte[] payloadBytes = payload.getBytes(StandardCharsets.UTF_8);
        String timestamp = String.valueOf(System.currentTimeMillis());
        String nonce = UUID.randomUUID().toString();
        String sign = ClientSigner.sign(config.appSecret, config.appKey, timestamp, nonce,
            payload.getBytes(StandardCharsets.UTF_8));
        HttpPost post = new HttpPost(baseUrl + path);
        post.setHeader("X-App-Key", config.appKey);
        post.setHeader("X-Timestamp", timestamp);
        post.setHeader("X-Nonce", nonce);
        post.setHeader("X-Sign", sign);
        post.setHeader("Idempotency-Key", idempotencyKey(payload, payloadBytes));
        post.setHeader("Content-Digest", contentDigest(payloadBytes));
        post.setHeader("Content-Type", "application/json;charset=UTF-8");
        post.setEntity(new StringEntity(payload, StandardCharsets.UTF_8));
        try (CloseableHttpResponse response = http.execute(post)) {
            HttpEntity entity = response.getEntity();
            JsonNode root = json.readTree(EntityUtils.toString(entity, StandardCharsets.UTF_8));
            int code = root.path("code").asInt();
            if (code != 0) {
                throw new SmsApiException(code, root.path("message").asText());
            }
            return root;
        } catch (SmsApiException e) {
            throw e;
        } catch (Exception e) {
            throw new SmsApiException(-1, e.getMessage());
        }
    }

    private String toJson(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String idempotencyKey(String payload, byte[] payloadBytes) {
        String seed = payload;
        try {
            Object parsed = json.readValue(payload, Map.class);
            if (parsed instanceof Map) {
                Object requestId = ((Map<?, ?>) parsed).get("requestId");
                if (requestId != null) {
                    seed = String.valueOf(requestId);
                }
            }
        } catch (Exception ignored) {
            // 回退到整包哈希
        }
        return "idem-" + sha256Hex(seed.getBytes(StandardCharsets.UTF_8));
    }

    private String contentDigest(byte[] payloadBytes) {
        return "sha-256=:" + Base64.getEncoder().encodeToString(sha256(payloadBytes)) + ":";
    }

    private byte[] sha256(byte[] input) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(input);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JVM 不支持 SHA-256", e);
        }
    }

    private String sha256Hex(byte[] input) {
        byte[] digest = sha256(input);
        StringBuilder hex = new StringBuilder(digest.length * 2);
        for (byte b : digest) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16))
                .append(Character.forDigit(b & 0xF, 16));
        }
        return hex.toString();
    }

    @Override
    public void close() {
        try {
            http.close();
        } catch (Exception ignored) {
            // ignore close failure
        }
    }
}
