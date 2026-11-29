package com.company.pms.timeline.dto;

import java.time.LocalDate;

public record TimelineSubProjectDto(
        Long id,
        String name,
        LocalDate startDate,
        LocalDate endDate,
        Integer version) {
}
