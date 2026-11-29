package com.company.pms.timeline.dto;

import com.company.pms.common.dto.DictRef;
import com.company.pms.common.dto.UserRef;
import java.time.LocalDate;

public record TimelineProjectDto(
        Long id,
        String name,
        DictRef type,
        String status,
        String visibility,
        UserRef owner,
        LocalDate startDate,
        LocalDate plannedEndDate,
        LocalDate actualEndDate,
        Integer progress,
        boolean overdue,
        boolean canManage) {
}
