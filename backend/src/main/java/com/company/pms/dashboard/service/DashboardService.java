package com.company.pms.dashboard.service;

import com.company.pms.audit.service.ActivityDescriber;
import com.company.pms.common.dto.UserRef;
import com.company.pms.common.enums.ProjectStatus;
import com.company.pms.dashboard.dto.DashboardActivityDto;
import com.company.pms.dashboard.dto.DashboardActivityRow;
import com.company.pms.dashboard.dto.DashboardSummary;
import com.company.pms.dashboard.dto.OverdueMilestoneItem;
import com.company.pms.dashboard.dto.ProjectProgressItem;
import com.company.pms.dashboard.mapper.DashboardMapper;
import com.company.pms.milestone.domain.Milestone;
import com.company.pms.project.domain.Project;
import com.company.pms.project.mapper.ProjectMapper;
import com.company.pms.security.SecurityUtils;
import com.company.pms.user.domain.User;
import com.company.pms.user.mapper.UserMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final DashboardMapper dashboardMapper;
    private final ProjectMapper projectMapper;
    private final UserMapper userMapper;
    private final ActivityDescriber activityDescriber;
    private final Clock clock;

    public DashboardSummary summary() {
        var user = SecurityUtils.currentUser();
        boolean admin = user.isGlobalAdmin();
        Long userId = user.getId();
        LocalDate today = LocalDate.now(clock);

        Map<String, Long> statusCounts = new LinkedHashMap<>();
        for (ProjectStatus status : ProjectStatus.values()) {
            statusCounts.put(status.name(), 0L);
        }
        for (Map<String, Object> row : dashboardMapper.statusCountRows(admin, userId)) {
            String status = String.valueOf(valueOf(row, "status"));
            long count = ((Number) valueOf(row, "cnt")).longValue();
            statusCounts.put(status, count);
        }

        long total = dashboardMapper.countActiveProjects(admin, userId);
        long overdue = dashboardMapper.countOverdueMilestones(today, admin, userId);
        long due7 = dashboardMapper.countDueMilestones(today, today.plusDays(7), admin, userId);
        long due30 = dashboardMapper.countDueMilestones(today, today.plusDays(30), admin, userId);

        List<Project> projects = dashboardMapper.progressProjects(admin, userId, 20);
        Set<Long> ownerIds = new HashSet<>();
        projects.forEach(p -> {
            if (p.getOwnerId() != null) {
                ownerIds.add(p.getOwnerId());
            }
        });
        List<Milestone> overdueMilestones = dashboardMapper.overdueMilestones(today, admin, userId, 50);
        Set<Long> projectIds = overdueMilestones.stream().map(Milestone::getProjectId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        overdueMilestones.forEach(m -> {
            if (m.getOwnerId() != null) {
                ownerIds.add(m.getOwnerId());
            }
        });
        Map<Long, User> users = ownerIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(ownerIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
        Map<Long, Project> projectMap = projectIds.isEmpty() ? Map.of()
                : projectMapper.selectBatchIds(projectIds).stream()
                .collect(Collectors.toMap(Project::getId, Function.identity(), (a, b) -> a));

        List<ProjectProgressItem> progressItems = projects.stream()
                .map(p -> new ProjectProgressItem(p.getId(), p.getName(), p.getStatus(), p.getProgress(),
                        p.getPlannedEndDate(), displayName(users.get(p.getOwnerId()))))
                .toList();
        List<OverdueMilestoneItem> overdueItems = overdueMilestones.stream().map(m -> {
            Project project = projectMap.get(m.getProjectId());
            return new OverdueMilestoneItem(m.getId(), m.getName(), m.getProjectId(),
                    project == null ? "未知项目" : project.getName(), m.getPlannedDate(),
                    m.getImportance(), displayName(users.get(m.getOwnerId())));
        }).toList();

        return new DashboardSummary(total,
                statusCounts.getOrDefault(ProjectStatus.IN_PROGRESS.name(), 0L),
                statusCounts.getOrDefault(ProjectStatus.COMPLETED.name(), 0L),
                overdue, due7, due30, statusCounts, progressItems, overdueItems);
    }

    /** 当前用户可见项目的负责人/权限/转让记录，按时间倒序。 */
    public List<DashboardActivityDto> activities(int limit) {
        var user = SecurityUtils.currentUser();
        int size = limit <= 0 ? 30 : Math.min(limit, 100);
        List<DashboardActivityRow> rows = dashboardMapper.recentActivities(
                ActivityDescriber.ACTIONS, user.isGlobalAdmin(), user.getId(), size);
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = new HashSet<>();
        for (DashboardActivityRow row : rows) {
            if (row.getActorId() != null) {
                userIds.add(row.getActorId());
            }
            userIds.addAll(activityDescriber.relatedUserIds(row.getAction(), row.getEntityId(),
                    row.getBeforeValue(), row.getAfterValue()));
        }
        Map<Long, User> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
        return rows.stream().map(row -> {
            User actor = row.getActorId() == null ? null : users.get(row.getActorId());
            String summary = activityDescriber.describe(row.getAction(), row.getEntityId(),
                    row.getBeforeValue(), row.getAfterValue(), users);
            return new DashboardActivityDto(row.getId(), row.getProjectId(), row.getProjectName(),
                    row.getAction(),
                    actor == null ? null : new UserRef(actor.getId(), actor.getDisplayName()),
                    summary, row.getCreatedAt());
        }).toList();
    }

    private Object valueOf(Map<String, Object> row, String key) {
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (entry.getKey().equalsIgnoreCase(key)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private String displayName(User user) {
        return user == null ? null : user.getDisplayName();
    }
}
