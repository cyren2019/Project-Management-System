package com.company.pms.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.company.pms.audit.service.AuditService;
import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.common.PageResult;
import com.company.pms.common.enums.GlobalRole;
import com.company.pms.common.enums.LogCategory;
import com.company.pms.common.enums.UserStatus;
import com.company.pms.security.PasswordConfirmationService;
import com.company.pms.user.domain.User;
import com.company.pms.user.dto.CreateUserRequest;
import com.company.pms.user.dto.UpdateUserRequest;
import com.company.pms.user.dto.UserDto;
import com.company.pms.user.dto.UserLookupItem;
import com.company.pms.user.mapper.UserMapper;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final PasswordConfirmationService passwordConfirmationService;
    private final AuditService auditService;

    public User requireById(Long id) {
        User user = userMapper.selectById(id);
        if (user == null) {
            throw BizException.notFound("用户不存在");
        }
        return user;
    }

    public User requireActiveById(Long id) {
        User user = requireById(id);
        if (!UserStatus.ACTIVE.name().equals(user.getStatus())) {
            throw BizException.badRequest("用户不存在或已禁用");
        }
        return user;
    }

    public String displayNameOf(Long id) {
        if (id == null) {
            return null;
        }
        User user = userMapper.selectById(id);
        return user == null ? null : user.getDisplayName();
    }

    public PageResult<UserDto> list(String keyword, long page, long size) {
        LambdaQueryWrapper<User> query = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            query.and(w -> w.like(User::getUsername, kw)
                    .or().like(User::getDisplayName, kw)
                    .or().like(User::getEmail, kw));
        }
        query.orderByDesc(User::getCreatedAt);
        Page<User> pager = new Page<>(page, size);
        userMapper.selectPage(pager, query);
        return PageResult.of(pager, pager.getRecords().stream().map(UserDto::from).toList());
    }

    @Transactional
    public UserDto create(CreateUserRequest request) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        Long existing = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username));
        if (existing != null && existing > 0) {
            throw BizException.conflict(ErrorCodes.DUPLICATE, "用户名已存在");
        }
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setDisplayName(request.displayName().trim());
        user.setEmail(trimToNull(request.email()));
        user.setPhone(trimToNull(request.phone()));
        user.setGlobalRole(request.globalRole().name());
        user.setStatus(UserStatus.ACTIVE.name());
        user.setMustChangePassword(Boolean.TRUE);
        userMapper.insert(user);
        auditService.record(LogCategory.SYSTEM.name(), "USER_CREATED",
                AuditService.USER, user.getId(), null,
                Map.of("username", user.getUsername(), "displayName", user.getDisplayName(),
                        "globalRole", user.getGlobalRole()));
        return UserDto.from(userMapper.selectById(user.getId()));
    }

    @Transactional
    public UserDto update(Long id, UpdateUserRequest request, Long operatorId) {
        User user = requireById(id);
        boolean selfRoleChange = id.equals(operatorId) && request.globalRole() != null
                && !request.globalRole().name().equals(user.getGlobalRole());
        boolean selfStatusChange = id.equals(operatorId) && request.status() != null
                && !request.status().name().equals(user.getStatus());
        if (selfRoleChange || selfStatusChange) {
            passwordConfirmationService.require(operatorId, request.currentPassword());
        }
        boolean roleDowngrade = request.globalRole() != null
                && GlobalRole.SYS_ADMIN.name().equals(user.getGlobalRole())
                && request.globalRole() != GlobalRole.SYS_ADMIN;
        boolean disabling = request.status() == UserStatus.DISABLED
                && UserStatus.ACTIVE.name().equals(user.getStatus());
        if (id.equals(operatorId) && (roleDowngrade || disabling)) {
            throw BizException.badRequest("不能禁用自己或取消自己的系统管理员角色");
        }
        if ((roleDowngrade || disabling) && GlobalRole.SYS_ADMIN.name().equals(user.getGlobalRole())) {
            Long otherAdmins = userMapper.selectCount(new LambdaQueryWrapper<User>()
                    .eq(User::getGlobalRole, GlobalRole.SYS_ADMIN.name())
                    .eq(User::getStatus, UserStatus.ACTIVE.name())
                    .ne(User::getId, id));
            if (otherAdmins == null || otherAdmins == 0) {
                throw BizException.badRequest("系统至少需要保留一名启用的系统管理员");
            }
        }
        Map<String, Object> before = Map.of(
                "displayName", user.getDisplayName(),
                "globalRole", user.getGlobalRole(),
                "status", user.getStatus());
        user.setDisplayName(request.displayName().trim());
        user.setEmail(trimToNull(request.email()));
        user.setPhone(trimToNull(request.phone()));
        if (request.globalRole() != null) {
            user.setGlobalRole(request.globalRole().name());
        }
        if (request.status() != null) {
            user.setStatus(request.status().name());
        }
        // 定向更新：不重写 username（唯一键）等未变更字段，避免持有该行的 key 锁
        // 导致 REQUIRES_NEW 的审计写入等待自身事务（自查审计时死锁）。
        LambdaUpdateWrapper<User> update = new LambdaUpdateWrapper<User>()
                .eq(User::getId, id)
                .set(User::getDisplayName, user.getDisplayName())
                .set(User::getEmail, user.getEmail())
                .set(User::getPhone, user.getPhone());
        if (request.globalRole() != null) {
            update.set(User::getGlobalRole, user.getGlobalRole());
        }
        if (request.status() != null) {
            update.set(User::getStatus, user.getStatus());
        }
        userMapper.update(null, update);
        auditService.record(LogCategory.SYSTEM.name(), "USER_UPDATED",
                AuditService.USER, id, before,
                Map.of("displayName", user.getDisplayName(), "globalRole", user.getGlobalRole(),
                        "status", user.getStatus()));
        return UserDto.from(userMapper.selectById(id));
    }

    @Transactional
    public void resetPassword(Long id, String newPassword) {
        User user = requireById(id);
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, id)
                .set(User::getPasswordHash, passwordEncoder.encode(newPassword))
                .set(User::getMustChangePassword, Boolean.TRUE));
        auditService.record(LogCategory.SYSTEM.name(), "USER_PASSWORD_RESET",
                AuditService.USER, id, null, Map.of("username", user.getUsername()));
    }

    @Transactional
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        User user = requireById(userId);
        if (!passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
            throw new BizException(HttpStatus.BAD_REQUEST, ErrorCodes.VALIDATION_FAILED, "原密码不正确");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw BizException.badRequest("新密码不能与原密码相同");
        }
        // 同样是定向更新：自查审计时避免 username 的 key 锁与 REQUIRES_NEW 事务互等。
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, userId)
                .set(User::getPasswordHash, passwordEncoder.encode(newPassword))
                .set(User::getMustChangePassword, Boolean.FALSE));
        auditService.record(LogCategory.SYSTEM.name(), "PASSWORD_CHANGED",
                AuditService.USER, userId, null, Map.of("username", user.getUsername()));
    }

    public void touchLastLogin(Long id) {
        userMapper.update(null, new LambdaUpdateWrapper<User>()
                .eq(User::getId, id)
                .set(User::getLastLoginAt, OffsetDateTime.now()));
    }

    public List<UserLookupItem> lookup(String keyword) {
        LambdaQueryWrapper<User> query = new LambdaQueryWrapper<User>()
                .eq(User::getStatus, UserStatus.ACTIVE.name());
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            query.and(w -> w.like(User::getDisplayName, kw).or().like(User::getUsername, kw));
        }
        query.orderByAsc(User::getDisplayName).last("LIMIT 50");
        return userMapper.selectList(query).stream()
                .map(u -> new UserLookupItem(u.getId(), u.getUsername(), u.getDisplayName()))
                .toList();
    }

    /** 按 id 批量取用户，用于回显已选人员；不过滤状态，避免停用后姓名显示成 id。 */
    public List<UserLookupItem> lookupByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return userMapper.selectBatchIds(ids).stream()
                .map(u -> new UserLookupItem(u.getId(), u.getUsername(), u.getDisplayName()))
                .toList();
    }

    @Transactional
    public void ensureBootstrapAdmin(String username, String rawPassword, String displayName) {
        String normalized = username.trim().toLowerCase(Locale.ROOT);
        Long existing = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, normalized));
        if (existing != null && existing > 0) {
            return;
        }
        User user = new User();
        user.setUsername(normalized);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setDisplayName(displayName);
        user.setGlobalRole(GlobalRole.SYS_ADMIN.name());
        user.setStatus(UserStatus.ACTIVE.name());
        user.setMustChangePassword(Boolean.TRUE);
        userMapper.insert(user);
    }

    public String encode(String rawPassword) {
        return passwordEncoder.encode(rawPassword);
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
