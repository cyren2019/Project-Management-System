package com.company.pms.project.dto;

import java.time.LocalDate;

public record ProjectQuery(
        String keyword,
        String typeCode,
        String status,
        LocalDate filterFrom,
        LocalDate filterTo,
        long page,
        long size,
        boolean includeArchived) {
}
