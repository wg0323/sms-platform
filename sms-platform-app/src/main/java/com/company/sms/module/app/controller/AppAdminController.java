package com.company.sms.module.app.controller;

import com.company.sms.common.ApiResponse;
import com.company.sms.common.PageResult;
import com.company.sms.module.app.model.AppDtos.AppCreateRequest;
import com.company.sms.module.app.model.AppDtos.AppSecretView;
import com.company.sms.module.app.model.AppDtos.AppStatusRequest;
import com.company.sms.module.app.model.AppDtos.AppView;
import com.company.sms.infra.idempotency.Idempotent;
import com.company.sms.module.app.service.AppService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "管理端-应用", description = "短信应用的创建、查询、更新与密钥重置")
@RestController
@RequestMapping("/admin/api/apps")
@RequiredArgsConstructor
public class AppAdminController {

    private final AppService appService;

    @Operation(summary = "分页查询应用", description = "按创建时间倒序返回应用列表；需要管理员登录")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "查询成功")
    @GetMapping
    public ApiResponse<PageResult<AppView>> list(
            @Parameter(description = "页码，从 1 开始") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页条数，默认 20") @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(appService.list(page, size));
    }

    @Operation(summary = "创建应用", description = "生成 appKey/appSecret，secret 仅本次返回；需要管理员角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "创建成功，返回应用凭证")
    @Idempotent
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<AppSecretView> create(
            @Parameter(description = "幂等键，8~128 位 [A-Za-z0-9_-]，同一操作重试必须复用", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "请求体摘要，sha-256=:<base64>:，由客户端按实际 body 计算", required = true)
            @RequestHeader(value = "Content-Digest", required = false) String contentDigest,
            @Valid @RequestBody AppCreateRequest req) {
        return ApiResponse.ok(appService.create(req));
    }

    @Operation(summary = "更新应用", description = "按应用 ID 更新配置；需要管理员角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "更新成功")
    @Idempotent
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> update(
            @Parameter(description = "应用 ID", required = true) @PathVariable long id,
            @Parameter(description = "幂等键，8~128 位 [A-Za-z0-9_-]，同一操作重试必须复用", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "请求体摘要，sha-256=:<base64>:，由客户端按实际 body 计算", required = true)
            @RequestHeader(value = "Content-Digest", required = false) String contentDigest,
            @Valid @RequestBody AppCreateRequest req) {
        appService.update(id, req);
        return ApiResponse.ok(null);
    }

    @Operation(summary = "启用或停用应用", description = "停用后该应用的 appKey 立即失效，仍可编辑与重新启用；需要管理员角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "状态已更新")
    @Idempotent
    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> updateStatus(
            @Parameter(description = "应用 ID", required = true) @PathVariable long id,
            @Parameter(description = "幂等键，8~128 位 [A-Za-z0-9_-]，同一操作重试必须复用", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "请求体摘要，sha-256=:<base64>:，由客户端按实际 body 计算", required = true)
            @RequestHeader(value = "Content-Digest", required = false) String contentDigest,
            @Valid @RequestBody AppStatusRequest req) {
        appService.updateStatus(id, req.status());
        return ApiResponse.ok(null);
    }

    @Operation(summary = "删除应用", description = "仅当应用没有模板、发送记录等关联数据时可删除，否则请改用停用；需要管理员角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "删除成功")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Void> delete(
            @Parameter(description = "应用 ID", required = true) @PathVariable long id) {
        appService.delete(id);
        return ApiResponse.ok(null);
    }

    @Operation(summary = "重置应用密钥", description = "生成新的 appSecret，旧密钥立即失效；需要管理员角色")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "重置成功，返回新密钥")
    @Idempotent
    @PostMapping("/{id}/reset-secret")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<AppSecretView> resetSecret(
            @Parameter(description = "应用 ID", required = true) @PathVariable long id,
            @Parameter(description = "幂等键，8~128 位 [A-Za-z0-9_-]，同一操作重试必须复用", required = true)
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ApiResponse.ok(appService.resetSecret(id));
    }
}
