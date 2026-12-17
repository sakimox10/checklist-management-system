-- Reviewed: MySQL has no "ADD COLUMN IF NOT EXISTS" (that is MariaDB syntax), so run this ONCE on an
-- existing database that does not have these columns yet. Not needed with review/database/schema.sql.
USE checklist_mgmt;

ALTER TABLE projects
  ADD COLUMN previous_status VARCHAR(30) NULL AFTER is_archived,
  ADD COLUMN archived_at DATETIME NULL AFTER previous_status,
  ADD COLUMN archived_by BIGINT NULL AFTER archived_at,
  ADD CONSTRAINT fk_projects_archived_by FOREIGN KEY (archived_by) REFERENCES users(id) ON DELETE SET NULL;

UPDATE projects SET previous_status = status WHERE is_archived = 1 AND previous_status IS NULL;
