package com.company.sms.module.channel.service.impl;

import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.model.Provider;
import com.company.sms.common.model.SmsType;
import com.company.sms.module.channel.model.SmsChannel;
import com.company.sms.module.channel.mapper.SmsChannelMapper;
import com.company.sms.infra.crypto.SecretCipher;
import com.company.sms.module.channel.service.ChannelService;
import com.company.sms.module.channel.service.ChannelService.ChannelView;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChannelServiceImpl implements ChannelService {

    private static final String MASK = "******";

    private final SmsChannelMapper mapper;
    private final SecretCipher cipher;
    private final ObjectMapper json;

    @Override
    public long create(Provider provider, String name, Map<String, String> config,
                       List<SmsType> types, int priority, int qpsLimit) {
        SmsChannel channel = new SmsChannel();
        channel.provider = provider.name();
        channel.name = name;
        channel.configEnc = cipher.encrypt(write(config));
        channel.supportedTypes = types.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
        channel.priority = priority;
        channel.qpsLimit = qpsLimit;
        channel.status = 1;
        mapper.insert(channel);
        return channel.id;
    }

    @Override
    public void update(long id, String name, Map<String, String> config,
                       List<SmsType> types, int priority, int qpsLimit) {
        SmsChannel channel = requireExisting(id);
        channel.name = name;
        channel.configEnc = cipher.encrypt(write(keepMasked(read(channel.configEnc), config)));
        channel.supportedTypes = types.stream().map(Enum::name).sorted().collect(Collectors.joining(","));
        channel.priority = priority;
        channel.qpsLimit = qpsLimit;
        mapper.update(channel);
    }

    @Override
    public void updateStatus(long id, int status) {
        requireExisting(id);
        mapper.updateStatus(id, status);
    }

    @Override
    public void delete(long id) {
        requireExisting(id);
        if (mapper.countReferences(id) > 0) {
            throw new BizException(ErrorCode.CHANNEL_IN_USE);
        }
        mapper.delete(id);
    }

    @Override
    public List<ChannelView> listMasked() {
        return mapper.listAll().stream().map(channel -> new ChannelView(
            channel.id, channel.provider, channel.name, mask(read(channel.configEnc)),
            List.of(channel.supportedTypes.split(",")), channel.priority, channel.qpsLimit,
            channel.status)).toList();
    }

    @Override
    public Map<String, String> configOf(long channelId) {
        SmsChannel channel = mapper.findById(channelId);
        if (channel == null || channel.status == null || channel.status != 1) {
            throw new BizException(ErrorCode.CHANNEL_UNAVAILABLE);
        }
        return read(channel.configEnc);
    }

    private Map<String, String> mask(Map<String, String> config) {
        Map<String, String> masked = new LinkedHashMap<>();
        config.forEach((key, value) -> {
            String lower = key.toLowerCase();
            boolean secret = lower.equals("key") || lower.endsWith("secret")
                || lower.endsWith("password") || lower.endsWith("apikey") || lower.endsWith("token");
            masked.put(key, secret ? MASK : value);
        });
        return masked;
    }

    /** 编辑回显的是脱敏值：未改动的密钥项沿用库内原值，避免掩码覆盖真实密钥。 */
    private Map<String, String> keepMasked(Map<String, String> stored, Map<String, String> input) {
        Map<String, String> merged = new LinkedHashMap<>(input);
        input.forEach((key, value) -> {
            if (!MASK.equals(value)) {
                return;
            }
            String original = stored.get(key);
            if (original == null) {
                merged.remove(key);
            } else {
                merged.put(key, original);
            }
        });
        return merged;
    }

    private SmsChannel requireExisting(long id) {
        SmsChannel channel = mapper.findById(id);
        if (channel == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "通道不存在");
        }
        return channel;
    }

    private String write(Map<String, String> config) {
        try {
            return json.writeValueAsString(config);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private Map<String, String> read(String enc) {
        try {
            return json.readValue(cipher.decrypt(enc), new TypeReference<Map<String, String>>() {
            });
        } catch (Exception e) {
            throw new IllegalStateException("bad channel config", e);
        }
    }
}
