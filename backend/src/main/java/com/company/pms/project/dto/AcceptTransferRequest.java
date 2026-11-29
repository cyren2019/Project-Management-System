package com.company.pms.project.dto;

import jakarta.validation.constraints.NotBlank;

public record AcceptTransferRequest(
        @NotBlank(message = "请输入当前账号密码") String password) {
}
