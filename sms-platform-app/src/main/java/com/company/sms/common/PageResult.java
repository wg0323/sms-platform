package com.company.sms.common;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

@Schema(description = "分页结果")
public record PageResult<T>(
    @Schema(description = "当前页数据") List<T> list,
    @Schema(description = "总条数") int total) {
}
