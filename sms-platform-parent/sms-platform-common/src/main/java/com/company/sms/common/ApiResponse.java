package com.company.sms.common;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "统一响应体")
public record ApiResponse<T>(
    @Schema(description = "业务码，0 表示成功", example = "0") int code,
    @Schema(description = "提示信息", example = "ok") String message,
    @Schema(description = "业务数据，失败时为空") T data) {

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(0, "ok", data);
    }

    public static <T> ApiResponse<T> fail(ErrorCode code, String message) {
        return new ApiResponse<>(code.code, message == null ? code.defaultMessage : message, null);
    }
}
