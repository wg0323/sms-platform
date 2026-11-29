package com.company.sms.module.batch.controller;

import com.company.sms.common.ApiResponse;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.batch.model.BatchCreateCommand;
import com.company.sms.module.batch.model.BatchTarget;
import com.company.sms.module.batch.model.BatchView;
import com.company.sms.infra.idempotency.Idempotent;
import com.company.sms.openapi.OpenApiAppContext;
import com.company.sms.module.batch.service.BatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "OpenAPI-批量短信", description = "批量任务创建与明细查询，明细由后台 Worker 异步派发")
@RestController
@RequestMapping("/openapi/v1/sms")
@RequiredArgsConstructor
public class BatchOpenApiController {

    private final BatchService batchService;

    @Operation(summary = "创建批量任务", description = "单次最多 5000 个号码；requestId 相同返回已有任务")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "创建成功，返回批次信息")
    @Idempotent
    @PostMapping("/batch")
    public ApiResponse<BatchView> create(
            @Parameter(description = "幂等键，8~128 位 [A-Za-z0-9_-]，同一操作重试必须复用", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "请求体摘要，sha-256=:<base64>:，由客户端按实际 body 计算", required = true)
            @RequestHeader(value = "Content-Digest", required = false) String contentDigest,
            @Valid @RequestBody BatchBody body, HttpServletRequest http) {
        SmsApp app = (SmsApp) http.getAttribute(OpenApiAppContext.ATTR_APP);
        List<BatchTarget> targets = body.targets().stream()
            .map(t -> new BatchTarget(t.phone(), t.params()))
            .toList();
        return ApiResponse.ok(batchService.create(app,
            new BatchCreateCommand(body.requestId(), body.templateId(), targets)));
    }

    @Operation(summary = "查询批量任务", description = "返回批次汇总与分页明细；只能查询本应用的任务")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功")
    @GetMapping("/batches/{batchId}")
    public ApiResponse<BatchService.BatchDetail> query(
            @Parameter(description = "批次 ID", required = true) @PathVariable String batchId,
            @Parameter(description = "页码，从 1 开始") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页条数，默认 20") @RequestParam(defaultValue = "20") int size,
            HttpServletRequest http) {
        SmsApp app = (SmsApp) http.getAttribute(OpenApiAppContext.ATTR_APP);
        return ApiResponse.ok(batchService.query(app.id, batchId, page, size));
    }

    @Schema(description = "批量发送目标")
    public record BatchTargetBody(
        @Schema(description = "接收手机号", example = "13800000000") @NotBlank String phone,
        @Schema(description = "模板占位符参数") Map<String, String> params) {
    }

    @Schema(description = "批量任务创建请求")
    public record BatchBody(
        @Schema(description = "调用方请求 ID，用于幂等", example = "batch-20261128-001") @NotBlank String requestId,
        @Schema(description = "模板 ID", example = "1") @NotBlank String templateId,
        @Schema(description = "接收号码列表，最多 5000 条") @NotEmpty List<BatchTargetBody> targets) {
    }
}
