package com.company.pms.security;

import com.company.pms.audit.service.AuditService;
import com.company.pms.common.enums.LogCategory;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    private final StringRedisTemplate redisTemplate;
    private final AuditService auditService;

    private String failKey(String username, String ip) {
        return "pms:login:fail:" + username + ":" + ip;
    }

    private String lockKey(String username, String ip) {
        return "pms:login:lock:" + username + ":" + ip;
    }

    public boolean isLocked(String username, String ip) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(lockKey(username, ip)));
    }

    public void onFailure(String username, String ip) {
        String key = failKey(username, ip);
        Long count = redisTemplate.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redisTemplate.expire(key, WINDOW);
        }
        if (count != null && count >= MAX_ATTEMPTS) {
            redisTemplate.opsForValue().set(lockKey(username, ip), "1", WINDOW);
            auditService.record(LogCategory.ALERT.name(), "ALERT_LOGIN_LOCKED",
                    AuditService.SYSTEM_ENTITY, 0L, null,
                    Map.of("username", username, "ip", ip));
        }
    }

    public void onSuccess(String username, String ip) {
        redisTemplate.delete(failKey(username, ip));
        redisTemplate.delete(lockKey(username, ip));
    }
}
