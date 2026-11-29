package com.company.sms.infra.config;

import com.company.sms.openapi.OpenApiAuthFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class WebConfig {

    @Bean
    FilterRegistrationBean<OpenApiAuthFilter> openApiAuth(OpenApiAuthFilter filter) {
        FilterRegistrationBean<OpenApiAuthFilter> bean = new FilterRegistrationBean<>(filter);
        bean.addUrlPatterns("/openapi/*");
        bean.setOrder(10);
        return bean;
    }
}
