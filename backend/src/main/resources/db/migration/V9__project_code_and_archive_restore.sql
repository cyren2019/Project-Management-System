-- 项目编号（面向用户的全局唯一可读标识）与归档前状态。
-- 编号格式：PMS-<创建年份>-<6 位序号>，由 project_code_seq 生成；
-- 历史项目按 id 回填，序列从历史最大 id 之后开始，保证不撞号。
CREATE SEQUENCE project_code_seq;

ALTER TABLE projects ADD COLUMN code VARCHAR(32);
ALTER TABLE projects ADD COLUMN archived_from_status VARCHAR(20);

UPDATE projects
SET code = 'PMS-' || to_char(created_at, 'YYYY') || '-' || lpad(id::text, 6, '0');

SELECT setval('project_code_seq', COALESCE((SELECT MAX(id) FROM projects), 0) + 1, false);

ALTER TABLE projects ALTER COLUMN code SET NOT NULL;
CREATE UNIQUE INDEX uk_projects_code ON projects (code);

-- 归档前状态：恢复时回到该状态；空值表示历史数据无法确定，恢复时回退到 NOT_STARTED。
ALTER TABLE projects ADD CONSTRAINT ck_projects_archived_from_status
  CHECK (archived_from_status IS NULL OR archived_from_status IN
    ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED', 'TERMINATED'));

-- 活动项目名称查重索引（非唯一：唯一性由服务层按“仅未归档项目”规则保证）。
-- 使用 lower(trim(name))，同时覆盖历史数据中可能存在的首尾空白。
CREATE INDEX idx_projects_active_name
  ON projects (lower(trim(name))) WHERE status <> 'ARCHIVED';

-- 历史项目也可按编号搜索。
UPDATE projects SET search_text = trim(code || ' ' || search_text);

-- 从审计日志尽力回填归档前状态。
UPDATE projects p
SET archived_from_status = sub.previous_status
FROM (
  SELECT DISTINCT ON (entity_id) entity_id,
         before_value->>'status' AS previous_status
  FROM audit_log
  WHERE action = 'PROJECT_ARCHIVED' AND entity_type = 'PROJECT'
  ORDER BY entity_id, created_at DESC
) sub
WHERE p.id = sub.entity_id
  AND p.status = 'ARCHIVED'
  AND sub.previous_status IN ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED', 'TERMINATED');
