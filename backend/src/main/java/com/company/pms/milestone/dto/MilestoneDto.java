package com.company.pms.milestone.dto;

import com.company.pms.common.dto.DictRef;
import com.company.pms.common.dto.UserRef;
import java.time.LocalDate;

public record MilestoneDto(
        Long id,
        Long projectId,
        String name,
        DictRef type,
        LocalDate plannedDate,
        Integer importance,
        String status,
        LocalDate completedDate,
        UserRef owner,
        boolean overdue,
        Integer version) {
}
