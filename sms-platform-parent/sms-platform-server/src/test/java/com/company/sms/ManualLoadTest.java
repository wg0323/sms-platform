package com.company.sms;

import com.company.sms.openapi.security.OpenApiSigner;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

/**
 * 手工压测：需先按 T19 步骤启动应用与本地 WireMock 通道。
 * 环境变量：SMS_LOAD_BASE_URL、SMS_LOAD_APP_KEY、SMS_LOAD_APP_SECRET；
 * 可选：LOAD_RPS（默认 50）、LOAD_SECONDS（默认 600）、LOAD_TEMPLATE_ID（默认 1）。
 * 验收线：P99 ≤ 500ms，业务成功率 ≥ 99%。
 */
@Disabled("manual: set SMS_LOAD_* env vars and run against a local compose stack")
class ManualLoadTest {

    @Test
    void run() throws Exception {
        String baseUrl = require("SMS_LOAD_BASE_URL");
        String appKey = require("SMS_LOAD_APP_KEY");
        String appSecret = require("SMS_LOAD_APP_SECRET");
        int rps = Integer.parseInt(System.getenv().getOrDefault("LOAD_RPS", "50"));
        int seconds = Integer.parseInt(System.getenv().getOrDefault("LOAD_SECONDS", "600"));
        String templateId = System.getenv().getOrDefault("LOAD_TEMPLATE_ID", "1");

        ThreadPoolExecutor pool = new ThreadPoolExecutor(rps, rps, 0, TimeUnit.MILLISECONDS,
            new LinkedBlockingQueue<>());
        List<Long> latencies = Collections.synchronizedList(new ArrayList<>());
        List<Boolean> success = Collections.synchronizedList(new ArrayList<>());

        for (int second = 0; second < seconds; second++) {
            long deadline = System.currentTimeMillis() + 1000;
            List<Future<?>> batch = new ArrayList<>();
            for (int i = 0; i < rps; i++) {
                String requestId = "load-" + second + "-" + i;
                batch.add(pool.submit(() -> invoke(baseUrl, appKey, appSecret, templateId,
                    requestId, latencies, success)));
            }
            for (Future<?> future : batch) {
                future.get(10, TimeUnit.SECONDS);
            }
            long sleep = deadline - System.currentTimeMillis();
            if (sleep > 0) {
                Thread.sleep(sleep);
            }
        }
        pool.shutdownNow();

        List<Long> sorted = new ArrayList<>(latencies);
        Collections.sort(sorted);
        long ok = success.stream().filter(Boolean::booleanValue).count();
        System.out.printf("requests=%d success=%d rate=%.2f%% p50=%dms p95=%dms p99=%dms%n",
            sorted.size(), ok, sorted.isEmpty() ? 0 : ok * 100.0 / sorted.size(),
            percentile(sorted, 50), percentile(sorted, 95), percentile(sorted, 99));
    }

    private void invoke(String baseUrl, String appKey, String appSecret, String templateId,
                        String requestId, List<Long> latencies, List<Boolean> success) {
        long start = System.currentTimeMillis();
        boolean accepted = false;
        try {
            String body = "{\"requestId\":\"" + requestId + "\",\"phone\":\"13800001234\","
                + "\"templateId\":\"" + templateId + "\",\"params\":{},\"scene\":\"load\"}";
            String timestamp = String.valueOf(System.currentTimeMillis());
            String nonce = UUID.randomUUID().toString();
            String sign = OpenApiSigner.sign(appSecret, appKey, timestamp, nonce,
                body.getBytes(StandardCharsets.UTF_8));
            HttpURLConnection connection = (HttpURLConnection) new URL(
                baseUrl + "/openapi/v1/sms/send").openConnection();
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setRequestProperty("X-App-Key", appKey);
            connection.setRequestProperty("X-Timestamp", timestamp);
            connection.setRequestProperty("X-Nonce", nonce);
            connection.setRequestProperty("X-Sign", sign);
            connection.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
            int status = connection.getResponseCode();
            try (InputStream in = connection.getInputStream()) {
                String response = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                accepted = status == 200 && response.contains("\"code\":0");
            }
        } catch (Exception ignored) {
            accepted = false;
        } finally {
            latencies.add(System.currentTimeMillis() - start);
            success.add(accepted);
        }
    }

    private long percentile(List<Long> sorted, int percentile) {
        if (sorted.isEmpty()) {
            return 0;
        }
        int index = (int) Math.ceil(percentile / 100.0 * sorted.size()) - 1;
        return sorted.get(Math.max(0, Math.min(index, sorted.size() - 1)));
    }

    private String require(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("missing env " + name);
        }
        return value;
    }
}
