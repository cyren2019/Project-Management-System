package com.company.pms.audit.service;

import com.company.pms.audit.dto.LogItemDto;
import com.company.pms.audit.dto.LogRow;
import com.company.pms.audit.mapper.AuditLogQueryMapper;
import com.company.pms.common.PageResult;
import com.company.pms.common.dto.UserRef;
import com.company.pms.common.enums.LogCategory;
import com.company.pms.security.SecurityUtils;
import com.company.pms.user.domain.User;
import com.company.pms.user.mapper.UserMapper;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 日志中心：统一从 audit_log 读取，按「分类可见性 + 项目可见性」做服务端过滤。
 * 权限模型见 docs/api.md 的「日志中心」章节。
 */
@Service
@RequiredArgsConstructor
public class LogQueryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AuditLogQueryMapper queryMapper;
    private final UserMapper userMapper;
    private final ActivityDescriber describer;

    /** SYS_ADMIN 可见全部分类；其他人看不到系统/故障日志。 */
    public List<String> allowedCategories() {
        var user = SecurityUtils.currentUser();
        if (user.isSysAdmin()) {
            return Arrays.stream(LogCategory.values()).map(Enum::name).toList();
        }
        return List.of(LogCategory.ALERT.name(), LogCategory.NOTIFICATION.name(),
                LogCategory.PROJECT.name(), LogCategory.PERMISSION.name());
    }

    public PageResult<LogItemDto> list(List<String> requested, Long projectId, Long actorId,
                                       LocalDate from, LocalDate to, String keyword,
                                       long page, long size) {
        var user = SecurityUtils.currentUser();
        List<String> allowed = allowedCategories();
        List<String> categories = requested == null || requested.isEmpty()
                ? allowed
                : requested.stream().filter(allowed::contains).distinct().toList();

        long pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        long current = Math.max(page, 1);
        if (categories.isEmpty()) {
            return new PageResult<>(List.of(), 0, current, pageSize);
        }

        ZoneId zone = ZoneId.systemDefault();
        OffsetDateTime fromTs = from == null ? null : from.atStartOfDay(zone).toOffsetDateTime();
        OffsetDateTime toTs = to == null ? null : to.plusDays(1).atStartOfDay(zone).toOffsetDateTime();
        String kw = StringUtils.hasText(keyword) ? keyword.trim() : null;
        int offset = (int) ((current - 1) * pageSize);

        long total = queryMapper.countLogs(user.getId(), user.isSysAdmin(), user.isGlobalAdmin(),
                categories, projectId, actorId, fromTs, toTs, kw);
        if (total == 0) {
            return new PageResult<>(List.of(), 0, current, pageSize);
        }
        List<LogRow> rows = queryMapper.selectLogs(user.getId(), user.isSysAdmin(),
                user.isGlobalAdmin(), categories, projectId, actorId, fromTs, toTs, kw,
                offset, (int) pageSize);
        Map<Long, User> users = loadUsers(rows);
        List<LogItemDto> items = rows.stream().map(row -> {
            User actor = row.getActorId() == null ? null : users.get(row.getActorId());
            String summary = LogCategory.NOTIFICATION.name().equals(row.getCategory())
                    ? "收到通知：" + text(row.getAfterValue(), "title")
                    : describer.describe(row.getAction(), row.getEntityId(),
                    row.getBeforeValue(), row.getAfterValue(), users);
            return new LogItemDto(row.getId(), row.getCategory(), level(row.getCategory()),
                    row.getAction(),
                    actor == null ? null : new UserRef(actor.getId(), actor.getDisplayName()),
                    row.getProjectId(), row.getProjectName(), summary, row.getCreatedAt());
        }).toList();
        return new PageResult<>(items, total, current, pageSize);
    }

    private Map<Long, User> loadUsers(List<LogRow> rows) {
        Set<Long> ids = new HashSet<>();
        for (LogRow row : rows) {
            if (row.getActorId() != null) {
                ids.add(row.getActorId());
            }
            ids.addAll(describer.relatedUserIds(row.getAction(), row.getEntityId(),
                    row.getBeforeValue(), row.getAfterValue()));
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
    }

    private String level(String category) {
        if (LogCategory.FAULT.name().equals(category)) {
            return "ERROR";
        }
        if (LogCategory.ALERT.name().equals(category)) {
            return "WARN";
        }
        return "INFO";
    }

    private String text(Map<String, Object> map, String key) {
        Object value = map == null ? null : map.get(key);
        return value == null || String.valueOf(value).isBlank() ? "-" : String.valueOf(value);
    }
}
