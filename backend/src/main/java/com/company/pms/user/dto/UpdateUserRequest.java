package com.company.pms.user.dto;

import com.company.pms.common.enums.GlobalRole;
import com.company.pms.common.enums.UserStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateUserRequest(
        @NotBlank(message = "姓名不能为空")
        @Size(max = 100, message = "姓名不能超过 100 字")
        String displayName,

        @Email(message = "邮箱格式不正确")
        @Size(max = 200)
        String email,

        @Size(max = 50)
        String phone,

        GlobalRole globalRole,

        UserStatus status,

        /** 修改自己的全局角色/状态时必须提供当前账号密码。 */
        String currentPassword) {
}
