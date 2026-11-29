package com.company.sms.module.batch.model;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "批次视图")
public record BatchView(
    @Schema(description = "批次 ID") String batchId,
    @Schema(description = "状态：PENDING/RUNNING/DONE") String status,
    @Schema(description = "号码总数") int total,
    @Schema(description = "已受理数") int accepted,
    @Schema(description = "被拒绝数") int rejected) {
}
