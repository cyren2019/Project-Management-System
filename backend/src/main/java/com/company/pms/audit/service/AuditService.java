package com.company.pms.audit.service;

import com.company.pms.audit.domain.AuditLog;
import com.company.pms.audit.mapper.AuditLogMapper;
import com.company.pms.common.RequestIdFilter;
import com.company.pms.common.enums.LogCategory;
import com.company.pms.security.SecurityUtils;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 写入审计/日志。写入失败只记录日志，不抛出——业务操作不该因为留痕失败而失败。
 * 用独立事务，避免审计异常把调用方的业务事务标记为回滚。
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    public static final String PROJECT = "PROJECT";
    public static final String MILESTONE = "MILESTONE";
    public static final String SUBPROJECT = "SUBPROJECT";
    public static final String MEMBER = "MEMBER";
    public static final String ATTACHMENT = "ATTACHMENT";
    public static final String USER = "USER";
    public static final String DICTIONARY = "DICTIONARY";
    public static final String TEMPLATE = "TEMPLATE";
    public static final String SETTING = "SETTING";
    public static final String SYSTEM_ENTITY = "SYSTEM";

    /** 既有业务动作里属于「权限」的集合，其余业务动作归入「项目」。 */
    private static final Set<String> PERMISSION_ACTIONS = Set.of(
            "MEMBER_ADDED", "MEMBER_ROLE_CHANGED", "MEMBER_REMOVED", "PROJECT_OWNER_CHANGED",
            "PROJECT_TRANSFER_REQUESTED", "PROJECT_TRANSFER_ACCEPTED",
            "PROJECT_TRANSFER_REJECTED", "PROJECT_TRANSFER_CANCELED");

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditLogMapper auditLogMapper;

    /** 业务事件：根据动作自动归类为 PROJECT / PERMISSION。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String action, String entityType, Long entityId,
                       Map<String, Object> before, Map<String, Object> after) {
        String category = PERMISSION_ACTIONS.contains(action)
                ? LogCategory.PERMISSION.name()
                : LogCategory.PROJECT.name();
        write(category, action, entityType, entityId, before, after);
    }

    /** 系统/故障/告警/通知等需要显式指定分类的日志。 */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String category, String action, String entityType, Long entityId,
                       Map<String, Object> before, Map<String, Object> after) {
        write(category, action, entityType, entityId, before, after);
    }

    private void write(String category, String action, String entityType, Long entityId,
                       Map<String, Object> before, Map<String, Object> after) {
        try {
            AuditLog row = new AuditLog();
            row.setActorId(currentActorOrNull());
            row.setCategory(category);
            row.setAction(action);
            row.setEntityType(entityType);
            row.setEntityId(entityId);
            row.setProjectId(resolveProjectId(entityType, entityId, before, after));
            row.setBeforeValue(before);
            row.setAfterValue(after);
            row.setRequestId(MDC.get(RequestIdFilter.REQUEST_ID));
            auditLogMapper.insert(row);
        } catch (RuntimeException ex) {
            log.warn("审计写入失败 action={} entity={}:{}", action, entityType, entityId, ex);
        }
    }

    /** 定时任务/登录失败等场景没有登录态，操作者记为 null。 */
    private Long currentActorOrNull() {
        try {
            return SecurityUtils.currentUserId();
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** 项目事件直接用 entityId；其余事件从 before/after 快照里的 projectId 归集。 */
    private Long resolveProjectId(String entityType, Long entityId,
                                  Map<String, Object> before, Map<String, Object> after) {
        if (PROJECT.equals(entityType)) {
            return entityId;
        }
        Object fromBefore = before == null ? null : before.get("projectId");
        Object fromAfter = after == null ? null : after.get("projectId");
        Object value = fromBefore != null ? fromBefore : fromAfter;
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }
}
