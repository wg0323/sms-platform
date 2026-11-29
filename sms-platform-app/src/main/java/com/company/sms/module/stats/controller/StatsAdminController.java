package com.company.sms.module.stats.controller;

import com.company.sms.common.ApiResponse;
import com.company.sms.module.stats.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "管理端-统计", description = "短信发送量的汇总与趋势查询")
@RestController
@RequestMapping("/admin/api/stats")
@RequiredArgsConstructor
public class StatsAdminController {

    private static final int DEFAULT_DAYS = 7;

    private final StatsService statsService;
    private final Clock clock;

    @Operation(summary = "统计汇总", description = "按应用与类型汇总总量、受理、成功、失败与过期；默认最近 7 天")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功")
    @GetMapping("/overview")
    public ApiResponse<List<StatsService.StatRow>> overview(
            @Parameter(description = "起始日期，格式 yyyy-MM-dd，默认 7 天前") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "结束日期，格式 yyyy-MM-dd，默认今天") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "应用 ID，可为空表示全部") @RequestParam(required = false) Long appId) {
        LocalDate end = to == null ? LocalDate.now(clock) : to;
        LocalDate start = from == null ? end.minusDays(DEFAULT_DAYS - 1) : from;
        return ApiResponse.ok(statsService.overview(start, end, appId));
    }

    @Operation(summary = "发送趋势", description = "按天返回总量、成功与失败；默认最近 7 天")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功")
    @GetMapping("/trend")
    public ApiResponse<List<StatsService.TrendPoint>> trend(
            @Parameter(description = "起始日期，格式 yyyy-MM-dd，默认 7 天前") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "结束日期，格式 yyyy-MM-dd，默认今天") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "应用 ID，可为空表示全部") @RequestParam(required = false) Long appId) {
        LocalDate end = to == null ? LocalDate.now(clock) : to;
        LocalDate start = from == null ? end.minusDays(DEFAULT_DAYS - 1) : from;
        return ApiResponse.ok(statsService.trend(start, end, appId));
    }
}
