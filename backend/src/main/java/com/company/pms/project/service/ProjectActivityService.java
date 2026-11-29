package com.company.pms.project.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.pms.audit.domain.AuditLog;
import com.company.pms.audit.mapper.AuditLogMapper;
import com.company.pms.audit.service.ActivityDescriber;
import com.company.pms.common.dto.UserRef;
import com.company.pms.project.dto.ProjectActivityDto;
import com.company.pms.security.ProjectAccessService;
import com.company.pms.user.domain.User;
import com.company.pms.user.mapper.UserMapper;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 项目负责人变更、成员权限变更、转让申请与归档/恢复的记录。 */
@Service
@RequiredArgsConstructor
public class ProjectActivityService {

    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 100;

    private final AuditLogMapper auditLogMapper;
    private final UserMapper userMapper;
    private final ProjectAccessService accessService;
    private final ActivityDescriber describer;

    public List<ProjectActivityDto> listForProject(Long projectId, int limit) {
        accessService.requireReadable(projectId);
        int size = limit <= 0 ? DEFAULT_LIMIT : Math.min(limit, MAX_LIMIT);
        List<AuditLog> rows = auditLogMapper.selectList(new LambdaQueryWrapper<AuditLog>()
                .eq(AuditLog::getProjectId, projectId)
                .in(AuditLog::getAction, ActivityDescriber.ACTIONS)
                .orderByDesc(AuditLog::getCreatedAt)
                .orderByDesc(AuditLog::getId)
                .last("LIMIT " + size));
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, User> users = loadUsers(rows);
        return rows.stream().map(row -> {
            User actor = row.getActorId() == null ? null : users.get(row.getActorId());
            String summary = describer.describe(row.getAction(), row.getEntityId(),
                    row.getBeforeValue(), row.getAfterValue(), users);
            return new ProjectActivityDto(row.getId(), row.getAction(),
                    actor == null ? null : new UserRef(actor.getId(), actor.getDisplayName()),
                    summary, row.getCreatedAt());
        }).toList();
    }

    private Map<Long, User> loadUsers(List<AuditLog> rows) {
        Set<Long> ids = new HashSet<>();
        for (AuditLog row : rows) {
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
                .collect(Collectors.toMap(User::getId, Function.identity()));
    }
}
