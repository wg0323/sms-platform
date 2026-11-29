package com.company.sms.module.send.controller;

import com.company.sms.common.ApiResponse;
import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.send.model.SendOutcome;
import com.company.sms.module.send.model.SendRequest;
import com.company.sms.infra.idempotency.Idempotent;
import com.company.sms.openapi.OpenApiAppContext;
import com.company.sms.module.send.service.SendService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "OpenAPI-短信", description = "应用签名鉴权后的单条短信发送与状态查询")
@RestController
@RequestMapping("/openapi/v1/sms")
@RequiredArgsConstructor
public class SmsOpenApiController {

    private final SendService sendService;

    @Operation(summary = "发送单条短信", description = "需签名鉴权；requestId 相同且参数一致时返回首次结果，不重复下发")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "受理成功，返回消息 ID 与状态")
    @Idempotent
    @PostMapping("/send")
    public ApiResponse<SendResultView> send(
            @Parameter(description = "幂等键，8~128 位 [A-Za-z0-9_-]，同一操作重试必须复用", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "请求体摘要，sha-256=:<base64>:，由客户端按实际 body 计算", required = true)
            @RequestHeader(value = "Content-Digest", required = false) String contentDigest,
            @Valid @RequestBody SendBody body, HttpServletRequest http) {
        SmsApp app = (SmsApp) http.getAttribute(OpenApiAppContext.ATTR_APP);
        SendOutcome outcome = sendService.send(app, new SendRequest(
            body.requestId(), body.phone(), body.templateId(), body.params(),
            body.scene() == null ? body.templateId() : body.scene(),
            body.captchaToken(), http.getRemoteAddr()));
        return ApiResponse.ok(new SendResultView(outcome.messageId(), outcome.status()));
    }

    @Operation(summary = "查询发送状态", description = "按消息 ID 查询当前状态；记录不存在时返回参数错误")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功")
    @GetMapping("/records/{messageId}")
    public ApiResponse<SendResultView> query(
            @Parameter(description = "消息 ID", required = true) @PathVariable String messageId,
            HttpServletRequest http) {
        SmsApp app = (SmsApp) http.getAttribute(OpenApiAppContext.ATTR_APP);
        return sendService.queryStatus(app.id, messageId)
            .map(outcome -> ApiResponse.ok(new SendResultView(outcome.messageId(), outcome.status())))
            .orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID, "记录不存在"));
    }

    @Schema(description = "短信发送请求")
    public record SendBody(
        @Schema(description = "调用方请求 ID，用于幂等", example = "req-20261128-001") @NotBlank String requestId,
        @Schema(description = "接收手机号", example = "13800000000") @NotBlank String phone,
        @Schema(description = "模板 ID", example = "1") @NotBlank String templateId,
        @Schema(description = "模板占位符参数") Map<String, String> params,
        @Schema(description = "频控场景标识，默认取模板 ID") String scene,
        @Schema(description = "人机校验令牌，模板要求校验时必填") String captchaToken) {
    }

    @Schema(description = "短信发送结果")
    public record SendResultView(
        @Schema(description = "消息 ID") String messageId,
        @Schema(description = "状态：PENDING/SENDING/ACCEPTED/SUCCESS/FAILED/EXPIRED") String status) {
    }
}
