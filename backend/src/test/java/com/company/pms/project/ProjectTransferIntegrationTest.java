package com.company.pms.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.pms.IntegrationTestBase;
import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.common.enums.GlobalRole;
import com.company.pms.common.enums.NotificationType;
import com.company.pms.common.enums.ProjectRole;
import com.company.pms.common.enums.ProjectVisibility;
import com.company.pms.notification.domain.Notification;
import com.company.pms.notification.mapper.NotificationMapper;
import com.company.pms.project.domain.ProjectMember;
import com.company.pms.project.dto.AcceptTransferRequest;
import com.company.pms.project.dto.AddMemberRequest;
import com.company.pms.project.dto.CreateProjectRequest;
import com.company.pms.project.dto.CreateTransferRequest;
import com.company.pms.project.dto.ProjectDetailDto;
import com.company.pms.project.dto.RejectTransferRequest;
import com.company.pms.project.dto.TransferRequestDto;
import com.company.pms.project.dto.UpdateMemberRequest;
import com.company.pms.project.mapper.ProjectMemberMapper;
import com.company.pms.project.service.ProjectService;
import com.company.pms.project.service.ProjectTransferService;
import com.company.pms.user.domain.User;
import com.company.pms.user.dto.UpdateUserRequest;
import com.company.pms.user.dto.UserDto;
import com.company.pms.user.service.UserService;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

class ProjectTransferIntegrationTest extends IntegrationTestBase {

    private static final String PASSWORD = "Secret@12345";

    @Autowired
    private ProjectService projectService;

    @Autowired
    private ProjectTransferService transferService;

    @Autowired
    private UserService userService;

    @Autowired
    private ProjectMemberMapper projectMemberMapper;

    @Autowired
    private NotificationMapper notificationMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User newUserWithPassword(String name, String globalRole) {
        User user = newUser(name, globalRole);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        userMapper.updateById(user);
        return user;
    }

    private ProjectDetailDto createProject(User owner) {
        loginAs(owner);
        return projectService.create(new CreateProjectRequest(
                uniqueProjectName("转让集成测试"), null, "AI", ProjectVisibility.PUBLIC, owner.getId(),
                LocalDate.now(), LocalDate.now().plusDays(30), null, null, null, null));
    }

    private long notifications(Long userId, NotificationType type) {
        Long count = notificationMapper.selectCount(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .eq(Notification::getType, type.name()));
        return count == null ? 0L : count;
    }

    @Test
    void transferTakesEffectOnlyAfterTargetAccepts() {
        User owner = newUserWithPassword("owner", "USER");
        User target = newUserWithPassword("target", "USER");
        ProjectDetailDto project = createProject(owner);

        loginAs(owner);
        TransferRequestDto request = transferService.request(project.id(),
                new CreateTransferRequest(target.getId(), PASSWORD, "请接手"));
        assertEquals("PENDING", request.status());
        assertEquals(1L, notifications(target.getId(), NotificationType.PROJECT_TRANSFER_REQUESTED));
        // 未确认前负责人不变
        assertEquals(owner.getId(), projectService.detail(project.id()).owner().id());

        User stranger = newUserWithPassword("stranger", "USER");
        loginAs(stranger);
        BizException denied = assertThrows(BizException.class,
                () -> transferService.accept(request.id(), new AcceptTransferRequest(PASSWORD)));
        assertEquals(ErrorCodes.NOT_FOUND, denied.getCode());

        loginAs(target);
        TransferRequestDto accepted = transferService.accept(request.id(),
                new AcceptTransferRequest(PASSWORD));
        assertEquals("ACCEPTED", accepted.status());
        ProjectDetailDto after = projectService.detail(project.id());
        assertEquals(target.getId(), after.owner().id());
        ProjectMember oldOwner = projectMemberMapper.selectOne(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getProjectId, project.id())
                .eq(ProjectMember::getUserId, owner.getId()));
        assertEquals(ProjectRole.MANAGER.name(), oldOwner.getProjectRole());
        assertEquals(1L, notifications(owner.getId(), NotificationType.PROJECT_TRANSFER_ACCEPTED));
    }

    @Test
    void rejectionNotifiesInitiatorAndKeepsOwner() {
        User owner = newUserWithPassword("owner", "USER");
        User target = newUserWithPassword("target", "USER");
        ProjectDetailDto project = createProject(owner);

        loginAs(owner);
        TransferRequestDto request = transferService.request(project.id(),
                new CreateTransferRequest(target.getId(), PASSWORD, null));

        loginAs(target);
        TransferRequestDto rejected = transferService.reject(request.id(),
                new RejectTransferRequest("近期工作已满"));
        assertEquals("REJECTED", rejected.status());
        assertEquals(owner.getId(), projectService.detail(project.id()).owner().id());
        assertEquals(1L, notifications(owner.getId(), NotificationType.PROJECT_TRANSFER_REJECTED));
    }

    @Test
    void wrongPasswordBlocksSensitiveActions() {
        User owner = newUserWithPassword("owner", "USER");
        User target = newUserWithPassword("target", "USER");
        ProjectDetailDto project = createProject(owner);

        loginAs(owner);
        BizException requestDenied = assertThrows(BizException.class,
                () -> transferService.request(project.id(),
                        new CreateTransferRequest(target.getId(), "wrong-password", null)));
        assertEquals(ErrorCodes.PASSWORD_MISMATCH, requestDenied.getCode());

        TransferRequestDto request = transferService.request(project.id(),
                new CreateTransferRequest(target.getId(), PASSWORD, null));
        loginAs(target);
        BizException acceptDenied = assertThrows(BizException.class,
                () -> transferService.accept(request.id(), new AcceptTransferRequest("wrong-password")));
        assertEquals(ErrorCodes.PASSWORD_MISMATCH, acceptDenied.getCode());
    }

    @Test
    void changingOwnMemberRoleRequiresPassword() {
        User owner = newUserWithPassword("owner", "USER");
        User manager = newUserWithPassword("manager", "USER");
        ProjectDetailDto project = createProject(owner);

        loginAs(owner);
        projectService.addMember(project.id(), new AddMemberRequest(manager.getId(), ProjectRole.MANAGER));

        loginAs(manager);
        BizException missing = assertThrows(BizException.class,
                () -> projectService.updateMember(project.id(), manager.getId(),
                        new UpdateMemberRequest(ProjectRole.MEMBER, null)));
        assertEquals(ErrorCodes.VALIDATION_FAILED, missing.getCode());

        projectService.updateMember(project.id(), manager.getId(),
                new UpdateMemberRequest(ProjectRole.MEMBER, PASSWORD));
        ProjectMember member = projectMemberMapper.selectOne(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getProjectId, project.id())
                .eq(ProjectMember::getUserId, manager.getId()));
        assertEquals(ProjectRole.MEMBER.name(), member.getProjectRole());
    }

    @Test
    void changingOwnGlobalRoleRequiresPassword() {
        User admin = newUserWithPassword("project-admin", "PROJECT_ADMIN");
        loginAs(admin);

        BizException missing = assertThrows(BizException.class,
                () -> userService.update(admin.getId(), new UpdateUserRequest(
                        admin.getDisplayName(), null, null, GlobalRole.USER, null, null),
                        admin.getId()));
        assertEquals(ErrorCodes.VALIDATION_FAILED, missing.getCode());

        UserDto updated = userService.update(admin.getId(), new UpdateUserRequest(
                admin.getDisplayName(), null, null, GlobalRole.USER, null, PASSWORD),
                admin.getId());
        assertEquals(GlobalRole.USER.name(), updated.globalRole());
    }
}
