package com.company.pms.milestone.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.company.pms.attachment.dto.AttachmentDto;
import com.company.pms.attachment.service.AttachmentService;
import com.company.pms.audit.service.AuditService;
import com.company.pms.common.BizException;
import com.company.pms.common.dto.DictRef;
import com.company.pms.common.dto.UserRef;
import com.company.pms.common.enums.DictCategory;
import com.company.pms.common.enums.MilestoneStatus;
import com.company.pms.common.enums.NotificationType;
import com.company.pms.common.enums.ProjectStatus;
import com.company.pms.dictionary.domain.DictItem;
import com.company.pms.dictionary.service.DictionaryService;
import com.company.pms.milestone.domain.Milestone;
import com.company.pms.milestone.dto.CreateMilestoneRequest;
import com.company.pms.milestone.dto.MilestoneDetailDto;
import com.company.pms.milestone.dto.MilestoneDto;
import com.company.pms.milestone.dto.MilestonePermissions;
import com.company.pms.milestone.dto.MilestoneProjectRef;
import com.company.pms.milestone.dto.MilestoneStatusRequest;
import com.company.pms.milestone.dto.UpdateMilestoneRequest;
import com.company.pms.milestone.mapper.MilestoneMapper;
import com.company.pms.notification.service.NotificationService;
import com.company.pms.project.domain.Project;
import com.company.pms.project.service.ProjectService;
import com.company.pms.security.ProjectAccessService;
import com.company.pms.security.SecurityUtils;
import com.company.pms.user.domain.User;
import com.company.pms.user.mapper.UserMapper;
import com.company.pms.user.service.UserService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.HashMap;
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
public class MilestoneService {

    private final MilestoneMapper milestoneMapper;
    private final ProjectService projectService;
    private final ProjectAccessService accessService;
    private final DictionaryService dictionaryService;
    private final UserService userService;
    private final UserMapper userMapper;
    private final AttachmentService attachmentService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final Clock clock;

