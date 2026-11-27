package com.company.pms.user.dto;

import com.company.pms.common.enums.GlobalRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank(message = "用户名不能为空")
        @Pattern(regexp = "[a-zA-Z0-9._-]{3,50}", message = "用户名需为 3-50 位字母、数字、点、下划线或短横线")
        String username,

        @NotBlank(message = "初始密码不能为空")
        @Size(min = 8, max = 72, message = "密码长度需为 8-72 位")
        String password,

        @NotBlank(message = "姓名不能为空")
        @Size(max = 100, message = "姓名不能超过 100 字")
        String displayName,

        @Email(message = "邮箱格式不正确")
        @Size(max = 200)
        String email,

        @Size(max = 50)
        String phone,

        @NotNull(message = "全局角色不能为空")
        GlobalRole globalRole) {
}
