package com.company.sms.module.send.service.impl;

import com.company.sms.common.model.Provider;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.channel.support.ChannelCredentialFactory;
import com.company.sms.module.channel.model.SmsChannel;
import com.company.sms.module.channel.mapper.SmsChannelMapper;
import com.company.sms.module.send.model.RouteTarget;
import com.company.sms.module.template.model.SmsTemplateChannel;
import com.company.sms.module.template.mapper.SmsTemplateChannelMapper;
import com.company.sms.module.send.service.RoutingService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class RoutingServiceImpl implements RoutingService {

    private final SmsTemplateChannelMapper bindingMapper;
    private final SmsChannelMapper channelMapper;
    private final ChannelCredentialFactory credentialFactory;
    private final ObjectMapper json;

    @Override
    public List<RouteTarget> candidates(SmsApp app, long templateId) {
        Map<Long, SmsTemplateChannel> bindings = new HashMap<>();
        bindingMapper.listByTemplate(templateId).forEach(b -> bindings.put(b.channelId, b));
        List<SmsChannel> enabled = channelMapper.listEnabled();
        enabled.sort(Comparator.comparingInt(c -> c.priority));
        List<SmsChannel> ordered = new ArrayList<>();
        for (Long id : policyOrder(app, bindings.keySet())) {
            enabled.stream().filter(c -> Objects.equals(c.id, id)).findFirst().ifPresent(ordered::add);
        }
        enabled.stream().filter(c -> !ordered.contains(c)).forEach(ordered::add);
        List<RouteTarget> targets = new ArrayList<>();
        for (SmsChannel channel : ordered) {
            SmsTemplateChannel binding = bindings.get(channel.id);
            if (binding == null) {
                continue;
            }
            targets.add(new RouteTarget(channel.id, Provider.valueOf(channel.provider),
                credentialFactory.credentialOf(channel.id), binding.providerTemplateId, binding.signName));
        }
        return targets;
    }

    private List<Long> policyOrder(SmsApp app, Set<Long> boundIds) {
        if (app.routePolicy == null || app.routePolicy.isBlank()) {
            return List.of();
        }
        try {
            JsonNode root = json.readTree(app.routePolicy);
            List<Long> ids = new ArrayList<>();
            for (JsonNode node : root) {
                if (node.path("channelIds").isArray()) {
                    node.path("channelIds").forEach(n -> ids.add(n.asLong()));
                }
            }
            ids.retainAll(boundIds);
            return ids;
        } catch (Exception e) {
            return List.of();
        }
    }
}
