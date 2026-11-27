package com.company.pms.template.dto;

import com.company.pms.common.enums.FieldType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record TemplateFieldRequest(
        @NotBlank(message = "字段键不能为空")
        @Pattern(regexp = "[a-zA-Z][a-zA-Z0-9_]{0,49}", message = "字段键需以字母开头，仅含字母、数字、下划线")
        String fieldKey,

        @NotBlank(message = "字段名称不能为空")
        @Size(max = 100) String label,

        @NotNull(message = "字段类型不能为空") FieldType fieldType,

        Boolean required,

        List<String> options,

        @Size(max = 500) String helpText,

        Integer sortOrder) {
}
