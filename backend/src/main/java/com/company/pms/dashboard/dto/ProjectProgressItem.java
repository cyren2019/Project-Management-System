package com.company.pms.dashboard.dto;

import java.time.LocalDate;

public record ProjectProgressItem(
        Long id,
        String name,
        String status,
        Integer progress,
        LocalDate plannedEndDate,
        String ownerName) {
}
