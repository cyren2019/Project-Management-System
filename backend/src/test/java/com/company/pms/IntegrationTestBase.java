package com.company.pms;

import com.company.pms.security.AppUserPrincipal;
import com.company.pms.user.domain.User;
import com.company.pms.user.mapper.UserMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * 集成测试基类：起一个真实的 PostgreSQL 与 Redis，Flyway 在启动时把迁移跑一遍。
 * 容器用静态单例，整个 JVM 复用，避免每个测试类重新拉起。
 *
 * <p>默认用 Testcontainers。某些环境（例如 Windows 上 Testcontainers 连不上 Docker
 * Desktop 的命名管道）可以用 {@code -Dpms.test.external=true} 改成连接外部数据库，
 * 此时需自行提供 {@code spring.datasource.*} 与 {@code spring.data.redis.*}。
 */
@SpringBootTest
public abstract class IntegrationTestBase {

    private static final boolean EXTERNAL = Boolean.getBoolean("pms.test.external");

    protected static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    protected static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);

    static {
        if (!EXTERNAL) {
            POSTGRES.start();
            REDIS.start();
        }
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("app.storage.type", () -> "local");
        registry.add("app.storage.local-dir", IntegrationTestBase::tempStorageDir);
        if (EXTERNAL) {
            return;
        }
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    private static String tempStorageDir() {
        try {
            return Files.createTempDirectory("pms-attachments").toString();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Autowired
    protected UserMapper userMapper;

    protected User newUser(String displayName) {
        return newUser(displayName, "USER");
    }

    protected User newUser(String displayName, String globalRole) {
        User user = new User();
        user.setUsername(displayName.toLowerCase(Locale.ROOT)
                + "-" + UUID.randomUUID().toString().substring(0, 8));
        user.setPasswordHash("not-used-in-tests");
        user.setDisplayName(displayName);
        user.setGlobalRole(globalRole);
        user.setStatus("ACTIVE");
        user.setMustChangePassword(false);
        userMapper.insert(user);
        return user;
    }

    /** 项目名称在活动项目中唯一，测试之间不能复用同一个名称。 */
    protected String uniqueProjectName(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    protected void loginAs(User user) {
        AppUserPrincipal principal = new AppUserPrincipal(user.getId(), user.getUsername(),
                user.getPasswordHash(), user.getDisplayName(), user.getGlobalRole(), false, true);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }
}
