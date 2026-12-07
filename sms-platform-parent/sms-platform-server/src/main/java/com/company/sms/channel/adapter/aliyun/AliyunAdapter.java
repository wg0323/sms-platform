package com.company.sms.channel.adapter.aliyun;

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

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

@Component
public class AliyunAdapter implements SmsChannelAdapter {

    private final Supplier<RestClient> clientFactory;
    private final ObjectMapper json = new ObjectMapper();

    public AliyunAdapter() {
        this(AliyunAdapter::defaultClient);
    }

    private static RestClient defaultClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        return RestClient.builder().requestFactory(factory).build();
    }

    AliyunAdapter(Supplier<RestClient> clientFactory) {
        this.clientFactory = clientFactory;
    }

    @Override
    public Provider provider() {
        return Provider.ALIYUN;
    }

    @Override
    public SendResult send(Map<String, String> credential, SendCommand command) {
        String accessKeyId = credential.get("accessKeyId");
        String accessKeySecret = credential.get("accessKeySecret");
        String endpoint = credential.getOrDefault("endpoint", "https://dysmsapi.aliyuncs.com");
        Map<String, String> params = new HashMap<>();
        params.put("AccessKeyId", accessKeyId);
        params.put("Action", "SendSms");
        params.put("Format", "JSON");
        params.put("RegionId", credential.getOrDefault("regionId", "cn-hangzhou"));
        params.put("PhoneNumbers", command.phone());
        params.put("SignName", command.signName());
        params.put("SignatureMethod", "HMAC-SHA1");
        params.put("SignatureNonce", UUID.randomUUID().toString());
        params.put("SignatureVersion", "1.0");
        params.put("TemplateCode", command.vendorTemplateId());
        params.put("TemplateParam", toJson(command.params()));
        params.put("Timestamp", DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
            .withZone(ZoneOffset.UTC).format(Instant.now()));
        params.put("Version", "2017-05-25");
        params.put("Signature", AliyunSignature.sign("POST", params, accessKeySecret));
        try {
            String body = clientFactory.get().post().uri(endpoint)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .body(toForm(params))
                .retrieve()
                .body(String.class);
            JsonNode node = json.readTree(body);
            String code = node.path("Code").asText();
            if ("OK".equals(code)) {
                return new SendResult(true, node.path("BizId").asText(), ProviderErrorCode.SUCCESS, null);
            }
            return new SendResult(false, null, mapError(code), node.path("Message").asText());
        } catch (ResourceAccessException e) {
            return new SendResult(false, null, ProviderErrorCode.TIMEOUT, e.getMessage());
        } catch (Exception e) {
            return new SendResult(false, null, ProviderErrorCode.SERVER_ERROR, e.getMessage());
        }
    }

    @Override
    public StatusResult queryStatus(Map<String, String> credential, String providerMsgId,
                                    String phone, java.time.LocalDate sendDate) {
        String accessKeyId = credential.get("accessKeyId");
        String accessKeySecret = credential.get("accessKeySecret");
        String endpoint = credential.getOrDefault("endpoint", "https://dysmsapi.aliyuncs.com");
        Map<String, String> params = new HashMap<>();
        params.put("AccessKeyId", accessKeyId);
        params.put("Action", "QuerySendDetails");
        params.put("Format", "JSON");
        params.put("RegionId", credential.getOrDefault("regionId", "cn-hangzhou"));
        params.put("PhoneNumber", phone);
        params.put("SendDate", sendDate.format(DateTimeFormatter.BASIC_ISO_DATE));
        params.put("BizId", providerMsgId);
        params.put("PageSize", "1");
        params.put("CurrentPage", "1");
        params.put("SignatureMethod", "HMAC-SHA1");
        params.put("SignatureNonce", UUID.randomUUID().toString());
        params.put("SignatureVersion", "1.0");
        params.put("Timestamp", DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'")
            .withZone(ZoneOffset.UTC).format(Instant.now()));
        params.put("Version", "2017-05-25");
        params.put("Signature", AliyunSignature.sign("POST", params, accessKeySecret));
        try {
            String body = clientFactory.get().post().uri(endpoint)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .body(toForm(params))
                .retrieve()
                .body(String.class);
            JsonNode detail = json.readTree(body)
                .path("SmsSendDetailDTOs").path("SmsSendDetailDTO").path(0);
            int status = detail.path("SendStatus").asInt(-1);
            if (status == 3) {
                return new StatusResult(StatusResult.State.SUCCESS, null);
            }
            if (status == 2) {
                return new StatusResult(StatusResult.State.FAILED, "provider failed");
            }
            return StatusResult.unknown();
        } catch (Exception e) {
            return StatusResult.unknown();
        }
    }

    static ProviderErrorCode mapError(String code) {
        if (code == null) {
            return ProviderErrorCode.UNKNOWN;
        }
        if (code.startsWith("isv.BUSINESS_LIMIT_CONTROL")) {
            return ProviderErrorCode.RATE_LIMIT;
        }
        if (code.startsWith("isv.MOBILE_NUMBER_ILLEGAL")) {
            return ProviderErrorCode.INVALID_PHONE;
        }
        if (code.contains("TEMPLATE")) {
            return ProviderErrorCode.TEMPLATE_ERROR;
        }
        if (code.contains("SIGNATURE") || code.contains("SIGN_NAME")) {
            return ProviderErrorCode.SIGN_ERROR;
        }
        if (code.contains("AMOUNT_NOT_ENOUGH")) {
            return ProviderErrorCode.BALANCE_INSUFFICIENT;
        }
        return ProviderErrorCode.SERVER_ERROR;
    }

    private String toJson(Map<String, String> params) {
        try {
            return json.writeValueAsString(params);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String toForm(Map<String, String> params) {
        StringBuilder sb = new StringBuilder();
        params.forEach((key, value) -> {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(AliyunSignature.percentEncode(key)).append('=')
                .append(AliyunSignature.percentEncode(value));
        });
        return sb.toString();
    }
}
