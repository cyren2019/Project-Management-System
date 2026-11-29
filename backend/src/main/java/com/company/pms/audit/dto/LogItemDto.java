package com.company.pms.audit.dto;

import com.company.pms.common.dto.UserRef;
import java.time.OffsetDateTime;

/** 日志中心的一行。 */
public record LogItemDto(
        Long id,
        String category,
        String level,
        String action,
        UserRef actor,
        Long projectId,
        String projectName,
        String summary,
        OffsetDateTime createdAt) {
}
