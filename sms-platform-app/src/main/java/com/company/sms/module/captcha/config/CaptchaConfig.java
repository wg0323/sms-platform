package com.company.sms.module.captcha.config;

import com.anji.captcha.config.AjCaptchaAutoConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * AJ-Captcha 1.4.0 通过 META-INF/spring.factories 注册自动装配，
 * Spring Boot 3 不再读取该文件，故显式导入。
 */
@Configuration
@Import(AjCaptchaAutoConfiguration.class)
public class CaptchaConfig {
}
