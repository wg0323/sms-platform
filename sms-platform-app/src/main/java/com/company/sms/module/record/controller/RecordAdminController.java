package com.company.sms.module.record.controller;

import com.company.sms.common.ApiResponse;
import com.company.sms.common.PageResult;
import com.company.sms.module.record.service.RecordQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@Tag(name = "管理端-发送记录", description = "发送记录的多条件分页查询")
@RestController
@RequestMapping("/admin/api/records")
@RequiredArgsConstructor
public class RecordAdminController {

    private final RecordQueryService recordQueryService;

    @Operation(summary = "分页查询发送记录", description = "按应用、状态与日期范围过滤，按创建时间倒序；需要管理员登录")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功")
    @GetMapping
    public ApiResponse<PageResult<RecordQueryService.RecordView>> list(
            @Parameter(description = "应用 ID，可为空") @RequestParam(required = false) Long appId,
            @Parameter(description = "记录状态：PENDING/SENDING/ACCEPTED/SUCCESS/FAILED/EXPIRED") @RequestParam(required = false) String status,
            @Parameter(description = "起始日期，格式 yyyy-MM-dd") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "结束日期，格式 yyyy-MM-dd") @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "页码，从 1 开始") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页条数，默认 20") @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(recordQueryService.search(appId, status, from, to, page, size));
    }
}
