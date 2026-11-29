-- 项目转让申请：负责人发起，目标用户确认后才正式转移。
CREATE TABLE project_transfer_requests (
  id            BIGSERIAL PRIMARY KEY,
  project_id    BIGINT      NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  from_user_id  BIGINT      NOT NULL REFERENCES users(id),
  to_user_id    BIGINT      NOT NULL REFERENCES users(id),
  status        VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                  CHECK (status IN ('PENDING', 'ACCEPTED', 'REJECTED', 'CANCELED')),
  message       TEXT,
  resolved_at   TIMESTAMPTZ,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT ck_transfer_distinct CHECK (from_user_id <> to_user_id)
);

-- 同一项目同时只允许一个待确认申请
CREATE UNIQUE INDEX uk_transfer_pending ON project_transfer_requests (project_id)
  WHERE status = 'PENDING';
CREATE INDEX idx_transfer_to   ON project_transfer_requests (to_user_id, status, created_at DESC);
CREATE INDEX idx_transfer_from ON project_transfer_requests (from_user_id, status, created_at DESC);

CREATE TRIGGER trg_transfer_requests_updated BEFORE UPDATE ON project_transfer_requests
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- 通知携带转让申请 id，供通知页直接同意/拒绝；同时扩展类型约束。
ALTER TABLE notifications ADD COLUMN transfer_request_id BIGINT;

ALTER TABLE notifications DROP CONSTRAINT notifications_type_check;
ALTER TABLE notifications ADD CONSTRAINT notifications_type_check CHECK (type IN (
  'PROJECT_MEMBER_ADDED',
  'MILESTONE_ASSIGNED',
  'MILESTONE_DUE_SOON',
  'MILESTONE_OVERDUE',
  'PROJECT_TRANSFER_REQUESTED',
  'PROJECT_TRANSFER_ACCEPTED',
  'PROJECT_TRANSFER_REJECTED',
  'PROJECT_TRANSFER_CANCELED'
));
