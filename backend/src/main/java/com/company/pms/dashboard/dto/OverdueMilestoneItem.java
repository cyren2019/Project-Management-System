package com.company.pms.dashboard.dto;

import java.time.LocalDate;

public record OverdueMilestoneItem(
        Long id,
        String name,
        Long projectId,
        String projectName,
        LocalDate plannedDate,
        Integer importance,
        String ownerName) {
}
