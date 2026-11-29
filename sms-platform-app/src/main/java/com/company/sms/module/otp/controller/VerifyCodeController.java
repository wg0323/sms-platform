package com.company.sms.module.otp.controller;

import com.company.sms.common.ApiResponse;
import com.company.sms.module.app.model.SmsApp;
import com.company.sms.module.otp.model.OtpSendCommand;
import com.company.sms.module.otp.model.VerifyResult;
import com.company.sms.module.send.model.SendOutcome;
import com.company.sms.openapi.OpenApiAppContext;
import com.company.sms.module.otp.service.OtpService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "OpenAPI-验证码", description = "托管验证码的下发与校验")
@RestController
@RequestMapping("/openapi/v1/verify-code")
@RequiredArgsConstructor
public class VerifyCodeController {

    private final OtpService otpService;

    @Operation(summary = "下发验证码", description = "生成一次性验证码并发送；requestId 幂等，重试不覆盖已下发的码")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "受理成功，返回消息 ID 与状态")
    @PostMapping("/send")
    public ApiResponse<SendResultView> send(@Valid @RequestBody SendBody body, HttpServletRequest http) {
        SmsApp app = (SmsApp) http.getAttribute(OpenApiAppContext.ATTR_APP);
        SendOutcome outcome = otpService.send(app, new OtpSendCommand(body.requestId(), body.phone(),
            body.templateId(), body.scene(), body.captchaToken(), http.getRemoteAddr()));
        return ApiResponse.ok(new SendResultView(outcome.messageId(), outcome.status()));
    }

    @Operation(summary = "校验验证码", description = "校验成功后验证码立即失效；失败返回剩余尝试次数")
    @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "校验完成，data.ok 表示是否通过")
    @PostMapping("/verify")
    public ApiResponse<VerifyResultView> verify(@Valid @RequestBody VerifyBody body, HttpServletRequest http) {
        SmsApp app = (SmsApp) http.getAttribute(OpenApiAppContext.ATTR_APP);
        VerifyResult result = otpService.verify(app, body.phone(), body.scene(), body.code());
        if (!result.ok()) {
            return new ApiResponse<>(result.errorCode().code, result.errorCode().defaultMessage,
                new VerifyResultView(false, result.remainingAttempts()));
        }
        return ApiResponse.ok(new VerifyResultView(true, result.remainingAttempts()));
    }

    @Schema(description = "验证码下发请求")
    public record SendBody(
        @Schema(description = "调用方请求 ID，用于幂等", example = "otp-20261128-001") @NotBlank String requestId,
        @Schema(description = "接收手机号", example = "13800000000") @NotBlank String phone,
        @Schema(description = "模板 ID", example = "1") @NotBlank String templateId,
        @Schema(description = "业务场景标识", example = "login") @NotBlank String scene,
        @Schema(description = "人机校验令牌，按应用配置要求传") String captchaToken) {
    }

    @Schema(description = "验证码校验请求")
    public record VerifyBody(
        @Schema(description = "手机号", example = "13800000000") @NotBlank String phone,
        @Schema(description = "业务场景标识", example = "login") @NotBlank String scene,
        @Schema(description = "用户输入的验证码", example = "123456") @NotBlank String code) {
    }

    @Schema(description = "验证码下发结果")
    public record SendResultView(
        @Schema(description = "消息 ID") String messageId,
        @Schema(description = "状态：PENDING/SENDING/ACCEPTED/SUCCESS/FAILED/EXPIRED") String status) {
    }

    @Schema(description = "验证码校验结果")
    public record VerifyResultView(
        @Schema(description = "是否校验通过") Boolean ok,
        @Schema(description = "剩余尝试次数") Integer remainingAttempts) {
    }
}
