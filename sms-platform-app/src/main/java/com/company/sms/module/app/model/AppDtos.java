package com.company.sms.module.app.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public final class AppDtos {

    private AppDtos() {
    }

    @Schema(description = "应用创建/更新请求")
    public record AppCreateRequest(
        @Schema(description = "应用名称", example = "订单中心") @NotBlank String appName,
        @Schema(description = "路由策略（JSON 文本），如 [{\"channelIds\":[1,2]}]；空白表示按通道优先级路由", example = "[{\"channelIds\":[1,2]}]") String routePolicy,
        @Schema(description = "验证码类每日配额，0 表示不限", example = "5000") @Min(0) int quotaVerifyDaily,
        @Schema(description = "通知类每日配额，0 表示不限", example = "2000") @Min(0) int quotaNotifyDaily,
        @Schema(description = "营销类每日配额，0 表示不限", example = "200") @Min(0) int quotaMarketingDaily,
        @Schema(description = "应用级 QPS 上限", example = "50") @Min(1) int qpsLimit,
        @Schema(description = "人机校验模式：REQUIRED 必须 / OPTIONAL 可选 / OFF 关闭", example = "REQUIRED") @Pattern(regexp = "REQUIRED|OPTIONAL|OFF") String captchaMode,
        @Schema(description = "回执回调地址，为空表示不回调", example = "https://example.com/sms/callback") String callbackUrl,
        @Schema(description = "IP 白名单（JSON 数组），如 [\"10.0.0.1\"]；空白表示不限制", example = "[\"10.0.0.1\"]") String allowedIps,
        @Schema(description = "备注") String remark) {
    }

    @Schema(description = "应用凭证")
    public record AppSecretView(
        @Schema(description = "应用 ID（字符串形式）", type = "string") long id,
        @Schema(description = "应用 Key") String appKey,
        @Schema(description = "应用密钥，仅创建或重置时返回") String appSecret) {
    }

    @Schema(description = "应用启停请求")
    public record AppStatusRequest(
        @Schema(description = "状态：0-停用，1-启用", example = "0") @Min(0) @Max(1) int status) {
    }

    @Schema(description = "应用视图")
    public record AppView(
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
}
