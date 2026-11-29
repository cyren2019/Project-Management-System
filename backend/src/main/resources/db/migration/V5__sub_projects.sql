-- 子项目：挂在项目下、带起止时间的轻量工作包。
-- 不参与项目进度、成员与统计，只用于时间轴排期展示。
CREATE TABLE sub_projects (
  id         BIGSERIAL PRIMARY KEY,
  project_id BIGINT       NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  name       VARCHAR(100) NOT NULL,
  start_date DATE         NOT NULL,
  end_date   DATE         NOT NULL,
  created_by BIGINT REFERENCES users(id),
  version    INT          NOT NULL DEFAULT 0,
  created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
  CONSTRAINT ck_sub_projects_dates CHECK (end_date >= start_date)
);

CREATE INDEX idx_sub_projects_project ON sub_projects (project_id, start_date);

CREATE TRIGGER trg_sub_projects_updated BEFORE UPDATE ON sub_projects
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();
