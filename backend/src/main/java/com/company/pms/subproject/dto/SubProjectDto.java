package com.company.pms.subproject.dto;

import java.time.LocalDate;

public record SubProjectDto(
        Long id,
        Long projectId,
        String name,
        LocalDate startDate,
        LocalDate endDate,
        Integer version) {
}
