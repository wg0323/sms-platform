package com.company.sms.module.blacklist.service;

import com.company.sms.common.PageResult;
import com.company.sms.common.model.SmsType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

public interface BlacklistService {

    @Schema(description = "黑名单视图")
    record BlacklistView(
        @Schema(description = "记录 ID（字符串形式）", type = "string") long id,
        @Schema(description = "生效范围：GLOBAL/APP") String scope,
        @Schema(description = "应用 ID，GLOBAL 时为空", type = "string") Long appId,
        @Schema(description = "类型范围：ALL/MARKETING") String typeScope,
        @Schema(description = "手机号哈希前缀，用于辨认") String phoneHashPrefix,
        @Schema(description = "加入原因") String reason,
        @Schema(description = "失效时间，为空表示永久") LocalDateTime expiresAt) {
    }

    boolean isBlocked(long appId, String phoneHash, SmsType type);

    long add(String scope, Long appId, String typeScope, String phone,
             String reason, LocalDateTime expiresAt);

    PageResult<BlacklistView> list(int page, int size);

    void delete(long id);
}
