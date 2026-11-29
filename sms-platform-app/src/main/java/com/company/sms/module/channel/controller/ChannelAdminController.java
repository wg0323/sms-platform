package com.company.sms.module.channel.controller;

import com.company.sms.common.ApiResponse;
import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.model.Provider;
import com.company.sms.common.model.SmsType;
import com.company.sms.infra.idempotency.Idempotent;
import com.company.sms.module.channel.service.ChannelService;
import com.company.sms.module.channel.service.ChannelService.ChannelView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "管理端-通道", description = "短信通道的查询与创建，配置中的密钥脱敏返回")
@RestController
@RequestMapping("/admin/api/channels")
@RequiredArgsConstructor
public class ChannelAdminController {

    private final ChannelService channelService;

    @Operation(summary = "查询通道列表", description = "返回全部通道，config 中的敏感值已脱敏")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功")
    @GetMapping
    public ApiResponse<List<ChannelView>> list() {
        return ApiResponse.ok(channelService.listMasked());
    }

    @Operation(summary = "创建通道", description = "provider 取 ALIYUN/JUHE，supportedTypes 取 VERIFY/NOTIFY/MARKETING；需要管理员角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "创建成功，返回通道 ID")
    @Idempotent
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Long> create(
            @Parameter(description = "幂等键，8~128 位 [A-Za-z0-9_-]，同一操作重试必须复用", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "请求体摘要，sha-256=:<base64>:，由客户端按实际 body 计算", required = true)
            @RequestHeader(value = "Content-Digest", required = false) String contentDigest,
            @Valid @RequestBody ChannelCreateRequest req) {
        try {
            Provider provider = Provider.valueOf(req.provider());
            List<SmsType> types = req.supportedTypes().stream().map(SmsType::valueOf).toList();
            return ApiResponse.ok(channelService.create(provider, req.name(), req.config(),
                types, req.priority(), req.qpsLimit()));
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "provider/supportedTypes 非法");
        }
    }

    @Operation(summary = "更新通道", description = "编辑名称、支持类型、优先级、QPS 与配置；配置中 ****** 的项沿用原值，厂商不可修改；需要管理员角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "更新成功")
    @Idempotent
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> update(
            @Parameter(description = "通道 ID", required = true) @PathVariable long id,
            @Parameter(description = "幂等键，8~128 位 [A-Za-z0-9_-]，同一操作重试必须复用", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "请求体摘要，sha-256=:<base64>:，由客户端按实际 body 计算", required = true)
            @RequestHeader(value = "Content-Digest", required = false) String contentDigest,
            @Valid @RequestBody ChannelUpdateRequest req) {
        channelService.update(id, req.name(), req.config(), parseTypes(req.supportedTypes()),
            req.priority(), req.qpsLimit());
        return ApiResponse.ok(null);
    }

    @Operation(summary = "启用或停用通道", description = "停用后路由立即跳过该通道；需要管理员角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "状态已更新")
    @Idempotent
    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> updateStatus(
            @Parameter(description = "通道 ID", required = true) @PathVariable long id,
            @Parameter(description = "幂等键，8~128 位 [A-Za-z0-9_-]，同一操作重试必须复用", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "请求体摘要，sha-256=:<base64>:，由客户端按实际 body 计算", required = true)
            @RequestHeader(value = "Content-Digest", required = false) String contentDigest,
            @Valid @RequestBody ChannelStatusRequest req) {
        channelService.updateStatus(id, req.status());
        return ApiResponse.ok(null);
    }

    @Operation(summary = "删除通道", description = "仅当通道未被模板绑定且无发送记录时可删除，否则请改用停用；需要管理员角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "删除成功")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> delete(
            @Parameter(description = "通道 ID", required = true) @PathVariable long id) {
        channelService.delete(id);
        return ApiResponse.ok(null);
    }

    private List<SmsType> parseTypes(List<String> types) {
        try {
            return types.stream().map(SmsType::valueOf).toList();
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "supportedTypes 非法");
        }
    }

    @Schema(description = "通道创建请求")
    public record ChannelCreateRequest(
        @Schema(description = "服务商：ALIYUN 或 JUHE", example = "ALIYUN") @NotBlank String provider,
        @Schema(description = "通道名称", example = "阿里云主通道") @NotBlank String name,
        @Schema(description = "服务商配置，如 accessKeyId/accessKeySecret/signName") @NotEmpty Map<String, String> config,
        @Schema(description = "支持的短信类型", example = "[\"VERIFY\",\"NOTIFY\"]") @NotEmpty List<String> supportedTypes,
        @Schema(description = "路由优先级，数值越小越优先", example = "10") int priority,
        @Schema(description = "单通道 QPS 上限", example = "100") int qpsLimit) {
    }

    @Schema(description = "通道更新请求")
    public record ChannelUpdateRequest(
        @Schema(description = "通道名称", example = "阿里云主通道") @NotBlank String name,
        @Schema(description = "服务商配置，密钥项回显 ****** 时沿用原值") @NotEmpty Map<String, String> config,
        @Schema(description = "支持的短信类型", example = "[\"VERIFY\",\"NOTIFY\"]") @NotEmpty List<String> supportedTypes,
        @Schema(description = "路由优先级，数值越小越优先", example = "10") int priority,
        @Schema(description = "单通道 QPS 上限", example = "100") int qpsLimit) {
    }

    @Schema(description = "通道启停请求")
    public record ChannelStatusRequest(
        @Schema(description = "状态：0-停用，1-启用", example = "0") @Min(0) @Max(1) int status) {
    }
}
