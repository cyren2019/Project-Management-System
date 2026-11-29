package com.company.pms.project.dto;

import com.company.pms.common.dto.UserRef;
import java.time.OffsetDateTime;

public record TransferRequestDto(
        Long id,
        Long projectId,
        String projectName,
        UserRef fromUser,
        UserRef toUser,
        String status,
        String message,
        OffsetDateTime createdAt,
        OffsetDateTime resolvedAt) {
}
