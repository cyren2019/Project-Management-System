package com.company.pms.project.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.OffsetDateTime;
import lombok.Data;

/** 项目目录：一级分组，项目可选归属其中一个。 */
@Data
@TableName("project_folders")
public class ProjectFolder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;
    private Integer sortOrder;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
