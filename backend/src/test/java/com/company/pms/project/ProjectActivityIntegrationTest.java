package com.company.pms.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.company.pms.IntegrationTestBase;
import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.common.enums.ProjectRole;
import com.company.pms.common.enums.ProjectVisibility;
import com.company.pms.dashboard.dto.DashboardActivityDto;
import com.company.pms.dashboard.service.DashboardService;
import com.company.pms.project.dto.AcceptTransferRequest;
import com.company.pms.project.dto.AddMemberRequest;
import com.company.pms.project.dto.CreateCommentRequest;
import com.company.pms.project.dto.CreateProjectRequest;
import com.company.pms.project.dto.CreateTransferRequest;
import com.company.pms.project.dto.ProjectActivityDto;
import com.company.pms.project.dto.ProjectCommentDto;
import com.company.pms.project.dto.ProjectDetailDto;
import com.company.pms.project.dto.TransferRequestDto;
import com.company.pms.project.dto.UpdateMemberRequest;
import com.company.pms.project.service.ProjectActivityService;
import com.company.pms.project.service.ProjectCommentService;
import com.company.pms.project.service.ProjectService;
import com.company.pms.project.service.ProjectTransferService;
import com.company.pms.user.domain.User;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

class ProjectActivityIntegrationTest extends IntegrationTestBase {

    private static final String PASSWORD = "Secret@12345";

    @Autowired
    private ProjectService projectService;

    @Autowired
    private ProjectActivityService activityService;

    @Autowired
    private ProjectCommentService commentService;

    @Autowired
    private ProjectTransferService transferService;

    @Autowired
    private DashboardService dashboardService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User userWithPassword(String name) {
        User user = newUser(name);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        userMapper.updateById(user);
        return user;
    }

    private ProjectDetailDto createProject(User owner, ProjectVisibility visibility) {
        loginAs(owner);
        return projectService.create(new CreateProjectRequest(
                "动态集成测试", null, "AI", visibility, owner.getId(),
                LocalDate.now(), LocalDate.now().plusDays(30), null, null, null, null));
    }

    @Test
    void memberChangesAndCommentsAreRecorded() {
        User owner = newUser("owner");
        User member = newUser("member");
        ProjectDetailDto project = createProject(owner, ProjectVisibility.PUBLIC);

        loginAs(owner);
        projectService.addMember(project.id(), new AddMemberRequest(member.getId(), ProjectRole.MEMBER));
        projectService.updateMember(project.id(), member.getId(),
                new UpdateMemberRequest(ProjectRole.VIEWER, null));
        projectService.removeMember(project.id(), member.getId());

        List<ProjectActivityDto> activities = activityService.listForProject(project.id(), 50);
        List<String> actions = activities.stream().map(ProjectActivityDto::action).toList();
        assertTrue(actions.contains("MEMBER_ADDED"));
        assertTrue(actions.contains("MEMBER_ROLE_CHANGED"));
        assertTrue(actions.contains("MEMBER_REMOVED"));
        assertTrue(activities.stream().anyMatch(item -> item.summary().contains("添加成员")
                && item.summary().contains(member.getDisplayName())));

        ProjectCommentDto comment = commentService.create(project.id(),
                new CreateCommentRequest("第一条留言"));
        assertEquals("第一条留言", comment.content());
        assertEquals(1, commentService.list(project.id()).size());

        loginAs(owner);
        projectService.addMember(project.id(), new AddMemberRequest(member.getId(), ProjectRole.MEMBER));
        loginAs(member);
        BizException denied = assertThrows(BizException.class,
                () -> commentService.delete(project.id(), comment.id()));
        assertEquals(ErrorCodes.FORBIDDEN, denied.getCode());

        loginAs(owner);
        commentService.delete(project.id(), comment.id());
        assertEquals(0, commentService.list(project.id()).size());
    }

    @Test
    void transferAndOwnerChangeAreRecorded() {
        User owner = userWithPassword("transfer-owner");
        User target = userWithPassword("transfer-target");
        ProjectDetailDto project = createProject(owner, ProjectVisibility.PUBLIC);

        loginAs(owner);
        TransferRequestDto request = transferService.request(project.id(),
                new CreateTransferRequest(target.getId(), PASSWORD, null));
        loginAs(target);
        transferService.accept(request.id(), new AcceptTransferRequest(PASSWORD));

        List<ProjectActivityDto> activities = activityService.listForProject(project.id(), 50);
        List<String> actions = activities.stream().map(ProjectActivityDto::action).toList();
        assertTrue(actions.contains("PROJECT_TRANSFER_REQUESTED"));
        assertTrue(actions.contains("PROJECT_TRANSFER_ACCEPTED"));
        assertTrue(actions.contains("PROJECT_OWNER_CHANGED"));
        assertTrue(activities.stream().anyMatch(item -> "PROJECT_OWNER_CHANGED".equals(item.action())
                && item.summary().contains("负责人由")));
    }

    @Test
    void privateProjectActivityIsHiddenOnDashboard() {
        User owner = newUser("dash-owner");
        User member = newUser("dash-member");
        User stranger = newUser("dash-stranger");
        ProjectDetailDto secret = createProject(owner, ProjectVisibility.PRIVATE);

        loginAs(owner);
        projectService.addMember(secret.id(), new AddMemberRequest(member.getId(), ProjectRole.MEMBER));

        List<DashboardActivityDto> ownerFeed = dashboardService.activities(100);
        assertTrue(ownerFeed.stream().anyMatch(item -> secret.id().equals(item.projectId())));
        assertTrue(ownerFeed.stream().anyMatch(item -> "MEMBER_ADDED".equals(item.action())
                && "动态集成测试".equals(item.projectName())));

        loginAs(stranger);
        List<DashboardActivityDto> strangerFeed = dashboardService.activities(100);
        assertTrue(strangerFeed.stream().noneMatch(item -> secret.id().equals(item.projectId())));
    }
}
