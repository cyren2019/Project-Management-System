-- 统一日志分类：系统 / 故障 / 告警 / 通知 / 项目 / 权限。
ALTER TABLE audit_log ADD COLUMN category VARCHAR(20);

ALTER TABLE audit_log ADD CONSTRAINT ck_audit_log_category
  CHECK (category IN ('SYSTEM', 'FAULT', 'ALERT', 'NOTIFICATION', 'PROJECT', 'PERMISSION'));

-- 历史记录：成员/负责人/转让属于权限，其余既有审计属于项目。
UPDATE audit_log SET category = CASE
    WHEN action IN (
      'MEMBER_ADDED', 'MEMBER_ROLE_CHANGED', 'MEMBER_REMOVED', 'PROJECT_OWNER_CHANGED',
      'PROJECT_TRANSFER_REQUESTED', 'PROJECT_TRANSFER_ACCEPTED',
      'PROJECT_TRANSFER_REJECTED', 'PROJECT_TRANSFER_CANCELED'
    ) THEN 'PERMISSION'
    ELSE 'PROJECT'
  END
  WHERE category IS NULL;

CREATE INDEX idx_audit_log_category ON audit_log (category, created_at DESC);
