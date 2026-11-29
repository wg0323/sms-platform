package com.company.sms;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class SmsPlatformApplication {
    public static void main(String[] args) {
        SpringApplication.run(SmsPlatformApplication.class, args);
    }
}
