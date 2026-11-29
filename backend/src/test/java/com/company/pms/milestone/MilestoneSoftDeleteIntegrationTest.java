package com.company.pms.milestone;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.pms.IntegrationTestBase;
import com.company.pms.audit.domain.AuditLog;
import com.company.pms.audit.mapper.AuditLogMapper;
import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.common.enums.MilestoneStatus;
import com.company.pms.common.enums.ProjectVisibility;
import com.company.pms.milestone.dto.CreateMilestoneRequest;
import com.company.pms.milestone.dto.MilestoneDetailDto;
import com.company.pms.milestone.dto.MilestoneStatusRequest;
import com.company.pms.milestone.service.MilestoneService;
import com.company.pms.project.dto.CreateProjectRequest;
import com.company.pms.project.dto.ProjectDetailDto;
import com.company.pms.project.service.ProjectService;
import com.company.pms.user.domain.User;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class MilestoneSoftDeleteIntegrationTest extends IntegrationTestBase {

    @Autowired
    private ProjectService projectService;

    @Autowired
    private MilestoneService milestoneService;

    @Autowired
    private AuditLogMapper auditLogMapper;

    @Test
    void deletingHidesMilestoneRecalculatesProgressAndCanBeRestored() {
        User owner = newUser("owner");
        loginAs(owner);
        ProjectDetailDto project = projectService.create(new CreateProjectRequest(
                uniqueProjectName("集成测试项目"), null, "AI", ProjectVisibility.PUBLIC, owner.getId(),
                LocalDate.now(), LocalDate.now().plusDays(30), null, null, null, null));
        MilestoneDetailDto milestone = milestoneService.create(project.id(),
                new CreateMilestoneRequest("节点A", "REPORT", LocalDate.now(), 3,
                        owner.getId(), null, null, null));
        milestoneService.patchStatus(milestone.id(),
                new MilestoneStatusRequest(MilestoneStatus.DONE, null, milestone.version()));
        assertEquals(100, projectService.detail(project.id()).progress());

        milestoneService.delete(milestone.id());

        assertTrue(milestoneService.listByProject(project.id()).isEmpty());
        assertEquals(0, projectService.detail(project.id()).progress());
        assertEquals(1, milestoneService.listDeleted(project.id()).size());
        BizException hidden = assertThrows(BizException.class,
                () -> milestoneService.detail(milestone.id()));
        assertEquals(ErrorCodes.NOT_FOUND, hidden.getCode());

        milestoneService.restore(milestone.id());

        assertEquals(1, milestoneService.listByProject(project.id()).size());
        assertTrue(milestoneService.listDeleted(project.id()).isEmpty());
        assertEquals(100, projectService.detail(project.id()).progress());
    }

    @Test
    void deletingWritesAuditTrail() {
        User owner = newUser("owner");
        loginAs(owner);
        ProjectDetailDto project = projectService.create(new CreateProjectRequest(
                uniqueProjectName("集成测试项目"), null, "AI", ProjectVisibility.PUBLIC, owner.getId(),
                LocalDate.now(), LocalDate.now().plusDays(30), null, null, null, null));
        MilestoneDetailDto milestone = milestoneService.create(project.id(),
                new CreateMilestoneRequest("节点B", "REPORT", LocalDate.now(), 3,
                        owner.getId(), null, null, null));

        milestoneService.delete(milestone.id());

        long deleted = auditLogMapper.selectCount(new LambdaQueryWrapper<AuditLog>()
                .eq(AuditLog::getAction, "MILESTONE_DELETED")
                .eq(AuditLog::getEntityId, milestone.id()));
        assertEquals(1, deleted);
        assertEquals(owner.getId(), auditLogMapper.selectList(new LambdaQueryWrapper<AuditLog>()
                        .eq(AuditLog::getAction, "MILESTONE_DELETED")
                        .eq(AuditLog::getEntityId, milestone.id()))
                .get(0).getActorId());
    }

    @Test
    void nonManagerCannotRestore() {
        User owner = newUser("owner");
        User outsider = newUser("outsider");
        loginAs(owner);
        ProjectDetailDto project = projectService.create(new CreateProjectRequest(
                uniqueProjectName("集成测试项目"), null, "AI", ProjectVisibility.PUBLIC, owner.getId(),
                LocalDate.now(), LocalDate.now().plusDays(30), null, null, null, null));
        MilestoneDetailDto milestone = milestoneService.create(project.id(),
                new CreateMilestoneRequest("节点C", "REPORT", LocalDate.now(), 3,
                        owner.getId(), null, null, null));
        milestoneService.delete(milestone.id());

        loginAs(outsider);
        BizException denied = assertThrows(BizException.class,
                () -> milestoneService.restore(milestone.id()));
        assertEquals(ErrorCodes.FORBIDDEN, denied.getCode());
    }
}
