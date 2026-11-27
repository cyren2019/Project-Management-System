package com.company.pms.milestone.dto;

import com.company.pms.attachment.dto.AttachmentDto;
import com.company.pms.common.dto.DictRef;
import com.company.pms.common.dto.UserRef;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record MilestoneDetailDto(
        Long id,
        String name,
        DictRef type,
        LocalDate plannedDate,
        Integer importance,
        String status,
        LocalDate completedDate,
        UserRef owner,
        boolean overdue,
        MilestoneProjectRef project,
        String achievements,
        String recentWork,
        String nextPlan,
        List<AttachmentDto> attachments,
        UserRef createdBy,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        Integer version,
        MilestonePermissions permissions) {
}
