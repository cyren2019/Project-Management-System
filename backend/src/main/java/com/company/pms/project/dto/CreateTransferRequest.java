package com.company.pms.project.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateTransferRequest(
        @NotNull(message = "请选择新的项目负责人") Long toUserId,

        @NotBlank(message = "请输入当前账号密码") String password,

        @Size(max = 500, message = "附言不能超过 500 字") String message) {
}
