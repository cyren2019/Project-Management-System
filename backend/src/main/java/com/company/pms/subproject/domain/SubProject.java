package com.company.pms.subproject.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Data;

/** 项目下的子项目：只有名称与起止时间，用于时间轴排期。 */
@Data
@TableName("sub_projects")
public class SubProject {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long projectId;
    private String name;
    private LocalDate startDate;
    private LocalDate endDate;
    private Long createdBy;

    @Version
    private Integer version;

    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
