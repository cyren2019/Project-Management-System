package com.company.pms.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI pmsOpenApi() {
        return new OpenAPI().info(new Info()
                .title("DT 项目管理系统 API")
                .version("1.0.0")
                .description("内部 V1 API，使用基于 Cookie 的会话认证与 CSRF 保护。"));
    }
}
