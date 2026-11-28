package com.company.pms.project.dto;

import com.company.pms.common.enums.ProjectStatus;
import com.company.pms.common.enums.ProjectVisibility;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record UpdateProjectRequest(
        @NotBlank(message = "项目名称不能为空")
        @Size(max = 100, message = "项目名称不能超过 100 字")
        String name,

        @Size(max = 5000, message = "项目描述不能超过 5000 字")
        String description,

        @NotBlank(message = "项目类型不能为空") String typeCode,

        ProjectVisibility visibility,

        ProjectStatus status,

        @NotNull(message = "开始日期不能为空") LocalDate startDate,

        @NotNull(message = "预计结束日期不能为空") LocalDate plannedEndDate,

        Long templateId,

        @Size(max = 60, message = "目录名称不能超过 60 字") String folderName,

        List<String> tags,

        Map<String, Object> customValues,

        @NotNull(message = "版本号不能为空") Integer version) {
}
