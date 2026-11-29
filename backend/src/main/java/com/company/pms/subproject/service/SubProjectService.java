package com.company.pms.subproject.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.pms.audit.service.AuditService;
import com.company.pms.common.BizException;
import com.company.pms.common.enums.ProjectStatus;
import com.company.pms.project.domain.Project;
import com.company.pms.security.ProjectAccessService;
import com.company.pms.security.SecurityUtils;
import com.company.pms.subproject.domain.SubProject;
import com.company.pms.subproject.dto.CreateSubProjectRequest;
import com.company.pms.subproject.dto.SubProjectDto;
import com.company.pms.subproject.dto.UpdateSubProjectRequest;
import com.company.pms.subproject.mapper.SubProjectMapper;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 子项目只承载排期（名称 + 起止时间），权限沿用项目管理者语义。 */
@Service
@RequiredArgsConstructor
public class SubProjectService {

    private final SubProjectMapper subProjectMapper;
    private final ProjectAccessService accessService;
    private final AuditService auditService;

    public List<SubProjectDto> listByProject(Long projectId) {
        accessService.requireReadable(projectId);
        return subProjectMapper.selectList(new LambdaQueryWrapper<SubProject>()
                        .eq(SubProject::getProjectId, projectId)
                        .orderByAsc(SubProject::getStartDate)
                        .orderByAsc(SubProject::getId))
                .stream().map(this::toDto).toList();
    }

    @Transactional
    public SubProjectDto create(Long projectId, CreateSubProjectRequest request) {
        requireNotArchived(accessService.requireManageable(projectId));
        validateDates(request.startDate(), request.endDate());

        SubProject subProject = new SubProject();
        subProject.setProjectId(projectId);
        subProject.setName(request.name().trim());
        subProject.setStartDate(request.startDate());
        subProject.setEndDate(request.endDate());
        subProject.setCreatedBy(SecurityUtils.currentUserId());
        subProject.setVersion(0);
        subProjectMapper.insert(subProject);
        auditService.record("SUBPROJECT_CREATED", AuditService.SUBPROJECT, subProject.getId(),
                null, snapshot(subProject));
        return toDto(subProjectMapper.selectById(subProject.getId()));
    }

    @Transactional
    public SubProjectDto update(Long id, UpdateSubProjectRequest request) {
        SubProject subProject = require(id);
        requireNotArchived(accessService.requireManageable(subProject.getProjectId()));
        validateDates(request.startDate(), request.endDate());

        Map<String, Object> before = snapshot(subProject);
        subProject.setName(request.name().trim());
        subProject.setStartDate(request.startDate());
        subProject.setEndDate(request.endDate());
        subProject.setVersion(request.version());
        if (subProjectMapper.updateById(subProject) == 0) {
            throw BizException.versionConflict();
        }
        auditService.record("SUBPROJECT_UPDATED", AuditService.SUBPROJECT, id, before,
                snapshot(subProject));
        return toDto(subProjectMapper.selectById(id));
    }

    @Transactional
    public void delete(Long id) {
        SubProject subProject = require(id);
        requireNotArchived(accessService.requireManageable(subProject.getProjectId()));
        Map<String, Object> before = snapshot(subProject);
        subProjectMapper.deleteById(id);
        auditService.record("SUBPROJECT_DELETED", AuditService.SUBPROJECT, id, before, null);
    }

    private SubProject require(Long id) {
        SubProject subProject = subProjectMapper.selectById(id);
        if (subProject == null) {
            throw BizException.notFound("子项目不存在");
        }
        return subProject;
    }

    private void requireNotArchived(Project project) {
        if (ProjectStatus.ARCHIVED.name().equals(project.getStatus())) {
            throw BizException.badRequest("归档项目不可修改");
        }
    }

    private void validateDates(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw BizException.badRequest("结束日期不能早于开始日期");
        }
    }

    private Map<String, Object> snapshot(SubProject subProject) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("projectId", subProject.getProjectId());
        map.put("name", subProject.getName());
        map.put("startDate", subProject.getStartDate() == null ? null
                : subProject.getStartDate().toString());
        map.put("endDate", subProject.getEndDate() == null ? null
                : subProject.getEndDate().toString());
        return map;
    }

    private SubProjectDto toDto(SubProject subProject) {
        return new SubProjectDto(subProject.getId(), subProject.getProjectId(),
                subProject.getName(), subProject.getStartDate(), subProject.getEndDate(),
                subProject.getVersion());
    }
}
