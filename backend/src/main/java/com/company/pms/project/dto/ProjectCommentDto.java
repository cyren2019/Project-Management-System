package com.company.pms.project.dto;

import com.company.pms.common.dto.UserRef;
import java.time.OffsetDateTime;

public record ProjectCommentDto(
        Long id,
        UserRef user,
        String content,
        OffsetDateTime createdAt) {
}
