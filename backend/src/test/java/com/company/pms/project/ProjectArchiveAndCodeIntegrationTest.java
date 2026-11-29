package com.company.pms.project;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.company.pms.IntegrationTestBase;
import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.common.enums.ProjectStatus;
import com.company.pms.common.enums.ProjectVisibility;
import com.company.pms.project.dto.CreateProjectRequest;
import com.company.pms.project.dto.ProjectDetailDto;
import com.company.pms.project.dto.ProjectQuery;
import com.company.pms.project.dto.ProjectStatusRequest;
import com.company.pms.project.dto.UpdateProjectRequest;
import com.company.pms.project.service.ProjectService;
import com.company.pms.subproject.dto.CreateSubProjectRequest;
import com.company.pms.subproject.dto.SubProjectDto;
import com.company.pms.subproject.dto.UpdateSubProjectRequest;
import com.company.pms.subproject.service.SubProjectService;
import com.company.pms.user.domain.User;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class ProjectArchiveAndCodeIntegrationTest extends IntegrationTestBase {

    @Autowired
    private ProjectService projectService;

    @Autowired
    private SubProjectService subProjectService;

    @Autowired
    private JdbcTemplate jdbc;

    private String uniqueName(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    private ProjectDetailDto createProject(User owner, String name) {
        loginAs(owner);
        return projectService.create(new CreateProjectRequest(
                name, null, "AI", ProjectVisibility.PUBLIC, owner.getId(),
                LocalDate.now(), LocalDate.now().plusDays(30), null, null, null, null));
    }

    private UpdateProjectRequest updateRequest(ProjectDetailDto project, String name,
                                               ProjectStatus status) {
        return new UpdateProjectRequest(name, null, "AI", ProjectVisibility.PUBLIC, status,
                project.startDate(), project.plannedEndDate(), null, null, null, null,
                project.version());
    }

    @Test
    void createGeneratesReadableUniqueCode() {
        User owner = newUser("owner");
        ProjectDetailDto first = createProject(owner, uniqueName("编号A"));
        ProjectDetailDto second = createProject(owner, uniqueName("编号B"));

        assertTrue(first.code().matches("PMS-\\d{4}-\\d{6,}"), first.code());
        assertTrue(second.code().matches("PMS-\\d{4}-\\d{6,}"), second.code());
        assertNotEquals(first.code(), second.code());

        var items = projectService.list(new ProjectQuery(first.name(), null, null,
                null, null, 1, 50, false)).items();
        var item = items.stream().filter(row -> row.id().equals(first.id()))
                .findFirst().orElseThrow();
        assertEquals(first.code(), item.code());
        assertEquals(first.version(), item.version());
        assertTrue(item.canArchive());
    }

    @Test
    void duplicateActiveNameIsRejectedIgnoringCaseAndWhitespace() {
        User owner = newUser("owner");
        String name = uniqueName("重名");
        createProject(owner, name);

        BizException error = assertThrows(BizException.class,
                () -> createProject(owner, "  " + name.toUpperCase(Locale.ROOT) + "  "));

        assertEquals(ErrorCodes.DUPLICATE, error.getCode());
        assertTrue(error.getMessage().contains("同名项目"));
    }

    @Test
    void archivedNameCanBeReusedByActiveProject() {
        User owner = newUser("owner");
        String name = uniqueName("归档重名");
        ProjectDetailDto archived = createProject(owner, name);
        projectService.archive(archived.id(), null);

        ProjectDetailDto reused = createProject(owner, name);

        assertEquals(name, reused.name());
        assertEquals(ProjectStatus.NOT_STARTED.name(), reused.status());
    }

    @Test
    void restoreReturnsToPreviousStatusAndListVisibility() {
        User owner = newUser("owner");
        String name = uniqueName("恢复");
        ProjectDetailDto project = createProject(owner, name);
        projectService.patchStatus(project.id(),
                new ProjectStatusRequest(ProjectStatus.IN_PROGRESS, project.version()));
        projectService.archive(project.id(), null);

        var hidden = projectService.list(new ProjectQuery(name, null, null,
                null, null, 1, 50, false)).items();
        assertTrue(hidden.isEmpty());

        var archived = projectService.list(new ProjectQuery(name, null, "ARCHIVED",
                null, null, 1, 50, true)).items();
        assertTrue(archived.stream().anyMatch(item -> item.id().equals(project.id())));

        ProjectDetailDto restored = projectService.restore(project.id(), null);
        assertEquals(ProjectStatus.IN_PROGRESS.name(), restored.status());

        var visible = projectService.list(new ProjectQuery(name, null, null,
                null, null, 1, 50, false)).items();
        assertTrue(visible.stream().anyMatch(item -> item.id().equals(project.id())));
    }

    @Test
    void restoreRejectedWhenAnotherActiveProjectTookTheName() {
        User owner = newUser("owner");
        String name = uniqueName("恢复冲突");
        ProjectDetailDto archived = createProject(owner, name);
        projectService.archive(archived.id(), null);
        createProject(owner, name);

        BizException error = assertThrows(BizException.class,
                () -> projectService.restore(archived.id(), null));

        assertEquals(ErrorCodes.DUPLICATE, error.getCode());
        assertTrue(error.getMessage().contains("重命名"));
    }

    @Test
    void onlyOwnerOrGlobalAdminCanRestore() {
        User owner = newUser("owner");
        User manager = newUser("manager");
        ProjectDetailDto archived = createProject(owner, uniqueName("恢复权限"));
        projectService.archive(archived.id(), null);
        projectService.addMember(archived.id(),
                new com.company.pms.project.dto.AddMemberRequest(manager.getId(),
                        com.company.pms.common.enums.ProjectRole.MANAGER));

        loginAs(manager);
        BizException forbidden = assertThrows(BizException.class,
                () -> projectService.restore(archived.id(), null));
        assertEquals(ErrorCodes.FORBIDDEN, forbidden.getCode());

        User admin = newUser("admin", "PROJECT_ADMIN");
        loginAs(admin);
        assertEquals(ProjectStatus.NOT_STARTED.name(),
                projectService.restore(archived.id(), null).status());
    }

    @Test
    void renameToExistingActiveNameIsRejectedButOwnNameIsAllowed() {
        User owner = newUser("owner");
        ProjectDetailDto first = createProject(owner, uniqueName("改名A"));
        ProjectDetailDto second = createProject(owner, uniqueName("改名B"));

        BizException error = assertThrows(BizException.class,
                () -> projectService.update(second.id(),
                        updateRequest(second, first.name(), ProjectStatus.IN_PROGRESS)));
        assertEquals(ErrorCodes.DUPLICATE, error.getCode());

        ProjectDetailDto renamed = projectService.update(second.id(),
                updateRequest(second, second.name(), ProjectStatus.IN_PROGRESS));
        assertEquals(second.name(), renamed.name());
    }

    @Test
    void archivedProjectRejectsSubProjectChanges() {
        User owner = newUser("owner");
        ProjectDetailDto project = createProject(owner, uniqueProjectName("归档子项目"));
        SubProjectDto subProject = subProjectService.create(project.id(),
                new CreateSubProjectRequest("排期", LocalDate.now(), LocalDate.now().plusDays(5)));

        projectService.archive(project.id(), null);

        BizException createError = assertThrows(BizException.class,
                () -> subProjectService.create(project.id(),
                        new CreateSubProjectRequest("新排期", LocalDate.now(),
                                LocalDate.now().plusDays(5))));
        assertEquals(ErrorCodes.VALIDATION_FAILED, createError.getCode());

        BizException updateError = assertThrows(BizException.class,
                () -> subProjectService.update(subProject.id(),
                        new UpdateSubProjectRequest("改名", subProject.startDate(),
                                subProject.endDate(), subProject.version())));
        assertEquals(ErrorCodes.VALIDATION_FAILED, updateError.getCode());

        BizException deleteError = assertThrows(BizException.class,
                () -> subProjectService.delete(subProject.id()));
        assertEquals(ErrorCodes.VALIDATION_FAILED, deleteError.getCode());
    }

    @Test
    void legacyArchivedProjectWithoutPreviousStatusRestoresToNotStarted() {
        User owner = newUser("owner");
        ProjectDetailDto project = createProject(owner, uniqueName("历史归档"));
        jdbc.update("UPDATE projects SET status = 'ARCHIVED', archived_from_status = NULL "
                + "WHERE id = ?", project.id());

        ProjectDetailDto restored = projectService.restore(project.id(), null);

        assertEquals(ProjectStatus.NOT_STARTED.name(), restored.status());
    }
}
