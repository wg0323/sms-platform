package com.company.sms.app.vo;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "应用凭证")
public record AppSecretVO(
    @Schema(description = "应用 ID（字符串形式）", type = "string") long id,
    @Schema(description = "应用 Key") String appKey,
    @Schema(description = "应用密钥，仅创建或重置时返回") String appSecret) {
}
