package com.company.pms.project.domain;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import com.company.pms.common.JsonbTypeHandler;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Map;
import lombok.Data;

@Data
@TableName(value = "projects", autoResultMap = true)
public class Project {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;

    private String typeCode;
    private String status;
    private String visibility;
    private Long ownerId;
    private LocalDate startDate;
    private LocalDate plannedEndDate;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate actualEndDate;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long templateId;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private Map<String, Object> customValues;

    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Integer progress;

    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Integer milestoneTotal;

    @TableField(updateStrategy = FieldStrategy.NEVER)
    private Integer milestoneDone;

    private String searchText;
    private Long createdBy;

    @Version
    private Integer version;

    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
