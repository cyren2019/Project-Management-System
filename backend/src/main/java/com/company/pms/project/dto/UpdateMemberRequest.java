package com.company.pms.project.dto;

import com.company.pms.common.enums.ProjectRole;
import jakarta.validation.constraints.NotNull;

public record UpdateMemberRequest(
        @NotNull(message = "项目角色不能为空") ProjectRole projectRole,

        /** 修改自己的项目角色时必须提供当前账号密码。 */
        String currentPassword) {
}
