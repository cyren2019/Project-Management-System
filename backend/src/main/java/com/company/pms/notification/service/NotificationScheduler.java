package com.company.pms.notification.service;

import com.company.pms.audit.service.AuditService;
import com.company.pms.common.AppSettingKeys;
import com.company.pms.common.enums.LogCategory;
import com.company.pms.common.enums.NotificationType;
import com.company.pms.common.enums.UserStatus;
import com.company.pms.milestone.domain.Milestone;
import com.company.pms.milestone.mapper.MilestoneMapper;
import com.company.pms.project.domain.Project;
import com.company.pms.project.mapper.ProjectMapper;
import com.company.pms.setting.service.SettingService;
import com.company.pms.user.domain.User;
import com.company.pms.user.mapper.UserMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class NotificationScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationScheduler.class);

    private final MilestoneMapper milestoneMapper;
    private final ProjectMapper projectMapper;
    private final UserMapper userMapper;
    private final SettingService settingService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final Clock clock;

    @Scheduled(cron = "0 0 8 * * *", zone = "Asia/Shanghai")
    public void dailyScan() {
        LocalDate today = LocalDate.now(clock);
        int reminderDays = settingService.getInt(AppSettingKeys.REMINDER_DAYS, 3);
        int dueSoon = scanDueSoon(today, reminderDays);
        int overdue = scanOverdue(today);
        log.info("Daily notification scan finished: dueSoon={}, overdue={}, reminderDays={}",
                dueSoon, overdue, reminderDays);
    }

    private int scanDueSoon(LocalDate today, int reminderDays) {
        if (reminderDays < 0) {
            return 0;
        }
        // 取窗口而不是精确日期：定时任务漏跑一天，第二天仍在窗口内，不会永久漏提醒。
        // 重复提醒由 dedupe_key（含 plannedDate）挡住，所以同一个节点只会发一次。
        LocalDate dueDate = today.plusDays(reminderDays);
        List<Milestone> milestones = milestoneMapper.findDueSoon(today, dueDate);
        int created = 0;
        for (Milestone milestone : milestones) {
            Project project = projectMapper.selectById(milestone.getProjectId());
            if (project == null) {
                continue;
            }
            auditService.record(LogCategory.ALERT.name(), "ALERT_MILESTONE_DUE_SOON",
                    AuditService.SYSTEM_ENTITY, 0L, null,
                    Map.of("projectId", project.getId(), "projectName", project.getName(),
                            "milestoneId", milestone.getId(),
                            "milestoneName", milestone.getName(),
                            "plannedDate", milestone.getPlannedDate().toString()));
            for (Long userId : recipients(milestone, project)) {
                notificationService.send(userId, NotificationType.MILESTONE_DUE_SOON,
                        "节点即将到期",
                        "项目「" + project.getName() + "」的节点「" + milestone.getName()
                                + "」将于 " + milestone.getPlannedDate() + " 到期",
                        project.getId(), milestone.getId(),
                        "/?project=" + project.getId() + "&milestone=" + milestone.getId(),
                        "MILESTONE_DUE_SOON:" + milestone.getId() + ":" + userId + ":"
                                + milestone.getPlannedDate());
                created++;
            }
        }
        return created;
    }

    private int scanOverdue(LocalDate today) {
        List<Milestone> milestones = milestoneMapper.findOverdue(today);
        int created = 0;
        for (Milestone milestone : milestones) {
            Project project = projectMapper.selectById(milestone.getProjectId());
            if (project == null) {
                continue;
            }
            auditService.record(LogCategory.ALERT.name(), "ALERT_MILESTONE_OVERDUE",
                    AuditService.SYSTEM_ENTITY, 0L, null,
                    Map.of("projectId", project.getId(), "projectName", project.getName(),
                            "milestoneId", milestone.getId(),
                            "milestoneName", milestone.getName(),
                            "plannedDate", milestone.getPlannedDate().toString()));
            for (Long userId : recipients(milestone, project)) {
                notificationService.send(userId, NotificationType.MILESTONE_OVERDUE,
                        "节点已逾期",
                        "项目「" + project.getName() + "」的节点「" + milestone.getName()
                                + "」计划日期为 " + milestone.getPlannedDate() + "，现已逾期",
                        project.getId(), milestone.getId(),
                        "/?project=" + project.getId() + "&milestone=" + milestone.getId(),
                        "MILESTONE_OVERDUE:" + milestone.getId() + ":" + userId);
                created++;
            }
        }
        return created;
    }

    private Set<Long> recipients(Milestone milestone, Project project) {
        Set<Long> ids = new HashSet<>();
        if (milestone.getOwnerId() != null) {
            ids.add(milestone.getOwnerId());
        }
        if (project.getOwnerId() != null) {
            ids.add(project.getOwnerId());
        }
        if (ids.isEmpty()) {
            return ids;
        }
        return userMapper.selectBatchIds(ids).stream()
                .filter(u -> UserStatus.ACTIVE.name().equals(u.getStatus()))
                .map(User::getId)
                .collect(java.util.stream.Collectors.toSet());
    }
}
