package com.company.sms.channel.support;
import com.company.sms.channel.service.ChannelService;

import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ChannelCredentialFactory {

    private final ChannelService channelService;

    public ChannelCredentialFactory(ChannelService channelService) {
        this.channelService = channelService;
    }

    public Map<String, String> credentialOf(long channelId) {
        return channelService.configOf(channelId);
    }
}
