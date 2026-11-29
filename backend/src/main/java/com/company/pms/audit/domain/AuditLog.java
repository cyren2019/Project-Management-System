package com.company.pms.audit.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.company.pms.common.JsonbTypeHandler;
import java.time.OffsetDateTime;
import java.util.Map;
import lombok.Data;

/** 一条审计记录：谁、在什么时候、对什么、做了什么、前后值是什么。 */
@Data
@TableName(value = "audit_log", autoResultMap = true)
public class AuditLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long actorId;
    /** SYSTEM / FAULT / ALERT / NOTIFICATION / PROJECT / PERMISSION。 */
    private String category;
    private String action;
    private String entityType;
    private Long entityId;

    /** 归集到的项目；项目/成员/子项目事件会被自动填充。 */
    private Long projectId;

    @TableField(value = "before_value", typeHandler = JsonbTypeHandler.class)
    private Map<String, Object> beforeValue;

    @TableField(value = "after_value", typeHandler = JsonbTypeHandler.class)
    private Map<String, Object> afterValue;

    private String requestId;
    private OffsetDateTime createdAt;
}
