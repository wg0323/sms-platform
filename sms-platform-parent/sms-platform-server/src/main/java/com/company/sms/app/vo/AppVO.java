package com.company.sms.app.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "应用视图")
public record AppVO(
    @Schema(description = "应用 ID（字符串形式）", type = "string") long id,
    @Schema(description = "应用名称") String appName,
    @Schema(description = "应用 Key") String appKey,
    @Schema(description = "状态：0-禁用，1-正常") int status,
    @Schema(description = "路由策略") String routePolicy,
    @Schema(description = "验证码类每日配额") int quotaVerifyDaily,
    @Schema(description = "通知类每日配额") int quotaNotifyDaily,
    @Schema(description = "营销类每日配额") int quotaMarketingDaily,
    @Schema(description = "应用级 QPS 上限") int qpsLimit,
    @Schema(description = "人机校验模式：REQUIRED/OPTIONAL/OFF") String captchaMode,
    @Schema(description = "回执回调地址") String callbackUrl,
    @Schema(description = "IP 白名单") String allowedIps,
    @Schema(description = "备注") String remark) {
}
