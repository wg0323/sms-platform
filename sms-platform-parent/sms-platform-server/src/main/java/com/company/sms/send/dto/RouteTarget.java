package com.company.sms.send.dto;

import com.company.sms.common.spi.Provider;

import java.util.Map;

public record RouteTarget(long channelId, Provider provider, Map<String, String> credential,
                          String vendorTemplateId, String signName) {
}
