package com.company.pms.audit.dto;

import java.time.OffsetDateTime;
import java.util.Map;
import lombok.Data;

/** 日志查询行：审计记录 + 项目名。 */
@Data
public class LogRow {

    private Long id;
    private String category;
    private String action;
    private Long actorId;
    private String entityType;
    private Long entityId;
    private Long projectId;
    private String projectName;
    private Map<String, Object> beforeValue;
    private Map<String, Object> afterValue;
    private OffsetDateTime createdAt;
}
