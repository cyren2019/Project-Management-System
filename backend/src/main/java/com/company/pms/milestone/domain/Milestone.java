package com.company.pms.milestone.domain;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Data;

@Data
@TableName("milestones")
public class Milestone {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long projectId;
    private String name;
    private String typeCode;
    private LocalDate plannedDate;
    private Integer importance;
    private String status;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate completedDate;

    private Long ownerId;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String achievements;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String recentWork;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String nextPlan;
    private Long createdBy;

    @Version
    private Integer version;

    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    /** 软删除时间；非空表示已进回收站，所有查询都应排除。 */
    private OffsetDateTime deletedAt;
}
