package com.company.pms.project.dto;

import java.time.OffsetDateTime;

public record MemberDto(
        Long userId,
        String username,
        String displayName,
        String projectRole,
        OffsetDateTime joinedAt) {
}
