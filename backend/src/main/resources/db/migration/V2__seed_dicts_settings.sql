-- Dictionary seed data. The bootstrap SYS_ADMIN account is created at first startup
-- from BOOTSTRAP_ADMIN_* environment variables (see BootstrapAdminRunner).
INSERT INTO dict_items (category, code, label, color, sort_order, enabled) VALUES
  ('PROJECT_TYPE', 'AI',       '人工智能揭榜挂帅项目', '#d946ef', 10, TRUE),
  ('PROJECT_TYPE', 'RESEARCH', '科研项目',             '#3b82f6', 20, TRUE),
  ('PROJECT_TYPE', 'DIGITAL',  '数字化建设',           '#10b981', 30, TRUE),
  ('PROJECT_TYPE', 'OTHER',    '其他',                 '#6b7280', 90, TRUE),
  ('MILESTONE_TYPE', 'REPORT',   '汇报', '#d946ef', 10, TRUE),
  ('MILESTONE_TYPE', 'REVIEW',   '评审', '#3b82f6', 20, TRUE),
  ('MILESTONE_TYPE', 'DELIVERY', '交付', '#10b981', 30, TRUE),
  ('MILESTONE_TYPE', 'OTHER',    '其他', '#6b7280', 90, TRUE)
ON CONFLICT (category, code) DO NOTHING;

INSERT INTO app_settings (key, value) VALUES
  ('allow_user_create_project', '{"value": true}'::jsonb),
  ('reminder_days', '{"value": 3}'::jsonb)
ON CONFLICT (key) DO NOTHING;
