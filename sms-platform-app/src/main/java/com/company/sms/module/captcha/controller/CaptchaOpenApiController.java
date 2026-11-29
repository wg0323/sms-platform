package com.company.sms.module.captcha.controller;

import com.company.sms.module.captcha.support.CaptchaFacade;
import com.company.sms.common.ApiResponse;
import com.company.sms.common.BizException;
import com.company.sms.common.ErrorCode;
import com.company.sms.common.PhoneTools;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.openapi.OpenApiAppContext;
import com.company.sms.module.captcha.service.CaptchaTokenService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "OpenAPI-人机校验", description = "行为验证码的挑战下发与校验，校验通过后换取一次性令牌")
@RestController
@RequestMapping("/openapi/v1/captcha")
public class CaptchaOpenApiController {

    private static final long TOKEN_TTL_SECONDS = 120L;

    private final CaptchaFacade facade;
    private final CaptchaTokenService tokenService;
    private final String pepper;

    public CaptchaOpenApiController(CaptchaFacade facade, CaptchaTokenService tokenService,
                                    @Value("${sms.crypto.phone-pepper}") String pepper) {
        this.facade = facade;
        this.tokenService = tokenService;
        this.pepper = pepper;
    }

    @Operation(summary = "获取验证码挑战", description = "返回滑块拼图等挑战数据，供前端渲染")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "获取成功")
    @PostMapping("/get")
    public ApiResponse<CaptchaFacade.Challenge> get(@RequestBody(required = false) GetRequest req) {
        return ApiResponse.ok(facade.get(req == null ? null : req.captchaType()));
    }

    @Operation(summary = "校验并换取令牌", description = "校验挑战结果，通过后签发绑定手机号与场景的一次性令牌")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "校验通过，返回令牌与有效期")
    @PostMapping("/check")
    public ApiResponse<CaptchaTokenView> check(@RequestBody CheckRequest req, HttpServletRequest http) {
        SmsApp app = (SmsApp) http.getAttribute(OpenApiAppContext.ATTR_APP);
        if (req.phone() == null || req.scene() == null || req.scene().isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "phone/scene 必填");
        }
        if (!facade.check(req.captchaType(), req.captchaVerification())) {
            throw new BizException(ErrorCode.CAPTCHA_FAILED);
        }
        String token = tokenService.issue(app.id, PhoneTools.hash(req.phone(), pepper), req.scene());
        return ApiResponse.ok(new CaptchaTokenView(token, TOKEN_TTL_SECONDS));
    }

    @Schema(description = "验证码挑战请求")
    public record GetRequest(
        @Schema(description = "验证码类型，默认 blockPuzzle", example = "blockPuzzle") String captchaType) {
    }

    @Schema(description = "验证码校验请求")
    public record CheckRequest(
        @Schema(description = "验证码类型，默认 blockPuzzle", example = "blockPuzzle") String captchaType,
        @Schema(description = "AJ-Captcha 返回的校验凭证") String captchaVerification,
        @Schema(description = "接收短信的手机号", example = "13800000000") String phone,
        @Schema(description = "业务场景标识", example = "login") String scene) {
    }

    @Schema(description = "人机校验令牌")
    public record CaptchaTokenView(
        @Schema(description = "一次性令牌，发送短信时回传") String captchaToken,
        @Schema(description = "有效期，单位秒", example = "120") long expiresIn) {
    }
}
