package com.company.sms.module.template.controller;

import com.company.sms.common.ApiResponse;
import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.model.SmsType;
import com.company.sms.module.template.model.SmsTemplate;
import com.company.sms.module.template.model.SmsTemplateChannel;
import com.company.sms.infra.idempotency.Idempotent;
import com.company.sms.module.template.service.TemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "管理端-模板", description = "短信模板及其通道绑定的管理")
@RestController
@RequestMapping("/admin/api/templates")
@RequiredArgsConstructor
public class TemplateAdminController {

    private final TemplateService templateService;

    @Operation(summary = "查询应用模板", description = "按应用 ID 返回模板列表；需要管理员登录")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功")
    @GetMapping
    public ApiResponse<List<TemplateView>> list(
            @Parameter(description = "应用 ID", required = true) @RequestParam long appId) {
        return ApiResponse.ok(templateService.listByApp(appId).stream().map(TemplateAdminController::view).toList());
    }

    @Operation(summary = "创建模板", description = "type 取 VERIFY/NOTIFY/MARKETING；需要管理员角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "创建成功，返回模板 ID")
    @Idempotent
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Long> create(
            @Parameter(description = "幂等键，8~128 位 [A-Za-z0-9_-]，同一操作重试必须复用", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "请求体摘要，sha-256=:<base64>:，由客户端按实际 body 计算", required = true)
            @RequestHeader(value = "Content-Digest", required = false) String contentDigest,
            @Valid @RequestBody TemplateCreateRequest req) {
        SmsType type;
        try {
            type = SmsType.valueOf(req.type());
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "type 非法");
        }
        return ApiResponse.ok(templateService.create(req.appId(), req.name(), type, req.content()));
    }

    @Operation(summary = "绑定模板通道", description = "把模板绑定到通道并记录服务商模板 ID 与签名；需要管理员角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "绑定成功")
    @Idempotent
    @PostMapping("/{id}/channels")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> bind(
            @Parameter(description = "模板 ID", required = true) @PathVariable long id,
            @Parameter(description = "幂等键，8~128 位 [A-Za-z0-9_-]，同一操作重试必须复用", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "请求体摘要，sha-256=:<base64>:，由客户端按实际 body 计算", required = true)
            @RequestHeader(value = "Content-Digest", required = false) String contentDigest,
            @Valid @RequestBody BindRequest req) {
        templateService.bindChannel(id, req.channelId(), req.providerTemplateId(), req.signName());
        return ApiResponse.ok(null);
    }

    @Operation(summary = "查询模板通道绑定", description = "返回指定模板的全部通道绑定")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功")
    @GetMapping("/{id}/channels")
    public ApiResponse<List<BindingView>> bindings(
            @Parameter(description = "模板 ID", required = true) @PathVariable long id) {
        return ApiResponse.ok(templateService.bindingsOf(id).stream()
            .map(TemplateAdminController::binding).toList());
    }

    private static TemplateView view(SmsTemplate template) {
        return new TemplateView(template.id, template.appId, template.name, template.type,
            template.content, template.status);
    }

    private static BindingView binding(SmsTemplateChannel binding) {
        return new BindingView(binding.id, binding.templateId, binding.channelId,
            binding.providerTemplateId, binding.signName);
    }

    @Schema(description = "模板创建请求")
    public record TemplateCreateRequest(
        @Schema(description = "应用 ID", example = "1") long appId,
        @Schema(description = "模板名称", example = "登录验证码") @NotBlank String name,
        @Schema(description = "短信类型：VERIFY/NOTIFY/MARKETING", example = "VERIFY") @NotBlank String type,
        @Schema(description = "模板内容，占位符形如 {code}", example = "您的验证码是 {code}，5 分钟内有效") @NotBlank String content) {
    }

    @Schema(description = "模板通道绑定请求")
    public record BindRequest(
        @Schema(description = "通道 ID", example = "1") long channelId,
        @Schema(description = "服务商模板 ID", example = "SMS_123456789") @NotBlank String providerTemplateId,
        @Schema(description = "短信签名", example = "短信平台") @NotBlank String signName) {
    }

    @Schema(description = "模板视图")
    public record TemplateView(
        @Schema(description = "模板 ID（字符串形式）", type = "string") Long id,
        @Schema(description = "应用 ID（字符串形式）", type = "string") Long appId,
        @Schema(description = "模板名称") String name,
        @Schema(description = "短信类型：VERIFY/NOTIFY/MARKETING") String type,
        @Schema(description = "模板内容") String content,
        @Schema(description = "状态：0-停用，1-启用") Integer status) {
    }

    @Schema(description = "模板通道绑定视图")
    public record BindingView(
        @Schema(description = "绑定 ID（字符串形式）", type = "string") Long id,
        @Schema(description = "模板 ID（字符串形式）", type = "string") Long templateId,
        @Schema(description = "通道 ID（字符串形式）", type = "string") Long channelId,
        @Schema(description = "服务商模板 ID") String providerTemplateId,
        @Schema(description = "短信签名") String signName) {
    }
}
