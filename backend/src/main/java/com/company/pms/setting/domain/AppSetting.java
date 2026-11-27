package com.company.pms.setting.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.company.pms.common.JsonbTypeHandler;
import java.time.OffsetDateTime;
import java.util.Map;
import lombok.Data;

@Data
@TableName(value = "app_settings", autoResultMap = true)
public class AppSetting {

    @TableId(value = "key", type = IdType.INPUT)
    private String key;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private Map<String, Object> value;

    private Long updatedBy;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