    public List<MilestoneDto> listByProject(Long projectId) {
        accessService.requireReadable(projectId);
        List<Milestone> milestones = milestoneMapper.selectList(new LambdaQueryWrapper<Milestone>()
                .eq(Milestone::getProjectId, projectId)
                .isNull(Milestone::getDeletedAt)
                .orderByAsc(Milestone::getPlannedDate)
                .orderByAsc(Milestone::getId));
        Map<Long, User> owners = loadUsers(milestones.stream().map(Milestone::getOwnerId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<String, DictItem> types = dictionaryService
                .listByCategory(DictCategory.MILESTONE_TYPE, false).stream()
                .collect(Collectors.toMap(DictItem::getCode, Function.identity(), (a, b) -> a));
        LocalDate today = LocalDate.now(clock);
        return milestones.stream().map(m -> toDto(m, owners, types, today)).toList();
    }

    public MilestoneDetailDto detail(Long id) {
        Milestone milestone = requireMilestone(id);
        Project project = accessService.requireProject(milestone.getProjectId());
        if (!accessService.canRead(project)) {
            throw BizException.notFound("节点不存在");
        }
        return toDetail(milestone, project);
    }

    @Transactional
    public MilestoneDetailDto create(Long projectId, CreateMilestoneRequest request) {
        Project project = accessService.requireManageable(projectId);
        ensureProjectActive(project);
        dictType(request.typeCode());
        Long ownerId = request.ownerId() == null ? project.getOwnerId() : request.ownerId();
        User owner = userService.requireActiveById(ownerId);

        Milestone milestone = new Milestone();
        milestone.setProjectId(projectId);
        milestone.setName(request.name().trim());
        milestone.setTypeCode(request.typeCode());
        milestone.setPlannedDate(request.plannedDate());
        milestone.setImportance(request.importance() == null ? 3 : request.importance());
        milestone.setStatus(MilestoneStatus.PENDING.name());
        milestone.setOwnerId(owner.getId());
        milestone.setAchievements(trimToNull(request.achievements()));
        milestone.setRecentWork(trimToNull(request.recentWork()));
        milestone.setNextPlan(trimToNull(request.nextPlan()));
        milestone.setCreatedBy(SecurityUtils.currentUserId());
        milestone.setVersion(0);
        milestoneMapper.insert(milestone);
        projectService.recalculateProgress(projectId);
        auditService.record("MILESTONE_CREATED", AuditService.MILESTONE, milestone.getId(),
                null, snapshot(milestone));

        if (!Objects.equals(owner.getId(), SecurityUtils.currentUserId())) {
            notifyAssigned(project, milestone);
        }
        return toDetail(milestoneMapper.selectById(milestone.getId()),
                accessService.requireProject(projectId));
    }

    @Transactional
    public MilestoneDetailDto update(Long id, UpdateMilestoneRequest request) {
        Milestone milestone = requireMilestone(id);
        Project project = accessService.requireProject(milestone.getProjectId());
        if (!accessService.canRead(project)) {
            throw BizException.notFound("节点不存在");
        }
        ensureProjectActive(project);
        boolean manager = accessService.canManage(project);
        if (!manager && !accessService.canReportOnMilestone(project, milestone)) {
            throw BizException.forbidden("无权修改该节点");
        }
        MilestoneStatus previousStatus = MilestoneStatus.valueOf(milestone.getStatus());
        Long previousOwner = milestone.getOwnerId();
        Map<String, Object> before = snapshot(milestone);

        if (manager) {
            dictType(request.typeCode());
            Long ownerId = request.ownerId() == null ? project.getOwnerId() : request.ownerId();
            userService.requireActiveById(ownerId);
            milestone.setName(request.name().trim());
            milestone.setTypeCode(request.typeCode());
            milestone.setPlannedDate(request.plannedDate());
            milestone.setImportance(request.importance() == null ? 3 : request.importance());
            milestone.setOwnerId(ownerId);
            if (request.status() != null) {
                applyStatus(milestone, request.status(), request.completedDate());
            }
        } else {
            if (request.status() == MilestoneStatus.CANCELED) {
                throw BizException.forbidden("只有管理者才能取消节点");
            }
            if (request.status() != null) {
                applyStatus(milestone, request.status(), request.completedDate());
            }
        }
        milestone.setAchievements(trimToNull(request.achievements()));
        milestone.setRecentWork(trimToNull(request.recentWork()));
        milestone.setNextPlan(trimToNull(request.nextPlan()));
        milestone.setVersion(request.version());
        if (milestoneMapper.updateById(milestone) == 0) {
            throw BizException.versionConflict();
        }
        if (previousStatus != MilestoneStatus.valueOf(milestone.getStatus())) {
            projectService.recalculateProgress(project.getId());
        }
        if (manager && !Objects.equals(previousOwner, milestone.getOwnerId())
                && !Objects.equals(milestone.getOwnerId(), SecurityUtils.currentUserId())) {
            notifyAssigned(project, milestone);
        }
        auditService.record("MILESTONE_UPDATED", AuditService.MILESTONE, id, before, snapshot(milestone));
        return toDetail(milestoneMapper.selectById(id), accessService.requireProject(project.getId()));
    }

    @Transactional
    public MilestoneDetailDto patchStatus(Long id, MilestoneStatusRequest request) {
        Milestone milestone = requireMilestone(id);
        Project project = accessService.requireProject(milestone.getProjectId());
        if (!accessService.canRead(project)) {
            throw BizException.notFound("节点不存在");
        }
        ensureProjectActive(project);
        if (request.status() == MilestoneStatus.CANCELED && !accessService.canManage(project)) {
            throw BizException.forbidden("只有管理者才能取消节点");
        }
        if (!accessService.canReportOnMilestone(project, milestone)) {
            throw BizException.forbidden("无权修改该节点");
        }
        Map<String, Object> before = snapshot(milestone);
        applyStatus(milestone, request.status(), request.completedDate());
        if (request.version() != null) {
            milestone.setVersion(request.version());
        }
        if (milestoneMapper.updateById(milestone) == 0) {
            throw BizException.versionConflict();
        }
        projectService.recalculateProgress(project.getId());
        auditService.record("MILESTONE_STATUS_CHANGED", AuditService.MILESTONE, id, before,
                snapshot(milestone));
        return toDetail(milestoneMapper.selectById(id), project);
    }

    @Transactional
    public void delete(Long id) {
        Milestone milestone = requireMilestone(id);
        Project project = accessService.requireManageable(milestone.getProjectId());
        ensureProjectActive(project);
        OffsetDateTime now = OffsetDateTime.now(clock);
        Map<String, Object> before = snapshot(milestone);
        markDeleted(id, now);
        attachmentService.softDeleteForMilestone(id, now);
        projectService.recalculateProgress(project.getId());
        auditService.record("MILESTONE_DELETED", AuditService.MILESTONE, id, before, null);
    }

    /** 回收站：列出已软删除的节点，仅项目管理者可见。 */
    public List<MilestoneDto> listDeleted(Long projectId) {
        accessService.requireManageable(projectId);
        List<Milestone> milestones = milestoneMapper.selectList(new LambdaQueryWrapper<Milestone>()
                .eq(Milestone::getProjectId, projectId)
                .isNotNull(Milestone::getDeletedAt)
                .orderByDesc(Milestone::getDeletedAt));
        Map<Long, User> owners = loadUsers(milestones.stream().map(Milestone::getOwnerId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<String, DictItem> types = dictionaryService
                .listByCategory(DictCategory.MILESTONE_TYPE, false).stream()
                .collect(Collectors.toMap(DictItem::getCode, Function.identity(), (a, b) -> a));
        LocalDate today = LocalDate.now(clock);
        return milestones.stream().map(m -> toDto(m, owners, types, today)).toList();
    }

    @Transactional
    public MilestoneDetailDto restore(Long id) {
        Milestone milestone = milestoneMapper.selectById(id);
        if (milestone == null || milestone.getDeletedAt() == null) {
            throw BizException.notFound("节点不存在或不在回收站");
        }
        Project project = accessService.requireManageable(milestone.getProjectId());
        ensureProjectActive(project);
        milestoneMapper.update(null, new LambdaUpdateWrapper<Milestone>()
                .eq(Milestone::getId, id)
                .set(Milestone::getDeletedAt, null));
        attachmentService.restoreForMilestone(id);
        projectService.recalculateProgress(project.getId());
        auditService.record("MILESTONE_RESTORED", AuditService.MILESTONE, id, null,
                snapshot(milestone));
        return toDetail(milestoneMapper.selectById(id), project);
    }

    private Map<String, Object> snapshot(Milestone milestone) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", milestone.getName());
        map.put("typeCode", milestone.getTypeCode());
        map.put("plannedDate", milestone.getPlannedDate() == null ? null
                : milestone.getPlannedDate().toString());
        map.put("status", milestone.getStatus());
        map.put("ownerId", milestone.getOwnerId());
        map.put("importance", milestone.getImportance());
        return map;
    }

    private void markDeleted(Long id, OffsetDateTime at) {
        milestoneMapper.update(null, new LambdaUpdateWrapper<Milestone>()
                .eq(Milestone::getId, id)
                .set(Milestone::getDeletedAt, at));
    }

    private Milestone requireMilestone(Long id) {
        Milestone milestone = milestoneMapper.selectById(id);
        if (milestone == null || milestone.getDeletedAt() != null) {
            throw BizException.notFound("节点不存在");
        }
        return milestone;
    }

    private void ensureProjectActive(Project project) {
        if (ProjectStatus.ARCHIVED.name().equals(project.getStatus())) {
            throw BizException.badRequest("归档项目不可修改");
        }
    }

    private void applyStatus(Milestone milestone, MilestoneStatus status, LocalDate completedDate) {
        milestone.setStatus(status.name());
        if (status == MilestoneStatus.DONE) {
            milestone.setCompletedDate(completedDate == null ? LocalDate.now(clock) : completedDate);
        } else {
            milestone.setCompletedDate(null);
        }
    }

    private void notifyAssigned(Project project, Milestone milestone) {
        notificationService.send(milestone.getOwnerId(), NotificationType.MILESTONE_ASSIGNED,
                "节点已指派给你",
                "项目「" + project.getName() + "」的节点「" + milestone.getName()
                        + "」已指派给你，计划日期 " + milestone.getPlannedDate(),
                project.getId(), milestone.getId(),
                "/?project=" + project.getId() + "&milestone=" + milestone.getId(), null);
    }

    private DictRef dictType(String typeCode) {
        var dto = dictionaryService.requireEnabled(DictCategory.MILESTONE_TYPE, typeCode);
        return new DictRef(dto.code(), dto.label(), dto.color());
    }

    private MilestoneDto toDto(Milestone m, Map<Long, User> owners, Map<String, DictItem> types,
                               LocalDate today) {
        DictItem type = types.get(m.getTypeCode());
        User owner = owners.get(m.getOwnerId());
        return new MilestoneDto(m.getId(), m.getProjectId(), m.getName(),
                type == null ? new DictRef(m.getTypeCode(), m.getTypeCode(), "#6b7280")
                        : new DictRef(type.getCode(), type.getLabel(), type.getColor()),
                m.getPlannedDate(), m.getImportance(), m.getStatus(), m.getCompletedDate(),
                owner == null ? null : new UserRef(owner.getId(), owner.getDisplayName()),
                isOverdue(m, today), m.getVersion());
    }

    private MilestoneDetailDto toDetail(Milestone milestone, Project project) {
        User owner = milestone.getOwnerId() == null ? null : userMapper.selectById(milestone.getOwnerId());
        User creator = milestone.getCreatedBy() == null ? null
                : userMapper.selectById(milestone.getCreatedBy());
        DictItem type = dictionaryService.findByCode(DictCategory.MILESTONE_TYPE, milestone.getTypeCode());
        List<AttachmentDto> attachments = attachmentService.listForMilestone(milestone.getId());
        boolean report = accessService.canReportOnMilestone(project, milestone);
        boolean manage = accessService.canManage(project);
        MilestonePermissions permissions = new MilestonePermissions(manage, manage, report, report, report);
        return new MilestoneDetailDto(
                milestone.getId(), milestone.getName(),
                type == null ? new DictRef(milestone.getTypeCode(), milestone.getTypeCode(), "#6b7280")
                        : new DictRef(type.getCode(), type.getLabel(), type.getColor()),
                milestone.getPlannedDate(), milestone.getImportance(), milestone.getStatus(),
                milestone.getCompletedDate(),
                owner == null ? null : new UserRef(owner.getId(), owner.getDisplayName()),
                isOverdue(milestone, LocalDate.now(clock)),
                new MilestoneProjectRef(project.getId(), project.getName(), project.getStatus(),
                        project.getTypeCode()),
                milestone.getAchievements(), milestone.getRecentWork(), milestone.getNextPlan(),
                attachments,
                creator == null ? null : new UserRef(creator.getId(), creator.getDisplayName()),
                milestone.getCreatedAt(), milestone.getUpdatedAt(), milestone.getVersion(),
                permissions);
    }

    private boolean isOverdue(Milestone milestone, LocalDate today) {
        return MilestoneStatus.PENDING.name().equals(milestone.getStatus())
                && milestone.getPlannedDate() != null
                && milestone.getPlannedDate().isBefore(today);
    }

    private Map<Long, User> loadUsers(Set<Long> ids) {
        if (ids.isEmpty()) {
            return new HashMap<>();
        }
        return userMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
