package com.company.pms.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.company.pms.IntegrationTestBase;
import com.company.pms.audit.dto.LogItemDto;
import com.company.pms.audit.service.AuditService;
import com.company.pms.audit.service.LogQueryService;
import com.company.pms.common.PageResult;
import com.company.pms.common.enums.LogCategory;
import com.company.pms.common.enums.ProjectRole;
import com.company.pms.common.enums.ProjectVisibility;
import com.company.pms.project.dto.AddMemberRequest;
import com.company.pms.project.dto.CreateProjectRequest;
import com.company.pms.project.dto.ProjectDetailDto;
import com.company.pms.project.service.ProjectService;
import com.company.pms.user.domain.User;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class LogsIntegrationTest extends IntegrationTestBase {

    @Autowired
    private ProjectService projectService;

    @Autowired
    private AuditService auditService;

    @Autowired
    private LogQueryService logQueryService;

    private User sysAdmin;
    private User projectAdmin;
    private User owner;
    private User member;
    private User stranger;
    private ProjectDetailDto publicProject;
    private ProjectDetailDto privateProject;

    @BeforeEach
    void setUp() {
        sysAdmin = newUser("sys-admin", "SYS_ADMIN");
        projectAdmin = newUser("project-admin", "PROJECT_ADMIN");
        owner = newUser("log-owner");
        member = newUser("log-member");
        stranger = newUser("log-stranger");

        loginAs(owner);
        publicProject = createProject(uniqueProjectName("公开日志项目"),
                ProjectVisibility.PUBLIC);
        privateProject = createProject(uniqueProjectName("私有日志项目"),
                ProjectVisibility.PRIVATE);
        loginAs(owner);
        projectService.addMember(privateProject.id(), new AddMemberRequest(member.getId(), ProjectRole.MEMBER));
    }

    private ProjectDetailDto createProject(String name, ProjectVisibility visibility) {
        return projectService.create(new CreateProjectRequest(name, null, "AI", visibility,
                owner.getId(), LocalDate.now(), LocalDate.now().plusDays(30), null, null, null, null));
    }

    private PageResult<LogItemDto> logs(User as, String... categories) {
        loginAs(as);
        List<String> requested = categories.length == 0 ? null : Arrays.asList(categories);
        return logQueryService.list(requested, null, null, null, null, null, 1, 100);
    }

    private Set<String> actions(PageResult<LogItemDto> page) {
        return page.items().stream().map(LogItemDto::action).collect(Collectors.toSet());
    }

    private List<String> summaries(PageResult<LogItemDto> page) {
        return page.items().stream().map(LogItemDto::summary).toList();
    }

    private void seedsLogsForVisibilityChecks() {
        loginAs(owner);
        auditService.record(LogCategory.PROJECT.name(), "PROJECT_STATUS_CHANGED",
                AuditService.PROJECT, publicProject.id(), null, Map.of("status", "IN_PROGRESS"));
        auditService.record(LogCategory.PROJECT.name(), "PROJECT_STATUS_CHANGED",
                AuditService.PROJECT, privateProject.id(), null, Map.of("status", "IN_PROGRESS"));
        auditService.record(LogCategory.PERMISSION.name(), "MEMBER_ROLE_CHANGED",
                AuditService.MEMBER, member.getId(),
                Map.of("projectId", publicProject.id(), "role", "MEMBER"),
                Map.of("projectId", publicProject.id(), "role", "VIEWER"));
        auditService.record(LogCategory.PERMISSION.name(), "MEMBER_ADDED",
                AuditService.MEMBER, member.getId(), null,
                Map.of("projectId", privateProject.id(), "role", "MEMBER"));
        auditService.record(LogCategory.ALERT.name(), "ALERT_MILESTONE_OVERDUE",
                AuditService.SYSTEM_ENTITY, 0L, null,
                Map.of("projectId", privateProject.id(), "projectName", privateProject.name(),
                        "milestoneName", "M1", "plannedDate", "2026-01-01"));
        auditService.record(LogCategory.ALERT.name(), "ALERT_LOGIN_LOCKED",
                AuditService.SYSTEM_ENTITY, 0L, null,
                Map.of("username", "locked-user", "ip", "127.0.0.1"));
        auditService.record(LogCategory.NOTIFICATION.name(), "MILESTONE_DUE_SOON",
                AuditService.USER, member.getId(), null,
                Map.of("title", "私有项目的节点即将到期", "projectId", privateProject.id()));
        loginAs(sysAdmin);
        auditService.record(LogCategory.NOTIFICATION.name(), "MILESTONE_DUE_SOON",
                AuditService.USER, sysAdmin.getId(), null, Map.of("title", "系统管理员通知"));
        auditService.record(LogCategory.SYSTEM.name(), "USER_CREATED",
                AuditService.USER, member.getId(), null,
                Map.of("username", "log-member", "displayName", "log-member",
                        "globalRole", "USER"));
        auditService.record(LogCategory.FAULT.name(), "UNHANDLED_EXCEPTION",
                AuditService.SYSTEM_ENTITY, 0L, null,
                Map.of("exception", "java.lang.RuntimeException", "message", "boom"));
    }

    @Test
    void systemAndFaultLogsAreSysAdminOnly() {
        seedsLogsForVisibilityChecks();

        loginAs(sysAdmin);
        assertEquals(6, logQueryService.allowedCategories().size());
        Set<String> sysActions = actions(logs(sysAdmin));
        assertTrue(sysActions.contains("USER_CREATED"));
        assertTrue(sysActions.contains("UNHANDLED_EXCEPTION"));

        loginAs(projectAdmin);
        assertEquals(4, logQueryService.allowedCategories().size());
        Set<String> adminActions = actions(logs(projectAdmin));
        assertTrue(!adminActions.contains("USER_CREATED"));
        assertTrue(!adminActions.contains("UNHANDLED_EXCEPTION"));
        // 项目管理员能看到项目告警，但看不到登录锁定这类系统告警
        assertTrue(adminActions.contains("ALERT_MILESTONE_OVERDUE"));
        assertTrue(!adminActions.contains("ALERT_LOGIN_LOCKED"));
    }

    @Test
    void projectAndPermissionLogsFollowMembership() {
        seedsLogsForVisibilityChecks();

        PageResult<LogItemDto> strangerProjects = logs(stranger, "PROJECT");
        Set<Long> strangerProjectIds = strangerProjects.items().stream()
                .map(LogItemDto::projectId).collect(Collectors.toSet());
        assertTrue(strangerProjectIds.contains(publicProject.id()));
        assertTrue(!strangerProjectIds.contains(privateProject.id()));

        // 公开项目的非成员看不到权限日志
        PageResult<LogItemDto> strangerPermissions = logs(stranger, "PERMISSION");
        assertTrue(!strangerPermissions.items().stream()
                .anyMatch(item -> item.action().equals("MEMBER_ROLE_CHANGED")
                        && publicProject.id().equals(item.projectId())));

        // 私有项目成员：项目日志（公开+私有）、本项目权限日志可见
        PageResult<LogItemDto> memberProjects = logs(member, "PROJECT");
        Set<Long> memberProjectIds = memberProjects.items().stream()
                .map(LogItemDto::projectId).collect(Collectors.toSet());
        assertTrue(memberProjectIds.contains(publicProject.id()));
        assertTrue(memberProjectIds.contains(privateProject.id()));

        PageResult<LogItemDto> memberPermissions = logs(member, "PERMISSION");
        assertTrue(memberPermissions.items().stream().anyMatch(item ->
                item.action().equals("MEMBER_ADDED") && privateProject.id().equals(item.projectId())));
        assertTrue(!memberPermissions.items().stream().anyMatch(item ->
                item.action().equals("MEMBER_ROLE_CHANGED") && publicProject.id().equals(item.projectId())));

        // 项目告警同样按项目可见性
        PageResult<LogItemDto> memberAlerts = logs(member, "ALERT");
        assertTrue(memberAlerts.items().stream().anyMatch(item ->
                "ALERT_MILESTONE_OVERDUE".equals(item.action())));
        PageResult<LogItemDto> strangerAlerts = logs(stranger, "ALERT");
        assertTrue(!strangerAlerts.items().stream().anyMatch(item ->
                "ALERT_MILESTONE_OVERDUE".equals(item.action())));
    }

    @Test
    void notificationLogsAreVisibleOnlyToRecipient() {
        seedsLogsForVisibilityChecks();

        PageResult<LogItemDto> memberNotifications = logs(member, "NOTIFICATION");
        assertTrue(memberNotifications.items().stream()
                .anyMatch(item -> item.summary().contains("私有项目的节点即将到期")));
        assertTrue(!memberNotifications.items().stream()
                .anyMatch(item -> item.summary().contains("系统管理员通知")));

        PageResult<LogItemDto> sysNotifications = logs(sysAdmin, "NOTIFICATION");
        assertTrue(sysNotifications.items().stream()
                .anyMatch(item -> item.summary().contains("系统管理员通知")));
        assertTrue(!sysNotifications.items().stream()
                .anyMatch(item -> item.summary().contains("私有项目的节点即将到期")));
    }
}
