package com.company.pms.milestone.dto;

import com.company.pms.common.enums.MilestoneStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record UpdateMilestoneRequest(
        @NotBlank(message = "节点名称不能为空")
        @Size(max = 100, message = "节点名称不能超过 100 字")
        String name,

        @NotBlank(message = "节点类型不能为空") String typeCode,

        @NotNull(message = "计划日期不能为空") LocalDate plannedDate,

        @Min(value = 1, message = "重要性需在 1-5 之间")
        @Max(value = 5, message = "重要性需在 1-5 之间")
        Integer importance,

        Long ownerId,

        MilestoneStatus status,

        LocalDate completedDate,

        @Size(max = 20000) String achievements,

        @Size(max = 20000) String recentWork,

        @Size(max = 20000) String nextPlan,

        @NotNull(message = "版本号不能为空") Integer version) {
}
