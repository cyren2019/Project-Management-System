package com.company.pms.dashboard.dto;

import java.time.OffsetDateTime;
import java.util.Map;
import lombok.Data;

/** 看板日志查询行：审计记录 + 项目名（用于可见性过滤与展示）。 */
@Data
public class DashboardActivityRow {

    private Long id;
    private Long projectId;
    private String projectName;
    private Long actorId;
    private String action;
    private Long entityId;
    private Map<String, Object> beforeValue;
    private Map<String, Object> afterValue;
    private OffsetDateTime createdAt;
}
