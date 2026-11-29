package com.company.pms.security;

import com.company.pms.audit.service.AuditService;
import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.common.enums.LogCategory;
import com.company.pms.user.domain.User;
import com.company.pms.user.mapper.UserMapper;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 敏感操作（转让负责人、修改自己的角色/权限等）的密码二次确认。
 * 失败次数按用户计数，5 次后锁定 15 分钟，避免会话被窃用后暴力猜测密码。
 */
@Service
@RequiredArgsConstructor
public class PasswordConfirmationService {

    private static final int MAX_ATTEMPTS = 5;
    private static final Duration WINDOW = Duration.ofMinutes(15);

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final StringRedisTemplate redisTemplate;
    private final AuditService auditService;

    public void require(Long userId, String rawPassword) {
        if (!StringUtils.hasText(rawPassword)) {
            throw BizException.badRequest("请输入当前账号密码");
        }
        String failKey = "pms:confirm:fail:" + userId;
        String lockKey = "pms:confirm:lock:" + userId;
        if (Boolean.TRUE.equals(redisTemplate.hasKey(lockKey))) {
            throw new BizException(HttpStatus.TOO_MANY_REQUESTS, ErrorCodes.PASSWORD_CONFIRM_LOCKED,
                    "密码确认失败次数过多，请 15 分钟后再试");
        }
        User user = userMapper.selectById(userId);
        if (user == null || !passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            Long count = redisTemplate.opsForValue().increment(failKey);
            if (count != null && count == 1L) {
                redisTemplate.expire(failKey, WINDOW);
            }
            if (count != null && count >= MAX_ATTEMPTS) {
                redisTemplate.opsForValue().set(lockKey, "1", WINDOW);
                auditService.record(LogCategory.ALERT.name(), "ALERT_PASSWORD_CONFIRM_LOCKED",
                        AuditService.USER, userId, null, Map.of("userId", userId));
            }
            throw new BizException(HttpStatus.FORBIDDEN, ErrorCodes.PASSWORD_MISMATCH,
                    "密码错误，请重试");
        }
        redisTemplate.delete(failKey);
        redisTemplate.delete(lockKey);
    }
}
