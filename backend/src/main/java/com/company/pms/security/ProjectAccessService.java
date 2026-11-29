package com.company.pms.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.pms.common.BizException;
import com.company.pms.common.enums.ProjectRole;
import com.company.pms.common.enums.ProjectVisibility;
import com.company.pms.milestone.domain.Milestone;
import com.company.pms.project.domain.Project;
import com.company.pms.project.domain.ProjectMember;
import com.company.pms.project.dto.ProjectPermissions;
import com.company.pms.project.mapper.ProjectMapper;
import com.company.pms.project.mapper.ProjectMemberMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Single place for project-level data permissions. Controllers and other services
 * must go through this service instead of composing permission rules themselves.
 */
@Service
@RequiredArgsConstructor
public class ProjectAccessService {

    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;

    public Project requireProject(Long projectId) {
        Project project = projectMapper.selectById(projectId);
        if (project == null) {
            throw BizException.notFound("项目不存在");
        }
        return project;
    }

    /**
     * Loads a project the current user is allowed to read. Missing projects and
     * private projects without access both return 404 to avoid leaking existence.
     */
    public Project requireReadable(Long projectId) {
        Project project = requireProject(projectId);
        if (!canRead(project)) {
            throw BizException.notFound("项目不存在");
        }
        return project;
    }

    public Project requireManageable(Long projectId) {
        Project project = requireReadable(projectId);
        if (!canManage(project)) {
            throw BizException.forbidden("无权修改该项目");
        }
        return project;
    }

    public Project requireOwnerLevel(Long projectId) {
        Project project = requireReadable(projectId);
        if (!canOwnerLevel(project)) {
            throw BizException.forbidden("仅项目负责人或系统管理员可执行该操作");
        }
        return project;
    }

    public boolean canRead(Project project) {
        AppUserPrincipal user = SecurityUtils.currentUser();
        if (user.isGlobalAdmin()) {
            return true;
        }
        if (ProjectVisibility.PUBLIC.name().equals(project.getVisibility())) {
            return true;
        }
        return roleOf(project.getId(), user.getId()) != null;
    }

    public boolean canManage(Project project) {
        AppUserPrincipal user = SecurityUtils.currentUser();
        if (user.isGlobalAdmin()) {
            return true;
        }
        ProjectRole role = roleOf(project.getId(), user.getId());
        return role == ProjectRole.OWNER || role == ProjectRole.MANAGER;
    }

    public boolean canOwnerLevel(Project project) {
        AppUserPrincipal user = SecurityUtils.currentUser();
        if (user.isGlobalAdmin()) {
            return true;
        }
        return roleOf(project.getId(), user.getId()) == ProjectRole.OWNER;
    }

    public ProjectRole roleOf(Long projectId, Long userId) {
        ProjectMember member = projectMemberMapper.selectOne(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getProjectId, projectId)
                .eq(ProjectMember::getUserId, userId));
        if (member == null) {
            return null;
        }
        return ProjectRole.valueOf(member.getProjectRole());
    }

    public boolean canReportOnMilestone(Project project, Milestone milestone) {
        AppUserPrincipal user = SecurityUtils.currentUser();
        if (user.isGlobalAdmin() || canManage(project)) {
            return true;
        }
        ProjectRole role = roleOf(project.getId(), user.getId());
        if (role == null || role == ProjectRole.VIEWER) {
            return false;
        }
        return milestone.getOwnerId() != null && milestone.getOwnerId().equals(user.getId());
    }

    public ProjectPermissions permissionsOf(Project project) {
        boolean manage = canManage(project);
        boolean ownerLevel = canOwnerLevel(project);
        return new ProjectPermissions(manage, manage, ownerLevel, ownerLevel, manage, manage);
    }
}
