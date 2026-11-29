package com.company.sms.module.blacklist.controller;

import com.company.sms.common.ApiResponse;
import com.company.sms.common.PageResult;
import com.company.sms.infra.idempotency.Idempotent;
import com.company.sms.module.blacklist.service.BlacklistService;
import com.company.sms.module.blacklist.service.BlacklistService.BlacklistView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@Tag(name = "管理端-黑名单", description = "号码黑名单的查询、新增与删除")
@RestController
@RequestMapping("/admin/api/blacklist")
@RequiredArgsConstructor
public class BlacklistAdminController {

    private final BlacklistService blacklistService;

    @Operation(summary = "分页查询黑名单", description = "按创建时间倒序返回黑名单记录；需要管理员登录")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功")
    @GetMapping
    public ApiResponse<PageResult<BlacklistView>> list(
            @Parameter(description = "页码，从 1 开始") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页条数，默认 20") @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(blacklistService.list(page, size));
    }

    @Operation(summary = "新增黑名单", description = "scope 取 GLOBAL/APP，typeScope 取 ALL/MARKETING；需要管理员角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "新增成功，返回记录 ID")
    @Idempotent
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Long> add(
            @Parameter(description = "幂等键，8~128 位 [A-Za-z0-9_-]，同一操作重试必须复用", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "请求体摘要，sha-256=:<base64>:，由客户端按实际 body 计算", required = true)
            @RequestHeader(value = "Content-Digest", required = false) String contentDigest,
            @Valid @RequestBody BlacklistAddRequest req) {
        return ApiResponse.ok(blacklistService.add(req.scope(), req.appId(), req.typeScope(),
            req.phone(), req.reason(), req.expiresAt()));
    }

    @Operation(summary = "删除黑名单", description = "按记录 ID 物理删除；需要管理员角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "删除成功")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> delete(
            @Parameter(description = "黑名单记录 ID", required = true) @PathVariable long id) {
        blacklistService.delete(id);
        return ApiResponse.ok(null);
    }

    @Schema(description = "黑名单新增请求")
    public record BlacklistAddRequest(
        @Schema(description = "生效范围：GLOBAL 全局 / APP 指定应用", example = "APP") @NotBlank String scope,
        @Schema(description = "应用 ID，scope=APP 时必填", example = "1") Long appId,
        @Schema(description = "类型范围：ALL 全部 / MARKETING 仅营销", example = "ALL") @NotBlank String typeScope,
        @Schema(description = "手机号，入库前哈希", example = "13800000000") @NotBlank String phone,
        @Schema(description = "加入黑名单的原因") String reason,
        @Schema(description = "失效时间，为空表示永久", example = "2026-12-31T23:59:59") LocalDateTime expiresAt) {
    }
}
