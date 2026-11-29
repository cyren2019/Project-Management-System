package com.company.pms.audit.service;

import com.company.pms.audit.domain.AuditLog;
import com.company.pms.audit.mapper.AuditLogMapper;
import com.company.pms.common.RequestIdFilter;
import com.company.pms.security.SecurityUtils;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 写入审计日志。写入失败只记录日志，不抛出——业务操作不该因为留痕失败而失败。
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

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditLogMapper auditLogMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String action, String entityType, Long entityId,
                       Map<String, Object> before, Map<String, Object> after) {
        try {
            AuditLog row = new AuditLog();
            row.setActorId(SecurityUtils.currentUserId());
            row.setAction(action);
            row.setEntityType(entityType);
            row.setEntityId(entityId);
            row.setBeforeValue(before);
            row.setAfterValue(after);
            row.setRequestId(MDC.get(RequestIdFilter.REQUEST_ID));
            auditLogMapper.insert(row);
        } catch (RuntimeException ex) {
            log.warn("审计写入失败 action={} entity={}:{}", action, entityType, entityId, ex);
        }
    }
}
