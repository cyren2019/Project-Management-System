package com.company.pms.project.dto;

import jakarta.validation.constraints.NotNull;

public record TransferOwnerRequest(
        @NotNull(message = "新负责人不能为空") Long newOwnerId,
        Integer version) {
}
