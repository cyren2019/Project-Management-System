package com.company.pms.dashboard.dto;

import com.company.pms.common.dto.UserRef;
import java.time.OffsetDateTime;

public record DashboardActivityDto(
        Long id,
        Long projectId,
        String projectName,
        String action,
        UserRef actor,
        String summary,
        OffsetDateTime createdAt) {
}
