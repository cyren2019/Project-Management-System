package com.company.pms.subproject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record UpdateSubProjectRequest(
        @NotBlank(message = "子项目名称不能为空")
        @Size(max = 100, message = "子项目名称不能超过 100 字")
        String name,

        @NotNull(message = "开始日期不能为空") LocalDate startDate,

        @NotNull(message = "结束日期不能为空") LocalDate endDate,

        @NotNull(message = "版本号不能为空") Integer version) {
}
