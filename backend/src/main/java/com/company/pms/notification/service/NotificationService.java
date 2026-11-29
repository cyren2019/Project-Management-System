package com.company.pms.notification.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.company.pms.audit.service.AuditService;
import com.company.pms.common.PageResult;
import com.company.pms.common.enums.LogCategory;
import com.company.pms.common.enums.NotificationType;
import com.company.pms.milestone.domain.Milestone;
import com.company.pms.milestone.mapper.MilestoneMapper;
import com.company.pms.notification.domain.Notification;
import com.company.pms.notification.dto.NotificationDto;
import com.company.pms.notification.mapper.NotificationMapper;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationMapper notificationMapper;
    private final MilestoneMapper milestoneMapper;
    private final AuditService auditService;
    private final List<NotificationChannel> channels;

    /**
     * Persists a notification and fans it out to channels. Failures are logged and
     * swallowed so the calling project/milestone transaction is never rolled back.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void send(Long userId, NotificationType type, String title, String body,
                     Long projectId, Long milestoneId, String linkUrl, String dedupeKey) {
        send(userId, type, title, body, projectId, milestoneId, null, linkUrl, dedupeKey);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void send(Long userId, NotificationType type, String title, String body,
                     Long projectId, Long milestoneId, Long transferRequestId,
                     String linkUrl, String dedupeKey) {
        try {
            int inserted = notificationMapper.insertIgnore(userId, type.name(), title, body,
                    projectId, milestoneId, transferRequestId, linkUrl, dedupeKey);
            if (inserted == 0) {
                return;
            }
            Notification notification = new Notification();
            notification.setUserId(userId);
            notification.setType(type.name());
            notification.setTitle(title);
            notification.setBody(body);
            notification.setProjectId(projectId);
            notification.setMilestoneId(milestoneId);
            notification.setTransferRequestId(transferRequestId);
            notification.setLinkUrl(linkUrl);
            notification.setDedupeKey(dedupeKey);
            Map<String, Object> logDetail = new LinkedHashMap<>();
            logDetail.put("title", title);
            if (projectId != null) {
                logDetail.put("projectId", projectId);
            }
            if (milestoneId != null) {
                logDetail.put("milestoneId", milestoneId);
            }
            if (transferRequestId != null) {
                logDetail.put("transferRequestId", transferRequestId);
            }
            // 通知日志：只记收件人本人的视图，管理员也看不到他人的通知。
            auditService.record(LogCategory.NOTIFICATION.name(), type.name(),
                    AuditService.USER, userId, null, logDetail);
            for (NotificationChannel channel : channels) {
                try {
                    channel.deliver(notification);
                } catch (Exception ex) {
                    log.warn("Notification channel {} failed: {}", channel.name(), ex.getMessage());
                }
            }
        } catch (Exception ex) {
            log.warn("Failed to create notification for user {} type {}: {}", userId, type, ex.getMessage());
        }
    }

    public PageResult<NotificationDto> list(Long userId, boolean unreadOnly, long page, long size) {
        LambdaQueryWrapper<Notification> query = new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .isNull(unreadOnly, Notification::getReadAt)
                .orderByDesc(Notification::getCreatedAt)
                .orderByDesc(Notification::getId);
        Page<Notification> pager = new Page<>(page, Math.min(size, 100));
        notificationMapper.selectPage(pager, query);
        Set<Long> milestoneIds = pager.getRecords().stream()
                .map(Notification::getMilestoneId).filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        Set<Long> existing = new HashSet<>();
        if (!milestoneIds.isEmpty()) {
            existing.addAll(milestoneMapper.selectBatchIds(milestoneIds).stream()
                    .map(Milestone::getId).toList());
        }
        return PageResult.of(pager, pager.getRecords().stream()
                .map(n -> toDto(n, n.getMilestoneId() != null && !existing.contains(n.getMilestoneId())))
                .toList());
    }

    public long unreadCount(Long userId) {
        Long count = notificationMapper.selectCount(new LambdaQueryWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt));
        return count == null ? 0 : count;
    }

    public void markRead(Long id, Long userId) {
        notificationMapper.update(null, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getId, id)
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt)
                .set(Notification::getReadAt, OffsetDateTime.now()));
    }

    public void markAllRead(Long userId) {
        notificationMapper.update(null, new LambdaUpdateWrapper<Notification>()
                .eq(Notification::getUserId, userId)
                .isNull(Notification::getReadAt)
                .set(Notification::getReadAt, OffsetDateTime.now()));
    }

    private NotificationDto toDto(Notification notification, boolean milestoneDeleted) {
        return new NotificationDto(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getBody(), notification.getProjectId(), notification.getMilestoneId(),
                notification.getTransferRequestId(), notification.getLinkUrl(), milestoneDeleted,
                notification.getReadAt(), notification.getCreatedAt());
    }
}
