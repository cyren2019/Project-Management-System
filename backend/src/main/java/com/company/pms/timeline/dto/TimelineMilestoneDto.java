package com.company.pms.timeline.dto;

import com.company.pms.common.dto.DictRef;
import com.company.pms.common.dto.UserRef;
import java.time.LocalDate;

public record TimelineMilestoneDto(
        Long id,
        String name,
        DictRef type,
        LocalDate plannedDate,
        Integer importance,
        String status,
        LocalDate completedDate,
        UserRef owner) {
}
