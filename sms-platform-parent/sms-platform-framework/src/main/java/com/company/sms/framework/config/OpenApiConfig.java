package com.company.sms.framework.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI smsPlatformOpenApi() {
        return new OpenAPI().info(new Info()
            .title("短信平台 API")
            .version("1.0.0")
            .description("管理端接口（/admin/api）与开放接口（/openapi/v1），OpenAPI 签名鉴权说明见设计文档"));
    }
}
