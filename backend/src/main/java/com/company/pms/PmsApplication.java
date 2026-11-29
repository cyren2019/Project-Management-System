package com.company.pms;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan({
        "com.company.pms.user.mapper",
        "com.company.pms.dictionary.mapper",
        "com.company.pms.setting.mapper",
        "com.company.pms.template.mapper",
        "com.company.pms.project.mapper",
        "com.company.pms.milestone.mapper",
        "com.company.pms.subproject.mapper",
        "com.company.pms.attachment.mapper",
        "com.company.pms.notification.mapper",
        "com.company.pms.dashboard.mapper",
        "com.company.pms.audit.mapper"
})
public class PmsApplication {

    public static void main(String[] args) {
        SpringApplication.run(PmsApplication.class, args);
    }
}
