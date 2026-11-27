-- DT Project Management System V1 schema
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE OR REPLACE FUNCTION set_updated_at() RETURNS trigger AS $$
BEGIN
  NEW.updated_at = now();
  RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- ---------------------------------------------------------------- users
CREATE TABLE users (
  id                   BIGSERIAL PRIMARY KEY,
  username             VARCHAR(50)  NOT NULL UNIQUE,
  password_hash        VARCHAR(100) NOT NULL,
  display_name         VARCHAR(100) NOT NULL,
  email                VARCHAR(200),
  phone                VARCHAR(50),
  global_role          VARCHAR(20)  NOT NULL DEFAULT 'USER'
                         CHECK (global_role IN ('SYS_ADMIN', 'PROJECT_ADMIN', 'USER')),
  status               VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                         CHECK (status IN ('ACTIVE', 'DISABLED')),
  must_change_password BOOLEAN      NOT NULL DEFAULT FALSE,
  last_login_at        TIMESTAMPTZ,
  created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_users_updated BEFORE UPDATE ON users
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ----------------------------------------------------------- dict_items
CREATE TABLE dict_items (
  id          BIGSERIAL PRIMARY KEY,
  category    VARCHAR(30)  NOT NULL
                CHECK (category IN ('PROJECT_TYPE', 'MILESTONE_TYPE')),
  code        VARCHAR(50)  NOT NULL,
  label       VARCHAR(100) NOT NULL,
  color       VARCHAR(20),
  sort_order  INT          NOT NULL DEFAULT 0,
  enabled     BOOLEAN      NOT NULL DEFAULT TRUE,
  created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
  CONSTRAINT uk_dict_items_category_code UNIQUE (category, code)
);
CREATE TRIGGER trg_dict_items_updated BEFORE UPDATE ON dict_items
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ---------------------------------------------------------- app_settings
CREATE TABLE app_settings (
  key         VARCHAR(100) PRIMARY KEY,
  value       JSONB        NOT NULL,
  updated_by  BIGINT REFERENCES users(id),
  created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_app_settings_updated BEFORE UPDATE ON app_settings
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ------------------------------------------------------------- templates
CREATE TABLE templates (
  id                 BIGSERIAL PRIMARY KEY,
  name               VARCHAR(100) NOT NULL,
  version            INT          NOT NULL DEFAULT 1,
  status             VARCHAR(20)  NOT NULL DEFAULT 'DRAFT'
                       CHECK (status IN ('DRAFT', 'PUBLISHED')),
  source_template_id BIGINT REFERENCES templates(id),
  published_at       TIMESTAMPTZ,
  created_by         BIGINT REFERENCES users(id),
  created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE TRIGGER trg_templates_updated BEFORE UPDATE ON templates
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE template_fields (
  id          BIGSERIAL PRIMARY KEY,
  template_id BIGINT       NOT NULL REFERENCES templates(id) ON DELETE CASCADE,
  field_key   VARCHAR(50)  NOT NULL,
  label       VARCHAR(100) NOT NULL,
  field_type  VARCHAR(20)  NOT NULL
                CHECK (field_type IN ('TEXT', 'TEXTAREA', 'NUMBER', 'DATE', 'SELECT', 'MULTI_SELECT', 'USER')),
  required    BOOLEAN      NOT NULL DEFAULT FALSE,
  options     JSONB        NOT NULL DEFAULT '[]'::jsonb,
  help_text   VARCHAR(500),
  sort_order  INT          NOT NULL DEFAULT 0,
  created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
  CONSTRAINT uk_template_fields_key UNIQUE (template_id, field_key)
);
CREATE INDEX idx_template_fields_template ON template_fields (template_id);
CREATE TRIGGER trg_template_fields_updated BEFORE UPDATE ON template_fields
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- -------------------------------------------------------------- projects
CREATE TABLE projects (
  id                BIGSERIAL PRIMARY KEY,
  name              VARCHAR(100) NOT NULL,
  description       TEXT,
  type_code         VARCHAR(50)  NOT NULL,
  status            VARCHAR(20)  NOT NULL DEFAULT 'NOT_STARTED'
                      CHECK (status IN ('NOT_STARTED', 'IN_PROGRESS', 'COMPLETED', 'TERMINATED', 'ARCHIVED')),
  visibility        VARCHAR(20)  NOT NULL DEFAULT 'PUBLIC'
                      CHECK (visibility IN ('PUBLIC', 'PRIVATE')),
  owner_id          BIGINT       NOT NULL REFERENCES users(id),
  start_date        DATE         NOT NULL,
  planned_end_date  DATE         NOT NULL,
  actual_end_date   DATE,
  template_id       BIGINT REFERENCES templates(id),
  custom_values     JSONB        NOT NULL DEFAULT '{}'::jsonb,
  progress          SMALLINT     NOT NULL DEFAULT 0,
  milestone_total   INT          NOT NULL DEFAULT 0,
  milestone_done    INT          NOT NULL DEFAULT 0,
  search_text       TEXT         NOT NULL DEFAULT '',
  created_by        BIGINT REFERENCES users(id),
  version           INT          NOT NULL DEFAULT 0,
  created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
  CONSTRAINT ck_projects_dates CHECK (planned_end_date >= start_date)
);
CREATE INDEX idx_projects_status       ON projects (status);
CREATE INDEX idx_projects_type_code    ON projects (type_code);
CREATE INDEX idx_projects_owner        ON projects (owner_id);
CREATE INDEX idx_projects_dates        ON projects (start_date, planned_end_date);
CREATE INDEX idx_projects_visibility   ON projects (visibility);
CREATE INDEX idx_projects_search_trgm  ON projects USING gin (search_text gin_trgm_ops);
CREATE TRIGGER trg_projects_updated BEFORE UPDATE ON projects
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ------------------------------------------------------- project_members
CREATE TABLE project_members (
  id           BIGSERIAL PRIMARY KEY,
  project_id   BIGINT      NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  user_id      BIGINT      NOT NULL REFERENCES users(id),
  project_role VARCHAR(20) NOT NULL DEFAULT 'MEMBER'
                 CHECK (project_role IN ('OWNER', 'MANAGER', 'MEMBER', 'VIEWER')),
  joined_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT uk_project_members UNIQUE (project_id, user_id)
);
CREATE INDEX idx_project_members_user ON project_members (user_id);
CREATE TRIGGER trg_project_members_updated BEFORE UPDATE ON project_members
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ------------------------------------------------------------ milestones
CREATE TABLE milestones (
  id             BIGSERIAL PRIMARY KEY,
  project_id     BIGINT       NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
  name           VARCHAR(100) NOT NULL,
  type_code      VARCHAR(50)  NOT NULL,
  planned_date   DATE         NOT NULL,
  importance     SMALLINT     NOT NULL DEFAULT 3 CHECK (importance BETWEEN 1 AND 5),
  status         VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                   CHECK (status IN ('PENDING', 'DONE', 'CANCELED')),
  completed_date DATE,
  owner_id       BIGINT REFERENCES users(id),
  achievements   TEXT,
  recent_work    TEXT,
  next_plan      TEXT,
  created_by     BIGINT REFERENCES users(id),
  version        INT          NOT NULL DEFAULT 0,
  created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_milestones_project_date ON milestones (project_id, planned_date);
CREATE INDEX idx_milestones_status_date  ON milestones (status, planned_date);
CREATE INDEX idx_milestones_owner        ON milestones (owner_id);
CREATE TRIGGER trg_milestones_updated BEFORE UPDATE ON milestones
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ----------------------------------------------------------- attachments
CREATE TABLE attachments (
  id            BIGSERIAL PRIMARY KEY,
  milestone_id  BIGINT       NOT NULL REFERENCES milestones(id) ON DELETE CASCADE,
  file_name     VARCHAR(255) NOT NULL,
  object_key    VARCHAR(500) NOT NULL,
  content_type  VARCHAR(150) NOT NULL,
  size_bytes    BIGINT       NOT NULL,
  sha256        VARCHAR(64)  NOT NULL,
  uploaded_by   BIGINT REFERENCES users(id),
  created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_attachments_milestone ON attachments (milestone_id);
CREATE TRIGGER trg_attachments_updated BEFORE UPDATE ON attachments
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- --------------------------------------------------------- notifications
CREATE TABLE notifications (
  id           BIGSERIAL PRIMARY KEY,
  user_id      BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  type         VARCHAR(40)  NOT NULL
                 CHECK (type IN ('PROJECT_MEMBER_ADDED', 'MILESTONE_ASSIGNED', 'MILESTONE_DUE_SOON', 'MILESTONE_OVERDUE')),
  title        VARCHAR(200) NOT NULL,
  body         TEXT,
  project_id   BIGINT REFERENCES projects(id) ON DELETE SET NULL,
  -- No FK on purpose: when a milestone is physically deleted the notification
  -- keeps the original id so the UI can show "节点已删除" and block navigation.
  milestone_id BIGINT,
  link_url     VARCHAR(300),
  dedupe_key   VARCHAR(200) UNIQUE,
  read_at      TIMESTAMPTZ,
  created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
  updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_notifications_user ON notifications (user_id, read_at, created_at DESC);
CREATE TRIGGER trg_notifications_updated BEFORE UPDATE ON notifications
  FOR EACH ROW EXECUTE FUNCTION set_updated_at();
