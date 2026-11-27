package com.company.pms.dictionary.dto;

import com.company.pms.common.enums.DictCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DictItemRequest(
        @NotNull(message = "字典分类不能为空") DictCategory category,

        @NotBlank(message = "编码不能为空")
        @Pattern(regexp = "[A-Z0-9_]{1,50}", message = "编码需为大写字母、数字或下划线")
        String code,

        @NotBlank(message = "名称不能为空")
        @Size(max = 100) String label,

        @Size(max = 20) String color,

        Integer sortOrder,

        Boolean enabled) {
}
