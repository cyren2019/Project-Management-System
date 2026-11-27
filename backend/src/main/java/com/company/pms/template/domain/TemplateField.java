package com.company.pms.template.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.company.pms.common.StringListJsonbTypeHandler;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.Data;

@Data
@TableName(value = "template_fields", autoResultMap = true)
public class TemplateField {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long templateId;
    private String fieldKey;
    private String label;
    private String fieldType;
    private Boolean required;

    @TableField(typeHandler = StringListJsonbTypeHandler.class)
    private List<String> options;

    private String helpText;
    private Integer sortOrder;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
