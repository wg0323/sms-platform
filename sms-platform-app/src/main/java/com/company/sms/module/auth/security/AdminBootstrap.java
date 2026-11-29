package com.company.sms.module.auth.security;

import com.company.sms.module.auth.service.UserService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserService userService;
    private final PasswordEncoder encoder;
    private final String username;
    private final String password;

    public AdminBootstrap(UserService userService, PasswordEncoder encoder,
                          @Value("${sms.admin.init-username:}") String username,
                          @Value("${sms.admin.init-password:}") String password) {
        this.userService = userService;
        this.encoder = encoder;
        this.username = username;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userService.count() > 0) {
            return;
        }
        if (username.isBlank() || password.isBlank()) {
            log.warn("no admin user and sms.admin.init-username/init-password not set; admin console login disabled");
            return;
        }
        userService.create(username, encoder.encode(password), "ADMIN");
        log.info("bootstrap admin user '{}' created", username);
    }
}
