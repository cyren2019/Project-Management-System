package com.company.pms.project.dto;

import com.company.pms.common.enums.ProjectStatus;
import jakarta.validation.constraints.NotNull;

public record ProjectStatusRequest(
        @NotNull(message = "项目状态不能为空") ProjectStatus status,
        Integer version) {
}
