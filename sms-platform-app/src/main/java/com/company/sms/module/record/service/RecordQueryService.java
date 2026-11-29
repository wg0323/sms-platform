package com.company.sms.module.record.service;

import com.company.sms.common.PageResult;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.LocalDateTime;

public interface RecordQueryService {

    @Schema(description = "发送记录视图")
    record RecordView(
        @Schema(description = "消息 ID") String messageId,
        @Schema(description = "应用 ID（字符串形式）", type = "string") long appId,
        @Schema(description = "短信类型：VERIFY/NOTIFY/MARKETING") String type,
        @Schema(description = "脱敏手机号") String phoneMask,
        @Schema(description = "状态：PENDING/SENDING/ACCEPTED/SUCCESS/FAILED/EXPIRED") String status,
        @Schema(description = "错误码，成功时为空") String errorCode,
        @Schema(description = "错误描述，成功时为空") String errorMsg,
        @Schema(description = "通道 ID，未路由时为空", type = "string") Long channelId,
        @Schema(description = "创建时间") LocalDateTime createdAt,
        @Schema(description = "服务商受理时间") LocalDateTime acceptedAt) {
    }

    PageResult<RecordView> search(Long appId, String status, LocalDate from, LocalDate to,
                                  int page, int size);
}
