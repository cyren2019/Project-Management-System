package com.company.pms.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.company.pms.IntegrationTestBase;
import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.common.enums.MilestoneStatus;
import com.company.pms.common.enums.ProjectRole;
import com.company.pms.common.enums.ProjectStatus;
import com.company.pms.common.enums.ProjectVisibility;
import com.company.pms.milestone.dto.CreateMilestoneRequest;
import com.company.pms.milestone.dto.MilestoneDetailDto;
import com.company.pms.milestone.dto.MilestoneStatusRequest;
import com.company.pms.milestone.service.MilestoneService;
import com.company.pms.project.dto.AddMemberRequest;
import com.company.pms.project.dto.CreateProjectRequest;
import com.company.pms.project.dto.ProjectDetailDto;
import com.company.pms.project.dto.ProjectQuery;
import com.company.pms.project.dto.UpdateProjectRequest;
import com.company.pms.project.service.ProjectService;
import com.company.pms.user.domain.User;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class ProjectAccessIntegrationTest extends IntegrationTestBase {

    @Autowired
    private ProjectService projectService;

    @Autowired
    private MilestoneService milestoneService;

    private ProjectDetailDto createProject(User owner, ProjectVisibility visibility) {
        loginAs(owner);
        return projectService.create(new CreateProjectRequest(
                uniqueProjectName("集成测试项目"), null, "AI", visibility, owner.getId(),
                LocalDate.now(), LocalDate.now().plusDays(30), null, null, null, null));
    }

    private MilestoneDetailDto createMilestone(ProjectDetailDto project, User owner) {
        return milestoneService.create(project.id(), new CreateMilestoneRequest(
                "节点A", "REPORT", LocalDate.now(), 3, owner.getId(), null, null, null));
    }

    @Test
    void privateProjectIsInvisibleToNonMembers() {
        User owner = newUser("owner");
        User stranger = newUser("stranger");
        ProjectDetailDto project = createProject(owner, ProjectVisibility.PRIVATE);

        loginAs(stranger);
        BizException error = assertThrows(BizException.class,
                () -> projectService.detail(project.id()));

        assertEquals(ErrorCodes.NOT_FOUND, error.getCode());
    }

    @Test
    void staleVersionIsRejectedAsConflict() {
        User owner = newUser("owner");
        ProjectDetailDto project = createProject(owner, ProjectVisibility.PUBLIC);
        loginAs(owner);

        projectService.update(project.id(), updateRequest(project, "改名"));

        BizException error = assertThrows(BizException.class,
                () -> projectService.update(project.id(), updateRequest(project, "再改名")));

        assertEquals(ErrorCodes.VERSION_CONFLICT, error.getCode());
    }

    private UpdateProjectRequest updateRequest(ProjectDetailDto project, String name) {
        return new UpdateProjectRequest(name, null, "AI", ProjectVisibility.PUBLIC,
                ProjectStatus.IN_PROGRESS, project.startDate(), project.plannedEndDate(),
                null, null, null, null, project.version());
    }

    @Test
    void memberCannotChangeAnotherUsersMilestone() {
        User owner = newUser("owner");
        User member = newUser("member");
        ProjectDetailDto project = createProject(owner, ProjectVisibility.PUBLIC);
        MilestoneDetailDto milestone = createMilestone(project, owner);
        projectService.addMember(project.id(),
                new AddMemberRequest(member.getId(), ProjectRole.MEMBER));

        loginAs(member);
        BizException error = assertThrows(BizException.class,
                () -> milestoneService.patchStatus(milestone.id(),
                        new MilestoneStatusRequest(MilestoneStatus.DONE, null, milestone.version())));

        assertEquals(ErrorCodes.FORBIDDEN, error.getCode());
    }

    @Test
    void folderAndTagsArePersistedAndListed() {
        User owner = newUser("owner");
        loginAs(owner);
        ProjectDetailDto project = projectService.create(new CreateProjectRequest(
                "带目录的项目", null, "AI", ProjectVisibility.PUBLIC, owner.getId(),
                LocalDate.now(), LocalDate.now().plusDays(30), null, "研发平台",
                java.util.List.of("紧急", " 紧急 ", "对外"), null));

        assertEquals("研发平台", project.folder().name());
        assertEquals(java.util.List.of("紧急", "对外"), project.tags());

        var items = projectService.list(new ProjectQuery(null, null, null, null, null, 1, 50, false))
                .items();
        var item = items.stream().filter(i -> i.id().equals(project.id())).findFirst().orElseThrow();
        assertEquals("研发平台", item.folder().name());
        assertEquals(java.util.List.of("紧急", "对外"), item.tags());
    }

    @Test
    void onlyOwnerCanArchive() {
        User owner = newUser("owner");
        User manager = newUser("manager");
        ProjectDetailDto project = createProject(owner, ProjectVisibility.PUBLIC);
        projectService.addMember(project.id(),
                new AddMemberRequest(manager.getId(), ProjectRole.MANAGER));

        loginAs(manager);
        BizException error = assertThrows(BizException.class,
                () -> projectService.archive(project.id(), null));

        assertEquals(ErrorCodes.FORBIDDEN, error.getCode());
    }
}
