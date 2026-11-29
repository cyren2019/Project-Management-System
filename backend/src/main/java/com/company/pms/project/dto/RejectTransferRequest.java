package com.company.pms.project.dto;

import jakarta.validation.constraints.Size;

public record RejectTransferRequest(
        @Size(max = 500, message = "说明不能超过 500 字") String reason) {
}
