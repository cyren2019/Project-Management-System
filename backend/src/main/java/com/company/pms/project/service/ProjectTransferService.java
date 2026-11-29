package com.company.pms.project.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.company.pms.audit.service.AuditService;
import com.company.pms.common.BizException;
import com.company.pms.common.dto.UserRef;
import com.company.pms.common.enums.NotificationType;
import com.company.pms.common.enums.ProjectStatus;
import com.company.pms.notification.service.NotificationService;
import com.company.pms.project.domain.Project;
import com.company.pms.project.domain.ProjectTransferRequest;
import com.company.pms.project.dto.AcceptTransferRequest;
import com.company.pms.project.dto.CreateTransferRequest;
import com.company.pms.project.dto.RejectTransferRequest;
import com.company.pms.project.dto.TransferRequestDto;
import com.company.pms.project.mapper.ProjectMapper;
import com.company.pms.project.mapper.ProjectTransferRequestMapper;
import com.company.pms.security.PasswordConfirmationService;
import com.company.pms.security.ProjectAccessService;
import com.company.pms.security.SecurityUtils;
import com.company.pms.user.domain.User;
import com.company.pms.user.mapper.UserMapper;
import com.company.pms.user.service.UserService;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

/**
 * 项目转让申请：负责人发起 → 目标用户同意后生效 / 拒绝后通知发起人。
 * 发起与接受都会改变双方权限，必须通过 {@link PasswordConfirmationService} 二次确认密码。
 */
@Service
@RequiredArgsConstructor
public class ProjectTransferService {

    private static final String PENDING = ProjectTransferRequest.PENDING;
    private static final String ACCEPTED = ProjectTransferRequest.ACCEPTED;
    private static final String REJECTED = ProjectTransferRequest.REJECTED;
    private static final String CANCELED = ProjectTransferRequest.CANCELED;

    private final ProjectTransferRequestMapper transferMapper;
    private final ProjectMapper projectMapper;
    private final UserMapper userMapper;
    private final ProjectService projectService;
    private final ProjectAccessService accessService;
    private final UserService userService;
    private final PasswordConfirmationService passwordConfirmationService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final Clock clock;

    @Transactional
    public TransferRequestDto request(Long projectId, CreateTransferRequest request) {
        Project project = accessService.requireOwnerLevel(projectId);
        Long userId = SecurityUtils.currentUserId();
        if (!Objects.equals(project.getOwnerId(), userId)) {
            throw BizException.forbidden("仅项目负责人可以发起转让");
        }
        if (ProjectStatus.ARCHIVED.name().equals(project.getStatus())) {
            throw BizException.badRequest("已归档项目不能转让");
        }
        if (Objects.equals(request.toUserId(), userId)) {
            throw BizException.badRequest("不能转让给自己");
        }
        passwordConfirmationService.require(userId, request.password());
        User target = userService.requireActiveById(request.toUserId());
        if (findPending(projectId) != null) {
            throw BizException.badRequest("已有待确认的转让申请，请等待对方处理或先撤回");
        }

        ProjectTransferRequest row = new ProjectTransferRequest();
        row.setProjectId(projectId);
        row.setFromUserId(userId);
        row.setToUserId(target.getId());
        row.setStatus(PENDING);
        row.setMessage(trimToNull(request.message()));
        transferMapper.insert(row);

        User from = userService.requireById(userId);
        notificationService.send(target.getId(), NotificationType.PROJECT_TRANSFER_REQUESTED,
                "项目转让申请",
                from.getDisplayName() + " 申请将项目「" + project.getName()
                        + "」转让给你，接受后将由你担任项目负责人。",
                projectId, null, row.getId(), "/?project=" + projectId,
                "transfer-requested:" + row.getId());
        auditService.record("PROJECT_TRANSFER_REQUESTED", AuditService.PROJECT, projectId,
                Map.of("ownerId", userId),
                Map.of("transferRequestId", row.getId(), "toUserId", target.getId()));
        return toDto(row, project, from, target);
    }

    /**
     * 接受转让。若项目负责人已被其他操作改变，则申请自动失效并发起人需要重新发起；
     * 这里返回 CANCELED 的结果而不是抛异常，避免事务回滚掉失效状态。
     */
    @Transactional
    public TransferRequestDto accept(Long id, AcceptTransferRequest request) {
        ProjectTransferRequest row = requirePending(id);
        Long userId = SecurityUtils.currentUserId();
        if (!Objects.equals(row.getToUserId(), userId)) {
            throw BizException.notFound("转让申请不存在");
        }
        passwordConfirmationService.require(userId, request.password());

        Project project = projectMapper.selectById(row.getProjectId());
        if (project == null) {
            throw BizException.notFound("项目不存在");
        }
        User from = userService.requireById(row.getFromUserId());
        if (ProjectStatus.ARCHIVED.name().equals(project.getStatus())
                || !Objects.equals(project.getOwnerId(), row.getFromUserId())) {
            resolve(row, CANCELED);
            User to = userService.requireById(row.getToUserId());
            return toDto(row, project, from, to);
        }

        User newOwner = userService.requireActiveById(userId);
        projectService.changeOwner(project, newOwner);
        resolve(row, ACCEPTED);

        // changeOwner 已更新 projects 行；通知走 REQUIRES_NEW 时，其 projects 外键检查
        // 会等待本事务持有的行锁，形成自等待死锁。提交后再发送通知。
        afterCommit(() -> notificationService.send(from.getId(),
                NotificationType.PROJECT_TRANSFER_ACCEPTED,
                "转让申请已接受",
                newOwner.getDisplayName() + " 已接受项目「" + project.getName()
                        + "」的转让申请，项目负责人已变更。",
                project.getId(), null, row.getId(), "/?project=" + project.getId(),
                "transfer-accepted:" + row.getId()));
        auditService.record("PROJECT_TRANSFER_ACCEPTED", AuditService.PROJECT, project.getId(),
                Map.of("transferRequestId", id, "status", PENDING),
                Map.of("transferRequestId", id, "status", ACCEPTED, "ownerId", newOwner.getId()));
        return toDto(row, project, from, newOwner);
    }

