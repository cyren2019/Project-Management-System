package com.company.pms.project.dto;

import com.company.pms.common.dto.DictRef;
import com.company.pms.common.dto.UserRef;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record ProjectListItemDto(
        Long id,
        String code,
        String name,
        String description,
        DictRef type,
        String status,
        String visibility,
        UserRef owner,
        String memberRole,
        LocalDate startDate,
        LocalDate plannedEndDate,
        LocalDate actualEndDate,
        Integer progress,
        Integer milestoneTotal,
        Integer milestoneDone,
        boolean overdue,
        ProjectFolderDto folder,
        List<String> tags,
        Integer version,
        boolean canArchive,
        OffsetDateTime createdAt) {
}
