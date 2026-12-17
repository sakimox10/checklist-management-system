USE checklist_mgmt;

ALTER TABLE projects
  ADD COLUMN IF NOT EXISTS previous_status VARCHAR(30) NULL AFTER is_archived,
  ADD COLUMN IF NOT EXISTS archived_at DATETIME NULL AFTER previous_status,
  ADD COLUMN IF NOT EXISTS archived_by BIGINT NULL AFTER archived_at;

-- add FK if missing (best-effort: ignore error if exists when run manually)
-- ALTER TABLE projects ADD CONSTRAINT fk_projects_archived_by FOREIGN KEY (archived_by) REFERENCES users(id) ON DELETE SET NULL;

UPDATE projects SET previous_status = status WHERE is_archived = 1 AND previous_status IS NULL;
