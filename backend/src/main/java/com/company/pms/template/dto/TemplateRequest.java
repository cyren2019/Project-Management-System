package com.company.pms.template.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record TemplateRequest(
        @NotBlank(message = "模板名称不能为空")
        @Size(max = 100) String name,

        @Valid List<TemplateFieldRequest> fields) {
}
