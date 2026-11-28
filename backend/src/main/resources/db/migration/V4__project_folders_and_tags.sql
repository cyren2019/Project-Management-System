-- 项目目录（一级分组）与项目标签（自由输入）
CREATE TABLE project_folders (
  id         BIGSERIAL PRIMARY KEY,
  name       VARCHAR(60)  NOT NULL,
  sort_order INTEGER      NOT NULL DEFAULT 0,
  created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- 名称不区分大小写唯一，避免「研发」「研发 」并存
CREATE UNIQUE INDEX uk_project_folders_name ON project_folders (lower(name));

CREATE TRIGGER trg_project_folders_updated BEFORE UPDATE ON project_folders
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

ALTER TABLE projects ADD COLUMN folder_id BIGINT REFERENCES project_folders(id) ON DELETE SET NULL;

-- 标签以 JSON 数组文本存放，由服务层序列化/反序列化
ALTER TABLE projects ADD COLUMN tags TEXT NOT NULL DEFAULT '[]';

CREATE INDEX idx_projects_folder ON projects (folder_id);
