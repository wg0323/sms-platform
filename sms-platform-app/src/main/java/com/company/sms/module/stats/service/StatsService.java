package com.company.sms.module.stats.service;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.util.List;

public interface StatsService {

    @Schema(description = "统计汇总行")
    record StatRow(
        @Schema(description = "应用 ID（字符串形式），为空表示全部", type = "string") Long appId,
        @Schema(description = "短信类型：VERIFY/NOTIFY/MARKETING") String type,
        @Schema(description = "总量") int total,
        @Schema(description = "服务商受理量") int accepted,
        @Schema(description = "成功量") int success,
        @Schema(description = "失败量") int failed,
        @Schema(description = "过期量") int expired) {
    }

    @Schema(description = "每日趋势")
    record TrendPoint(
        @Schema(description = "日期") LocalDate date,
        @Schema(description = "总量") int total,
        @Schema(description = "成功量") int success,
        @Schema(description = "失败量") int failed) {
    }

    List<StatRow> overview(LocalDate from, LocalDate to, Long appId);

    List<TrendPoint> trend(LocalDate from, LocalDate to, Long appId);
}
