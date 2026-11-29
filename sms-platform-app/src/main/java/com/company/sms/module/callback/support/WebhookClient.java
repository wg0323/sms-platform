package com.company.sms.module.callback.support;

import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Component
public class WebhookClient {

    private final RestClient client;

    public WebhookClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    public boolean post(String url, String body, String timestamp, String sign) {
        try {
            return client.post().uri(url)
                .header("X-Sms-Timestamp", timestamp)
                .header("X-Sms-Sign", sign)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity()
                .getStatusCode()
                .is2xxSuccessful();
        } catch (Exception e) {
            return false;
        }
    }
}
