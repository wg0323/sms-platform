package com.company.sms.channel.adapter.juhe;

import com.company.sms.channel.spi.SmsChannelAdapter;
import com.company.sms.common.dto.*;
import com.company.sms.common.enums.*;
import com.company.sms.common.spi.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Component
public class JuheAdapter implements SmsChannelAdapter {

    private final Supplier<RestClient> clientFactory;
    private final ObjectMapper json = new ObjectMapper();

    public JuheAdapter() {
        this(JuheAdapter::defaultClient);
    }

    private static RestClient defaultClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        return RestClient.builder().requestFactory(factory).build();
    }

    JuheAdapter(Supplier<RestClient> clientFactory) {
        this.clientFactory = clientFactory;
    }

    @Override
    public Provider provider() {
        return Provider.JUHE;
    }

    @Override
    public SendResult send(Map<String, String> credential, SendCommand command) {
        String endpoint = credential.getOrDefault("endpoint", "http://v.juhe.cn");
        String tplValue = command.params().entrySet().stream()
            .map(e -> "#" + e.getKey() + "#=" + e.getValue())
            .collect(Collectors.joining("&"));
        String url = endpoint + "/sms/send?key=" + encode(credential.get("key"))
            + "&mobile=" + encode(command.phone())
            + "&tpl_id=" + encode(command.vendorTemplateId())
            + "&tpl_value=" + encode(tplValue)
            + "&dtype=json";
        try {
            String body = clientFactory.get().get().uri(URI.create(url))
                .retrieve().body(String.class);
            JsonNode node = json.readTree(body);
            int code = node.path("error_code").asInt(-1);
            if (code == 0) {
                return new SendResult(true, node.path("result").path("sid").asText(),
                    ProviderErrorCode.SUCCESS, null);
            }
            String reason = node.path("reason").asText();
            return new SendResult(false, null, mapError(code, reason), reason);
        } catch (ResourceAccessException e) {
            return new SendResult(false, null, ProviderErrorCode.TIMEOUT, e.getMessage());
        } catch (Exception e) {
            return new SendResult(false, null, ProviderErrorCode.SERVER_ERROR, e.getMessage());
        }
    }

    static ProviderErrorCode mapError(int code, String reason) {
        if (code == 205404) {
            return ProviderErrorCode.INVALID_PHONE;
        }
        if (code == 205402 || code == 205403) {
            return ProviderErrorCode.TEMPLATE_ERROR;
        }
        String text = reason == null ? "" : reason;
        if (text.contains("频率") || text.contains("限制")) {
            return ProviderErrorCode.RATE_LIMIT;
        }
        if (text.contains("余额") || text.contains("欠费")) {
            return ProviderErrorCode.BALANCE_INSUFFICIENT;
        }
        return ProviderErrorCode.SERVER_ERROR;
    }

    private String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
