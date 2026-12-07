package com.company.sms.app.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

@Schema(description = "应用启停请求")
public record AppStatusDTO(
    @Schema(description = "状态：0-停用，1-启用", example = "0") @Min(0) @Max(1) int status) {
}
