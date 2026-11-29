package com.company.sms.module.send.model;

import com.company.sms.common.model.Provider;

import java.util.Map;

public record RouteTarget(long channelId, Provider provider, Map<String, String> credential,
                          String vendorTemplateId, String signName) {
}