    @Transactional
    public TransferRequestDto reject(Long id, RejectTransferRequest request) {
        ProjectTransferRequest row = requirePending(id);
        Long userId = SecurityUtils.currentUserId();
        if (!Objects.equals(row.getToUserId(), userId)) {
            throw BizException.notFound("转让申请不存在");
        }
        resolve(row, REJECTED);
        Project project = projectMapper.selectById(row.getProjectId());
        User from = userService.requireById(row.getFromUserId());
        User to = userService.requireById(row.getToUserId());
        String reason = request == null ? null : trimToNull(request.reason());
        notificationService.send(from.getId(), NotificationType.PROJECT_TRANSFER_REJECTED,
                "转让申请被拒绝",
                to.getDisplayName() + " 拒绝了项目「" + projectName(project) + "」的转让申请。"
                        + (reason == null ? "" : "说明：" + reason),
                row.getProjectId(), null, row.getId(), "/?project=" + row.getProjectId(),
                "transfer-rejected:" + row.getId());
        auditService.record("PROJECT_TRANSFER_REJECTED", AuditService.PROJECT, row.getProjectId(),
                Map.of("transferRequestId", id, "status", PENDING),
                Map.of("transferRequestId", id, "status", REJECTED));
        return toDto(row, project, from, to);
    }

    @Transactional
    public TransferRequestDto cancel(Long id) {
        ProjectTransferRequest row = requirePending(id);
        Long userId = SecurityUtils.currentUserId();
        if (!Objects.equals(row.getFromUserId(), userId)) {
            throw BizException.notFound("转让申请不存在");
        }
        resolve(row, CANCELED);
        Project project = projectMapper.selectById(row.getProjectId());
        User from = userService.requireById(row.getFromUserId());
        User to = userService.requireById(row.getToUserId());
        notificationService.send(to.getId(), NotificationType.PROJECT_TRANSFER_CANCELED,
                "转让申请已撤回",
                from.getDisplayName() + " 撤回了项目「" + projectName(project) + "」的转让申请。",
                row.getProjectId(), null, row.getId(), "/?project=" + row.getProjectId(),
                "transfer-canceled:" + row.getId());
        auditService.record("PROJECT_TRANSFER_CANCELED", AuditService.PROJECT, row.getProjectId(),
                Map.of("transferRequestId", id, "status", PENDING),
                Map.of("transferRequestId", id, "status", CANCELED));
        return toDto(row, project, from, to);
    }

    /** 当前项目待确认的转让申请；仅负责人层级可见，没有则返回 null。 */
    public TransferRequestDto pending(Long projectId) {
        Project project = accessService.requireReadable(projectId);
        if (!accessService.canOwnerLevel(project)) {
            return null;
        }
        ProjectTransferRequest row = findPending(projectId);
        if (row == null) {
            return null;
        }
        return toDto(row, project, userService.requireById(row.getFromUserId()),
                userService.requireById(row.getToUserId()));
    }

    private ProjectTransferRequest findPending(Long projectId) {
        return transferMapper.selectOne(new LambdaQueryWrapper<ProjectTransferRequest>()
                .eq(ProjectTransferRequest::getProjectId, projectId)
                .eq(ProjectTransferRequest::getStatus, PENDING));
    }

    private ProjectTransferRequest requirePending(Long id) {
        ProjectTransferRequest row = transferMapper.selectById(id);
        if (row == null) {
            throw BizException.notFound("转让申请不存在");
        }
        if (!PENDING.equals(row.getStatus())) {
            throw BizException.badRequest("转让申请已处理");
        }
        return row;
    }

    private void resolve(ProjectTransferRequest row, String status) {
        row.setStatus(status);
        row.setResolvedAt(OffsetDateTime.now(clock));
        transferMapper.updateById(row);
    }

    private TransferRequestDto toDto(ProjectTransferRequest row, Project project,
                                     User from, User to) {
        return new TransferRequestDto(row.getId(), row.getProjectId(), projectName(project),
                new UserRef(from.getId(), from.getDisplayName()),
                new UserRef(to.getId(), to.getDisplayName()),
                row.getStatus(), row.getMessage(), row.getCreatedAt(), row.getResolvedAt());
    }

    private String projectName(Project project) {
        return project == null ? "-" : project.getName();
    }

    private void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        action.run();
                    }
                });
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
