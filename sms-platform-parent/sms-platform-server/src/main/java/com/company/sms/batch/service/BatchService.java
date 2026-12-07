package com.company.sms.batch.service;

import com.company.sms.common.PageResult;
import com.company.sms.app.entity.SmsApp;
import com.company.sms.batch.dto.BatchCreateDTO;
import com.company.sms.batch.vo.BatchVO;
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
        @Schema(description = "批次汇总") BatchVO batch,
        @Schema(description = "分页明细") PageResult<BatchRecordView> records) {
    }

    BatchVO create(SmsApp app, BatchCreateDTO command);

    BatchDetail query(long appId, String batchId, int page, int size);
}
