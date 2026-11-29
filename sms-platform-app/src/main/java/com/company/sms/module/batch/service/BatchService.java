package com.company.sms.module.batch.service;

import com.company.sms.common.PageResult;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.batch.model.BatchCreateCommand;
import com.company.sms.module.batch.model.BatchView;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

public interface BatchService {

    @Schema(description = "批次明细视图")
    record BatchRecordView(
        @Schema(description = "消息 ID") String messageId,
        @Schema(description = "脱敏手机号") String phoneMask,
        @Schema(description = "状态：PENDING/SENDING/ACCEPTED/SUCCESS/FAILED/EXPIRED") String status,
        @Schema(description = "错误码，成功时为空") String errorCode,
        @Schema(description = "创建时间") LocalDateTime createdAt) {
    }

    @Schema(description = "批次详情")
    record BatchDetail(
        @Schema(description = "批次汇总") BatchView batch,
        @Schema(description = "分页明细") PageResult<BatchRecordView> records) {
    }

    BatchView create(SmsApp app, BatchCreateCommand command);

    BatchDetail query(long appId, String batchId, int page, int size);
}
