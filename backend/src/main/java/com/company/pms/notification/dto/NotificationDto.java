package com.company.pms.notification.dto;

import java.time.OffsetDateTime;

public record NotificationDto(
        Long id,
        String type,
        String title,
        String body,
        Long projectId,
        Long milestoneId,
        Long transferRequestId,
        String linkUrl,
        boolean milestoneDeleted,
        OffsetDateTime readAt,
        OffsetDateTime createdAt) {
}
