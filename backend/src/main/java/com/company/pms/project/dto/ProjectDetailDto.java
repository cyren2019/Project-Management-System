package com.company.pms.project.dto;

import com.company.pms.common.dto.DictRef;
import com.company.pms.common.dto.UserRef;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

public record ProjectDetailDto(
        Long id,
        String code,
        String name,
        String description,
        DictRef type,
        String status,
        String visibility,
        UserRef owner,
        List<MemberDto> members,
        LocalDate startDate,
        LocalDate plannedEndDate,
        LocalDate actualEndDate,
        Long templateId,
        String templateName,
        Map<String, Object> customValues,
        ProjectFolderDto folder,
        java.util.List<String> tags,
        Integer progress,
        Integer milestoneTotal,
        Integer milestoneDone,
        boolean overdue,
        UserRef createdBy,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        Integer version,
        ProjectPermissions permissions) {
}
