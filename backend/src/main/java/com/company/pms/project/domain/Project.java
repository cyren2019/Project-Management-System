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

    /** 面向用户的全局唯一可读编号，如 PMS-2026-000123；创建后不可修改。 */
    private String code;

    private String name;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;

    private String typeCode;
    private String status;

    /** 归档前的状态；恢复时回到该状态，未归档时为 null。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String archivedFromStatus;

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

    /** 所属目录；为空表示未分组。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long folderId;

    /** 自由输入的标签，以 JSON 数组文本存放；读写统一走 ProjectService 的序列化。 */
    private String tags;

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
