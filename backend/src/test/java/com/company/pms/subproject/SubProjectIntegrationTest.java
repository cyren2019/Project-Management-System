package com.company.pms.subproject;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.company.pms.IntegrationTestBase;
import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.common.enums.ProjectVisibility;
import com.company.pms.project.dto.CreateProjectRequest;
import com.company.pms.project.dto.ProjectDetailDto;
import com.company.pms.project.service.ProjectService;
import com.company.pms.subproject.dto.CreateSubProjectRequest;
import com.company.pms.subproject.dto.SubProjectDto;
import com.company.pms.subproject.dto.UpdateSubProjectRequest;
import com.company.pms.subproject.service.SubProjectService;
import com.company.pms.user.domain.User;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SubProjectIntegrationTest extends IntegrationTestBase {

    @Autowired
    private ProjectService projectService;

    @Autowired
    private SubProjectService subProjectService;

    private ProjectDetailDto createProject(User owner, ProjectVisibility visibility) {
        loginAs(owner);
        return projectService.create(new CreateProjectRequest(
                uniqueProjectName("子项目集成测试"), null, "AI", visibility, owner.getId(),
                LocalDate.now(), LocalDate.now().plusDays(60), null, null, null, null));
    }

    @Test
    void ownerCanCreateAndListsInStartDateOrder() {
        User owner = newUser("owner");
        ProjectDetailDto project = createProject(owner, ProjectVisibility.PUBLIC);
        loginAs(owner);

        SubProjectDto later = subProjectService.create(project.id(), new CreateSubProjectRequest(
                "第二阶段", LocalDate.now().plusDays(20), LocalDate.now().plusDays(40)));
        SubProjectDto earlier = subProjectService.create(project.id(), new CreateSubProjectRequest(
                "第一阶段", LocalDate.now(), LocalDate.now().plusDays(10)));

        List<SubProjectDto> list = subProjectService.listByProject(project.id());
        assertEquals(List.of(earlier.id(), later.id()),
                list.stream().map(SubProjectDto::id).toList());
        assertEquals("第一阶段", list.get(0).name());
    }

    @Test
    void rejectsEndDateBeforeStartDate() {
        User owner = newUser("owner");
        ProjectDetailDto project = createProject(owner, ProjectVisibility.PUBLIC);
        loginAs(owner);

        BizException error = assertThrows(BizException.class, () -> subProjectService.create(
                project.id(), new CreateSubProjectRequest(
                        "倒挂区间", LocalDate.now().plusDays(5), LocalDate.now())));

        assertEquals(ErrorCodes.VALIDATION_FAILED, error.getCode());
    }

    @Test
    void strangerCannotCreateOnPrivateProject() {
        User owner = newUser("owner");
        User stranger = newUser("stranger");
        ProjectDetailDto project = createProject(owner, ProjectVisibility.PRIVATE);

        loginAs(stranger);
        BizException error = assertThrows(BizException.class, () -> subProjectService.create(
                project.id(), new CreateSubProjectRequest(
                        "越权子项目", LocalDate.now(), LocalDate.now().plusDays(3))));

        assertEquals(ErrorCodes.NOT_FOUND, error.getCode());
    }

    @Test
    void staleVersionIsRejectedAsConflict() {
        User owner = newUser("owner");
        ProjectDetailDto project = createProject(owner, ProjectVisibility.PUBLIC);
        loginAs(owner);
        SubProjectDto created = subProjectService.create(project.id(), new CreateSubProjectRequest(
                "可编辑子项目", LocalDate.now(), LocalDate.now().plusDays(5)));

        subProjectService.update(created.id(), new UpdateSubProjectRequest(
                "改名一次", created.startDate(), created.endDate(), created.version()));

        BizException error = assertThrows(BizException.class, () -> subProjectService.update(
                created.id(), new UpdateSubProjectRequest(
                        "改名两次", created.startDate(), created.endDate(), created.version())));

        assertEquals(ErrorCodes.VERSION_CONFLICT, error.getCode());
    }
}
