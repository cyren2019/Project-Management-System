-- 审计日志：谁在什么时候对什么做了什么
CREATE TABLE audit_log (
  id           BIGSERIAL PRIMARY KEY,
  actor_id     BIGINT REFERENCES users(id) ON DELETE SET NULL,
  action       VARCHAR(64)  NOT NULL,
  entity_type  VARCHAR(32)  NOT NULL,
  entity_id    BIGINT       NOT NULL,
  before_value JSONB,
  after_value  JSONB,
  request_id   VARCHAR(64),
  created_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_log_entity  ON audit_log (entity_type, entity_id, created_at DESC);
CREATE INDEX idx_audit_log_actor   ON audit_log (actor_id, created_at DESC);
CREATE INDEX idx_audit_log_created ON audit_log (created_at DESC);

-- 软删除：节点与附件删除后保留数据与文件对象，可恢复
ALTER TABLE milestones  ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE attachments ADD COLUMN deleted_at TIMESTAMPTZ;

-- 存活行的部分索引，热路径只扫未删除数据
CREATE INDEX idx_milestones_alive  ON milestones (project_id, planned_date) WHERE deleted_at IS NULL;
CREATE INDEX idx_attachments_alive ON attachments (milestone_id) WHERE deleted_at IS NULL;
