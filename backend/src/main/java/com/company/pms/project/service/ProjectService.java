package com.company.pms.project.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.company.pms.audit.service.AuditService;
import com.company.pms.common.BizException;
import com.company.pms.common.ErrorCodes;
import com.company.pms.common.PageResult;
import com.company.pms.common.dto.DictRef;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.company.pms.common.dto.UserRef;
import com.company.pms.common.enums.DictCategory;
import com.company.pms.common.enums.NotificationType;
import com.company.pms.common.enums.ProjectRole;
import com.company.pms.common.enums.ProjectStatus;
import com.company.pms.common.enums.ProjectVisibility;
import com.company.pms.dictionary.domain.DictItem;
import com.company.pms.dictionary.service.DictionaryService;
import com.company.pms.milestone.domain.MilestoneStats;
import com.company.pms.milestone.mapper.MilestoneMapper;
import com.company.pms.notification.service.NotificationService;
import com.company.pms.project.domain.Project;
import com.company.pms.project.domain.ProjectFolder;
import com.company.pms.project.domain.ProjectMember;
import com.company.pms.project.dto.AddMemberRequest;
import com.company.pms.project.dto.CreateProjectRequest;
import com.company.pms.project.dto.MemberDto;
import com.company.pms.project.dto.ProjectDetailDto;
import com.company.pms.project.dto.ProjectFolderDto;
import com.company.pms.project.dto.ProjectListItemDto;
import com.company.pms.project.dto.ProjectPermissions;
import com.company.pms.project.dto.ProjectQuery;
import com.company.pms.project.dto.ProjectStatusRequest;
import com.company.pms.project.dto.UpdateMemberRequest;
import com.company.pms.project.dto.UpdateProjectRequest;
import com.company.pms.project.mapper.ProjectFolderMapper;
import com.company.pms.project.mapper.ProjectMapper;
import com.company.pms.project.mapper.ProjectMemberMapper;
import com.company.pms.security.PasswordConfirmationService;
import com.company.pms.security.ProjectAccessService;
import com.company.pms.security.SecurityUtils;
import com.company.pms.setting.service.SettingService;
import com.company.pms.common.AppSettingKeys;
import com.company.pms.template.domain.Template;
import com.company.pms.template.service.TemplateService;
import com.company.pms.user.domain.User;
import com.company.pms.user.mapper.UserMapper;
import com.company.pms.user.service.UserService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private static final int MAX_TAGS = 10;
    private static final int MAX_TAG_LENGTH = 20;

    private final ProjectMapper projectMapper;
    private final ProjectMemberMapper projectMemberMapper;
    private final ProjectFolderMapper folderMapper;
    private final ProjectFolderService folderService;
    private final MilestoneMapper milestoneMapper;
    private final UserMapper userMapper;
    private final UserService userService;
    private final DictionaryService dictionaryService;
    private final TemplateService templateService;
    private final SettingService settingService;
    private final ProjectAccessService accessService;
    private final PasswordConfirmationService passwordConfirmationService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final Clock clock;

    public PageResult<ProjectListItemDto> list(ProjectQuery query) {
        var user = SecurityUtils.currentUser();
        Page<Project> pager = new Page<>(query.page(), Math.min(query.size(), 200));
        Page<Project> result = projectMapper.searchProjects(pager, trimToNull(query.keyword()),
                trimToNull(query.typeCode()), trimToNull(query.status()), query.filterFrom(),
                query.filterTo(), query.includeArchived(), user.isGlobalAdmin(), user.getId());
        return PageResult.of(result, toListItems(result.getRecords()));
    }

    public ProjectDetailDto detail(Long id) {
        Project project = accessService.requireReadable(id);
        return toDetail(project);
    }

    @Transactional
    public ProjectDetailDto create(CreateProjectRequest request) {
        var user = SecurityUtils.currentUser();
        if (!user.isGlobalAdmin()
                && !settingService.getBoolean(AppSettingKeys.ALLOW_USER_CREATE_PROJECT, true)) {
            throw BizException.forbidden("系统已关闭普通用户创建项目");
        }
        validateDates(request.startDate(), request.plannedEndDate());
        User owner = userService.requireActiveById(request.ownerId());
        dictionaryService.requireEnabled(DictCategory.PROJECT_TYPE, request.typeCode());
        Template template = request.templateId() == null ? null
                : templateService.requirePublished(request.templateId());
        Map<String, Object> customValues = templateService.validateAndNormalize(
                template == null ? null : template.getId(), request.customValues());

        Project project = new Project();
        project.setName(request.name().trim());
        project.setDescription(trimToNull(request.description()));
        project.setTypeCode(request.typeCode());
        project.setStatus(ProjectStatus.NOT_STARTED.name());
        project.setVisibility(request.visibility() == null ? ProjectVisibility.PUBLIC.name()
                : request.visibility().name());
        project.setOwnerId(owner.getId());
        project.setStartDate(request.startDate());
        project.setPlannedEndDate(request.plannedEndDate());
        project.setTemplateId(template == null ? null : template.getId());
        project.setCustomValues(customValues);
        project.setFolderId(resolveFolderId(request.folderName()));
        List<String> tags = normalizeTags(request.tags());
        project.setTags(writeTags(tags));
        project.setProgress(0);
        project.setMilestoneTotal(0);
        project.setMilestoneDone(0);
        project.setCreatedBy(user.getId());
        project.setVersion(0);
        project.setSearchText(buildSearchText(project.getName(), project.getDescription(),
                owner.getDisplayName(), request.typeCode(), template, customValues, tags));
        projectMapper.insert(project);

        insertMember(project.getId(), owner.getId(), ProjectRole.OWNER);
        if (!owner.getId().equals(user.getId())) {
            insertMember(project.getId(), user.getId(), ProjectRole.MANAGER);
        }
        return toDetail(projectMapper.selectById(project.getId()));
    }

    @Transactional
    public ProjectDetailDto update(Long id, UpdateProjectRequest request) {
        Project project = accessService.requireManageable(id);
        validateDates(request.startDate(), request.plannedEndDate());
        dictionaryService.requireEnabled(DictCategory.PROJECT_TYPE, request.typeCode());
        Template template = request.templateId() == null ? null
                : templateService.requirePublished(request.templateId());
        boolean templateChanged = !Objects.equals(project.getTemplateId(), request.templateId());
        if (templateChanged && !accessService.canOwnerLevel(project)) {
            throw BizException.forbidden("更换模板需要项目负责人操作");
        }
        Map<String, Object> rawValues = request.customValues() != null ? request.customValues()
                : (request.templateId() == null ? new LinkedHashMap<>() : project.getCustomValues());
        Map<String, Object> customValues = templateService.validateAndNormalize(
                template == null ? null : template.getId(), rawValues);

        if (request.status() != null) {
            if (request.status() == ProjectStatus.ARCHIVED && !accessService.canOwnerLevel(project)) {
                throw BizException.forbidden("仅项目负责人可归档项目");
            }
            applyStatus(project, request.status());
        }
        project.setName(request.name().trim());
        project.setDescription(trimToNull(request.description()));
        project.setTypeCode(request.typeCode());
        if (request.visibility() != null) {
            project.setVisibility(request.visibility().name());
        }
        project.setStartDate(request.startDate());
        project.setPlannedEndDate(request.plannedEndDate());
        project.setTemplateId(template == null ? null : template.getId());
        project.setCustomValues(customValues);
        project.setFolderId(resolveFolderId(request.folderName()));
        List<String> tags = normalizeTags(request.tags());
        project.setTags(writeTags(tags));
        User owner = userService.requireById(project.getOwnerId());
        project.setSearchText(buildSearchText(project.getName(), project.getDescription(),
                owner.getDisplayName(), project.getTypeCode(), template, customValues, tags));
        project.setVersion(request.version());
        if (projectMapper.updateById(project) == 0) {
            throw BizException.versionConflict();
        }
        return toDetail(projectMapper.selectById(id));
    }

    @Transactional
    public ProjectDetailDto patchStatus(Long id, ProjectStatusRequest request) {
        Project project = accessService.requireManageable(id);
        if (request.status() == ProjectStatus.ARCHIVED && !accessService.canOwnerLevel(project)) {
            throw BizException.forbidden("仅项目负责人可归档项目");
        }
        String previousStatus = project.getStatus();
        applyStatus(project, request.status());
        if (request.version() != null) {
            project.setVersion(request.version());
        }
        if (projectMapper.updateById(project) == 0) {
            throw BizException.versionConflict();
        }
        auditService.record("PROJECT_STATUS_CHANGED", AuditService.PROJECT, id,
                Map.of("status", previousStatus), Map.of("status", project.getStatus()));
        return toDetail(projectMapper.selectById(id));
    }

    @Transactional
    public ProjectDetailDto archive(Long id, Integer version) {
        Project project = accessService.requireOwnerLevel(id);
        String previousStatus = project.getStatus();
        project.setStatus(ProjectStatus.ARCHIVED.name());
        if (version != null) {
            project.setVersion(version);
        }
        if (projectMapper.updateById(project) == 0) {
            throw BizException.versionConflict();
        }
        auditService.record("PROJECT_ARCHIVED", AuditService.PROJECT, id,
                Map.of("status", previousStatus), Map.of("status", ProjectStatus.ARCHIVED.name()));
        return toDetail(projectMapper.selectById(id));
    }

    /**
     * 正式更换负责人。调用方必须先完成权限与确认流程（转让申请审批），
     * 本方法只负责数据写入、成员角色调整与审计。
     */
    @Transactional
    public Project changeOwner(Project project, User newOwner) {
        Long oldOwnerId = project.getOwnerId();
        project.setOwnerId(newOwner.getId());
        project.setSearchText(buildSearchText(project.getName(), project.getDescription(),
                newOwner.getDisplayName(), project.getTypeCode(),
                project.getTemplateId() == null ? null : templateService.requireById(project.getTemplateId()),
                project.getCustomValues(), readTags(project.getTags())));
        if (projectMapper.updateById(project) == 0) {
            throw BizException.versionConflict();
        }
        upsertMemberRole(project.getId(), newOwner.getId(), ProjectRole.OWNER);
        if (!oldOwnerId.equals(newOwner.getId())) {
            ProjectMember oldMember = findMember(project.getId(), oldOwnerId);
            if (oldMember == null) {
                insertMember(project.getId(), oldOwnerId, ProjectRole.MANAGER);
            } else {
                oldMember.setProjectRole(ProjectRole.MANAGER.name());
                projectMemberMapper.updateById(oldMember);
            }
        }
        auditService.record("PROJECT_OWNER_CHANGED", AuditService.PROJECT, project.getId(),
                Map.of("ownerId", oldOwnerId), Map.of("ownerId", newOwner.getId()));
        return projectMapper.selectById(project.getId());
    }

    public List<MemberDto> listMembers(Long projectId) {
        accessService.requireReadable(projectId);
        return toMemberDtos(projectId);
    }

    @Transactional
    public List<MemberDto> addMember(Long projectId, AddMemberRequest request) {
        Project project = accessService.requireManageable(projectId);
        if (request.projectRole() == ProjectRole.OWNER) {
            throw BizException.badRequest("新增成员不能直接设为负责人，请使用转让负责人");
        }
        User user = userService.requireActiveById(request.userId());
        if (findMember(projectId, user.getId()) != null) {
            throw BizException.conflict(ErrorCodes.DUPLICATE, "该用户已是项目成员");
        }
        insertMember(projectId, user.getId(), request.projectRole());
        notificationService.send(user.getId(), NotificationType.PROJECT_MEMBER_ADDED,
                "你已被加入项目", "你已被加入项目「" + project.getName() + "」，角色："
                        + roleLabel(request.projectRole().name()),
                projectId, null, "/?project=" + projectId, null);
        auditService.record("MEMBER_ADDED", AuditService.MEMBER, user.getId(), null,
                Map.of("projectId", projectId, "role", request.projectRole().name()));
        return toMemberDtos(projectId);
    }

    @Transactional
    public List<MemberDto> updateMember(Long projectId, Long userId, UpdateMemberRequest request) {
        Project project = accessService.requireManageable(projectId);
        if (request.projectRole() == ProjectRole.OWNER) {
            throw BizException.badRequest("请使用转让负责人修改项目负责人");
        }
        ProjectMember member = findMember(projectId, userId);
        if (member == null) {
            throw BizException.notFound("项目成员不存在");
        }
        if (Objects.equals(project.getOwnerId(), userId)) {
            throw BizException.badRequest("不能修改项目负责人的成员角色");
        }
        String previousRole = member.getProjectRole();
        if (Objects.equals(userId, SecurityUtils.currentUserId())
                && !Objects.equals(previousRole, request.projectRole().name())) {
            passwordConfirmationService.require(userId, request.currentPassword());
        }
        member.setProjectRole(request.projectRole().name());
        projectMemberMapper.updateById(member);
        auditService.record("MEMBER_ROLE_CHANGED", AuditService.MEMBER, userId,
                Map.of("projectId", projectId, "role", previousRole),
                Map.of("projectId", projectId, "role", member.getProjectRole()));
        return toMemberDtos(projectId);
    }

    @Transactional
    public List<MemberDto> removeMember(Long projectId, Long userId) {
        Project project = accessService.requireManageable(projectId);
        if (Objects.equals(project.getOwnerId(), userId)) {
            throw BizException.badRequest("不能移除项目负责人");
        }
        ProjectMember member = findMember(projectId, userId);
        if (member == null) {
            throw BizException.notFound("项目成员不存在");
        }
        projectMemberMapper.deleteById(member.getId());
        auditService.record("MEMBER_REMOVED", AuditService.MEMBER, userId,
                Map.of("projectId", projectId, "role", member.getProjectRole()), null);
        return toMemberDtos(projectId);
    }

    public void recalculateProgress(Long projectId) {
        MilestoneStats stats = milestoneMapper.statsForProject(projectId);
        int total = stats.totalInt();
        int done = stats.doneInt();
        projectMapper.updateProgress(projectId, total, done,
                com.company.pms.common.ProgressCalculator.compute(done, total));
    }

    private void applyStatus(Project project, ProjectStatus status) {
        project.setStatus(status.name());
        if (status == ProjectStatus.COMPLETED && project.getActualEndDate() == null) {
            project.setActualEndDate(LocalDate.now(clock));
        }
        if (status != ProjectStatus.COMPLETED && status != ProjectStatus.ARCHIVED) {
            project.setActualEndDate(null);
        }
    }

    private List<ProjectListItemDto> toListItems(List<Project> projects) {
        if (projects.isEmpty()) {
            return List.of();
        }
        Set<Long> ownerIds = projects.stream().map(Project::getOwnerId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, User> owners = loadUsers(ownerIds);
        Map<String, DictItem> types = dictionaryService
                .listByCategory(DictCategory.PROJECT_TYPE, false).stream()
                .collect(Collectors.toMap(DictItem::getCode, Function.identity(), (a, b) -> a));
        LocalDate today = LocalDate.now(clock);
        Map<Long, String> folderNames = loadFolderNames(projects);
        Map<Long, String> memberRoles = loadMemberRoles(projects);
        return projects.stream().map(p -> new ProjectListItemDto(
                p.getId(), p.getName(), p.getDescription(), typeRef(p.getTypeCode(), types),
                p.getStatus(), p.getVisibility(),
                new UserRef(p.getOwnerId(), displayName(owners.get(p.getOwnerId()))),
                memberRoles.get(p.getId()),
                p.getStartDate(), p.getPlannedEndDate(), p.getActualEndDate(),
                p.getProgress(), p.getMilestoneTotal(), p.getMilestoneDone(),
                isOverdue(p, today), folderRef(p, folderNames), tagsOf(p),
                p.getCreatedAt())).toList();
    }

    /** 当前登录用户在各项目中的角色，用于前端「负责 / 参与 / 公开」分类。 */
    private Map<Long, String> loadMemberRoles(List<Project> projects) {
        Long userId = SecurityUtils.currentUser().getId();
        List<Long> projectIds = projects.stream().map(Project::getId).toList();
        return projectMemberMapper.selectList(new LambdaQueryWrapper<ProjectMember>()
                        .eq(ProjectMember::getUserId, userId)
                        .in(ProjectMember::getProjectId, projectIds))
                .stream()
                .collect(Collectors.toMap(ProjectMember::getProjectId, ProjectMember::getProjectRole,
                        (a, b) -> a));
    }

    private Map<Long, String> loadFolderNames(List<Project> projects) {
        Set<Long> ids = projects.stream().map(Project::getFolderId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return folderMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(ProjectFolder::getId, ProjectFolder::getName));
    }

    private ProjectFolderDto folderRef(Project project, Map<Long, String> names) {
        Long id = project.getFolderId();
        if (id == null || !names.containsKey(id)) {
            return null;
        }
        return new ProjectFolderDto(id, names.get(id), 0);
    }

    private List<String> tagsOf(Project project) {
        return readTags(project.getTags());
    }

    private static final ObjectMapper JSON = new ObjectMapper();

    private static String writeTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return "[]";
        }
        try {
            return JSON.writeValueAsString(tags);
        } catch (Exception e) {
            throw BizException.badRequest("标签格式不合法");
        }
    }

    private static List<String> readTags(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return JSON.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    private Long resolveFolderId(String folderName) {
        ProjectFolder folder = folderService.resolveByName(folderName);
        return folder == null ? null : folder.getId();
    }

    /** 去空白、去重、限长限量；返回不可变列表，避免调用方误改。 */
    private List<String> normalizeTags(List<String> tags) {
        if (tags == null || tags.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> unique = new LinkedHashSet<>();
        for (String raw : tags) {
            if (raw == null) {
                continue;
            }
            String tag = raw.trim();
            if (tag.isEmpty()) {
                continue;
            }
            if (tag.length() > MAX_TAG_LENGTH) {
                throw BizException.badRequest("单个标签不能超过 " + MAX_TAG_LENGTH + " 字");
            }
            unique.add(tag);
        }
        if (unique.size() > MAX_TAGS) {
            throw BizException.badRequest("标签最多 " + MAX_TAGS + " 个");
        }
        return List.copyOf(unique);
    }

    private ProjectDetailDto toDetail(Project project) {
        User owner = userMapper.selectById(project.getOwnerId());
        User creator = project.getCreatedBy() == null ? null : userMapper.selectById(project.getCreatedBy());
        String templateName = null;
        if (project.getTemplateId() != null) {
            Template template = templateService.maybeById(project.getTemplateId());
            templateName = template == null ? null : template.getName() + " v" + template.getVersion();
        }
        ProjectPermissions permissions = accessService.permissionsOf(project);
        return new ProjectDetailDto(
                project.getId(), project.getName(), project.getDescription(), typeRef(project.getTypeCode(), null),
                project.getStatus(), project.getVisibility(),
                new UserRef(project.getOwnerId(), displayName(owner)),
                toMemberDtos(project.getId()),
                project.getStartDate(), project.getPlannedEndDate(), project.getActualEndDate(),
                project.getTemplateId(), templateName, project.getCustomValues(),
                folderRef(project, loadFolderNames(List.of(project))), tagsOf(project),
                project.getProgress(), project.getMilestoneTotal(), project.getMilestoneDone(),
                isOverdue(project, LocalDate.now(clock)),
                creator == null ? null : new UserRef(creator.getId(), creator.getDisplayName()),
                project.getCreatedAt(), project.getUpdatedAt(), project.getVersion(), permissions);
    }

    private List<MemberDto> toMemberDtos(Long projectId) {
        List<ProjectMember> members = projectMemberMapper.selectList(
                new LambdaQueryWrapper<ProjectMember>().eq(ProjectMember::getProjectId, projectId));
        Map<Long, User> users = loadUsers(members.stream().map(ProjectMember::getUserId)
                .collect(Collectors.toSet()));
        Map<String, Integer> rank = Map.of("OWNER", 0, "MANAGER", 1, "MEMBER", 2, "VIEWER", 3);
        return members.stream()
                .sorted(Comparator.comparingInt(m -> rank.getOrDefault(m.getProjectRole(), 9)))
                .map(m -> {
                    User user = users.get(m.getUserId());
                    return new MemberDto(m.getUserId(), user == null ? null : user.getUsername(),
                            user == null ? "已删除用户" : user.getDisplayName(), m.getProjectRole(),
                            m.getJoinedAt());
                }).toList();
    }

    private Map<Long, User> loadUsers(Set<Long> ids) {
        if (ids.isEmpty()) {
            return new HashMap<>();
        }
        return userMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
    }

    private DictRef typeRef(String code, Map<String, DictItem> preloaded) {
        DictItem item = preloaded != null ? preloaded.get(code)
                : dictionaryService.findByCode(DictCategory.PROJECT_TYPE, code);
        if (item == null) {
            return new DictRef(code, code, "#6b7280");
        }
        return new DictRef(item.getCode(), item.getLabel(), item.getColor());
    }

    private String displayName(User user) {
        return user == null ? "已删除用户" : user.getDisplayName();
    }

    private boolean isOverdue(Project project, LocalDate today) {
        return ProjectStatus.IN_PROGRESS.name().equals(project.getStatus())
                && project.getPlannedEndDate() != null
                && project.getPlannedEndDate().isBefore(today);
    }

    private ProjectMember findMember(Long projectId, Long userId) {
        return projectMemberMapper.selectOne(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getProjectId, projectId)
                .eq(ProjectMember::getUserId, userId));
    }

    private void insertMember(Long projectId, Long userId, ProjectRole role) {
        ProjectMember member = new ProjectMember();
        member.setProjectId(projectId);
        member.setUserId(userId);
        member.setProjectRole(role.name());
        member.setJoinedAt(OffsetDateTime.now());
        projectMemberMapper.insert(member);
    }

    private void upsertMemberRole(Long projectId, Long userId, ProjectRole role) {
        ProjectMember member = findMember(projectId, userId);
        if (member == null) {
            insertMember(projectId, userId, role);
        } else {
            member.setProjectRole(role.name());
            projectMemberMapper.updateById(member);
        }
    }

    private String buildSearchText(String name, String description, String ownerName, String typeCode,
                                   Template template, Map<String, Object> customValues,
                                   List<String> tags) {
        List<String> parts = new ArrayList<>();
        parts.add(name);
        if (StringUtils.hasText(description)) {
            parts.add(description);
        }
        if (StringUtils.hasText(ownerName)) {
            parts.add(ownerName);
        }
        parts.add(typeCode);
        parts.add(dictionaryService.labelOf(DictCategory.PROJECT_TYPE, typeCode));
        if (tags != null && !tags.isEmpty()) {
            parts.addAll(tags);
        }
        if (template != null) {
            parts.add(template.getName());
        }
        String customText = templateService.customValuesSearchText(customValues);
        if (StringUtils.hasText(customText)) {
            parts.add(customText);
        }
        return String.join(" ", parts).trim();
    }

    private void validateDates(LocalDate start, LocalDate plannedEnd) {
        if (plannedEnd.isBefore(start)) {
            throw BizException.badRequest("预计结束日期不能早于开始日期");
        }
    }

    private String roleLabel(String role) {
        return switch (role) {
            case "OWNER" -> "负责人";
            case "MANAGER" -> "管理者";
            case "MEMBER" -> "成员";
            case "VIEWER" -> "只读";
            default -> role;
        };
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
