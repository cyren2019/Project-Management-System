package com.company.pms.milestone.dto;

import com.company.pms.common.enums.MilestoneStatus;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record MilestoneStatusRequest(
        @NotNull(message = "节点状态不能为空") MilestoneStatus status,
        LocalDate completedDate,
        Integer version) {
}
