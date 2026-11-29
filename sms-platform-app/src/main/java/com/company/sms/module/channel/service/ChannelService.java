package com.company.sms.module.channel.service;

import com.company.sms.common.model.Provider;
import com.company.sms.common.model.SmsType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Map;

public interface ChannelService {

    @Schema(description = "通道视图")
    record ChannelView(
        @Schema(description = "通道 ID（字符串形式）", type = "string") long id,
        @Schema(description = "服务商：ALIYUN/JUHE") String provider,
        @Schema(description = "通道名称") String name,
        @Schema(description = "服务商配置，敏感值已脱敏") Map<String, String> config,
        @Schema(description = "支持的类型列表") List<String> supportedTypes,
        @Schema(description = "路由优先级，越小越优先") int priority,
        @Schema(description = "单通道 QPS 上限") int qpsLimit,
        @Schema(description = "状态：0-停用，1-启用") int status) {
    }

    long create(Provider provider, String name, Map<String, String> config,
                List<SmsType> types, int priority, int qpsLimit);

    void update(long id, String name, Map<String, String> config,
                List<SmsType> types, int priority, int qpsLimit);

    void updateStatus(long id, int status);

    void delete(long id);

    List<ChannelView> listMasked();

    Map<String, String> configOf(long channelId);
}
