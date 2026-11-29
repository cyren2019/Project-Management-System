-- 审计日志按项目归集：项目属性抽屉与统计看板据此展示负责人/权限/转让记录。
ALTER TABLE audit_log ADD COLUMN project_id BIGINT;
CREATE INDEX idx_audit_log_project ON audit_log (project_id, created_at DESC);

-- 回填：PROJECT 类记录 entity_id 即项目 id；成员/子项目记录的项目 id 存在 JSON 快照里。
UPDATE audit_log SET project_id = entity_id WHERE entity_type = 'PROJECT';

UPDATE audit_log SET project_id = (before_value->>'projectId')::bigint
  WHERE entity_type IN ('MEMBER', 'SUBPROJECT')
    AND project_id IS NULL
    AND before_value->>'projectId' IS NOT NULL;

UPDATE audit_log SET project_id = (after_value->>'projectId')::bigint
  WHERE entity_type IN ('MEMBER', 'SUBPROJECT')
    AND project_id IS NULL
    AND after_value->>'projectId' IS NOT NULL;

-- 项目留言
CREATE TABLE project_comments (
  id         BIGSERIAL PRIMARY KEY,
  project_id BIGINT       NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  user_id    BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  content    TEXT         NOT NULL CHECK (char_length(content) BETWEEN 1 AND 2000),
  created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_project_comments_project ON project_comments (project_id, created_at DESC);

CREATE TRIGGER trg_project_comments_updated BEFORE UPDATE ON project_comments
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();
