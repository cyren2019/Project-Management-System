package com.company.pms.config;

import com.company.pms.user.service.UserService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BootstrapAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);

    private final UserService userService;

    @Value("${app.bootstrap-admin.username}")
    private String username;

    @Value("${app.bootstrap-admin.password}")
    private String password;

    @Value("${app.bootstrap-admin.display-name}")
    private String displayName;

    @Override
    public void run(ApplicationArguments args) {
        userService.ensureBootstrapAdmin(username, password, displayName);
        log.info("Bootstrap administrator ensured: username={}", username);
    }
}
