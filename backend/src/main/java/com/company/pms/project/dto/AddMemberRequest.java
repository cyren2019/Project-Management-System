package com.company.pms.project.dto;

import com.company.pms.common.enums.ProjectRole;
import jakarta.validation.constraints.NotNull;

public record AddMemberRequest(
        @NotNull(message = "用户不能为空") Long userId,
        @NotNull(message = "项目角色不能为空") ProjectRole projectRole) {
}
