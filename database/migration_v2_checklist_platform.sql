-- =====================================================================
-- Migration v2: checklist platform, audit logs, deactivation history,
-- project membership, documents, email password reset.
--
-- SAFE FOR AN EXISTING DATABASE:
--   * Only CREATE TABLE IF NOT EXISTS for new tables.
--   * No DROP, no DELETE, no change to existing rows except two
--     NULL-only backfills described below.
--   * Can be run more than once.
-- Back up first:  mysqldump -u root -p checklist_mgmt > backup_before_v2.sql
-- Run:            mysql -u root -p < database/migration_v2_checklist_platform.sql
-- =====================================================================
USE checklist_mgmt;

-- ---------------------------------------------------------------------
-- 0. Make sure columns/tables from earlier migrations exist (only adds
--    them when missing; works on MySQL 8, which has no ADD COLUMN IF NOT EXISTS).
-- ---------------------------------------------------------------------
DROP PROCEDURE IF EXISTS cms_add_column_if_missing;
DELIMITER //
CREATE PROCEDURE cms_add_column_if_missing(IN tbl VARCHAR(64), IN col VARCHAR(64), IN ddl VARCHAR(500))
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = tbl AND COLUMN_NAME = col) THEN
    SET @s = CONCAT('ALTER TABLE ', tbl, ' ADD COLUMN ', ddl);
    PREPARE stmt FROM @s; EXECUTE stmt; DEALLOCATE PREPARE stmt;
  END IF;
END //
DELIMITER ;

-- Columns from the original schema and earlier migrations, added only if an older database lacks them.
CALL cms_add_column_if_missing('users', 'employee_id', 'employee_id VARCHAR(30) NULL');
CALL cms_add_column_if_missing('users', 'company_name', 'company_name VARCHAR(160) NULL');
CALL cms_add_column_if_missing('users', 'recovery_code_hash', 'recovery_code_hash VARCHAR(255) NULL');
CALL cms_add_column_if_missing('users', 'recovery_code_expires_at', 'recovery_code_expires_at DATETIME NULL');
CALL cms_add_column_if_missing('users', 'recovery_code_generated_at', 'recovery_code_generated_at DATETIME NULL');
CALL cms_add_column_if_missing('projects', 'client_user_id', 'client_user_id BIGINT NULL');
CALL cms_add_column_if_missing('projects', 'is_archived', 'is_archived TINYINT(1) NOT NULL DEFAULT 0');
CALL cms_add_column_if_missing('projects', 'previous_status', 'previous_status VARCHAR(30) NULL AFTER is_archived');
CALL cms_add_column_if_missing('projects', 'archived_at', 'archived_at DATETIME NULL AFTER previous_status');
CALL cms_add_column_if_missing('projects', 'archived_by', 'archived_by BIGINT NULL AFTER archived_at');
DROP PROCEDURE IF EXISTS cms_add_column_if_missing;

CREATE TABLE IF NOT EXISTS id_sequences (
  name VARCHAR(50) PRIMARY KEY,
  next_val INT NOT NULL
);
INSERT INTO id_sequences (name, next_val)
SELECT 'employee', GREATEST(COALESCE(MAX(CAST(SUBSTRING(employee_id, 4) AS UNSIGNED)), 0) + 1, 1)
FROM users WHERE employee_id REGEXP '^EMP[0-9]+$'
ON DUPLICATE KEY UPDATE next_val = GREATEST(next_val, VALUES(next_val));

-- ---------------------------------------------------------------------
-- 1. Employee ID registry: every Employee ID ever issued, so an ID is
--    never reused after deactivation or after an Admin changes it.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS employee_id_registry (
  employee_id VARCHAR(30) PRIMARY KEY,
  user_id BIGINT NOT NULL,
  assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  retired_at DATETIME NULL,
  CONSTRAINT fk_empreg_user FOREIGN KEY (user_id) REFERENCES users(id)
);
INSERT IGNORE INTO employee_id_registry (employee_id, user_id)
SELECT employee_id, id FROM users WHERE employee_id IS NOT NULL AND role = 'EMPLOYEE';

-- ---------------------------------------------------------------------
-- 2. Deactivation / reactivation history (reason kept forever).
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_status_history (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  action ENUM('DEACTIVATED','ACTIVATED') NOT NULL,
  reason TEXT NULL,
  performed_by BIGINT NOT NULL,
  performed_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_ush_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_ush_actor FOREIGN KEY (performed_by) REFERENCES users(id),
  INDEX idx_ush_user (user_id, performed_at)
);

-- ---------------------------------------------------------------------
-- 3. Central audit log (separate from Project Activity, which is unchanged).
--    Read-only through the application.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS audit_logs (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  actor_user_id BIGINT NULL,
  actor_name VARCHAR(160) NULL,
  actor_role VARCHAR(20) NULL,
  action VARCHAR(60) NOT NULL,
  module VARCHAR(40) NOT NULL,
  record_type VARCHAR(40) NULL,
  record_id BIGINT NULL,
  project_id BIGINT NULL,
  previous_value VARCHAR(1000) NULL,
  new_value VARCHAR(1000) NULL,
  reason VARCHAR(1000) NULL,
  result VARCHAR(20) NULL,
  details VARCHAR(500) NULL,
  ip_address VARCHAR(45) NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  INDEX idx_audit_created (created_at),
  INDEX idx_audit_actor (actor_user_id),
  INDEX idx_audit_module (module),
  INDEX idx_audit_action (action),
  INDEX idx_audit_project (project_id)
);

-- ---------------------------------------------------------------------
-- 4. Email password reset tokens (only a SHA-256 hash is stored).
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS password_reset_tokens (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  token_hash CHAR(64) NOT NULL,
  expires_at DATETIME NOT NULL,
  used_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_prt_hash UNIQUE (token_hash),
  CONSTRAINT fk_prt_user FOREIGN KEY (user_id) REFERENCES users(id),
  INDEX idx_prt_user (user_id)
);

-- ---------------------------------------------------------------------
-- 5. Employee project membership.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS project_members (
  project_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  added_by BIGINT NULL,
  added_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (project_id, user_id),
  CONSTRAINT fk_pm_project FOREIGN KEY (project_id) REFERENCES projects(id),
  CONSTRAINT fk_pm_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_pm_added_by FOREIGN KEY (added_by) REFERENCES users(id),
  INDEX idx_pm_user (user_id)
);

-- ---------------------------------------------------------------------
-- 6. Checklist templates (Admin).
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS checklist_templates (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(160) NOT NULL,
  description TEXT NULL,
  category VARCHAR(80) NULL,
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  created_by BIGINT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_ct_creator FOREIGN KEY (created_by) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS checklist_template_sections (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  template_id BIGINT NOT NULL,
  name VARCHAR(160) NOT NULL,
  sort_order INT NOT NULL DEFAULT 0,
  CONSTRAINT fk_cts_template FOREIGN KEY (template_id) REFERENCES checklist_templates(id),
  INDEX idx_cts_template (template_id, sort_order)
);

CREATE TABLE IF NOT EXISTS checklist_template_items (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  template_id BIGINT NOT NULL,
  section_id BIGINT NOT NULL,
  title VARCHAR(255) NOT NULL,
  description TEXT NULL,
  evidence_required TINYINT(1) NOT NULL DEFAULT 0,
  evidence_notes VARCHAR(500) NULL,
  priority ENUM('LOW','MEDIUM','HIGH','CRITICAL') NOT NULL DEFAULT 'MEDIUM',
  sort_order INT NOT NULL DEFAULT 0,
  is_active TINYINT(1) NOT NULL DEFAULT 1,
  CONSTRAINT fk_cti_template FOREIGN KEY (template_id) REFERENCES checklist_templates(id),
  CONSTRAINT fk_cti_section FOREIGN KEY (section_id) REFERENCES checklist_template_sections(id),
  INDEX idx_cti_section (section_id, sort_order)
);

-- ---------------------------------------------------------------------
-- 7. Project checklist items (copied from a template or added by hand).
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS project_checklist_items (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  project_id BIGINT NOT NULL,
  template_id BIGINT NULL,
  template_item_id BIGINT NULL,
  section VARCHAR(160) NOT NULL DEFAULT 'General',
  title VARCHAR(255) NOT NULL,
  description TEXT NULL,
  evidence_required TINYINT(1) NOT NULL DEFAULT 0,
  evidence_notes VARCHAR(500) NULL,
  priority ENUM('LOW','MEDIUM','HIGH','CRITICAL') NOT NULL DEFAULT 'MEDIUM',
  due_date DATE NULL,
  status ENUM('OPEN','ASSIGNED','IN_PROGRESS','SUBMITTED','UNDER_REVIEW','CHANGES_REQUESTED','APPROVED','COMPLETED','NOT_APPLICABLE') NOT NULL DEFAULT 'OPEN',
  assigned_to BIGINT NULL,
  assigned_by BIGINT NULL,
  assigned_at DATETIME NULL,
  allocation_mode ENUM('MANAGER','SELF') NULL,
  submitted_at DATETIME NULL,
  reviewed_by BIGINT NULL,
  reviewed_at DATETIME NULL,
  na_reason VARCHAR(500) NULL,
  client_visible TINYINT(1) NOT NULL DEFAULT 1,
  sort_order INT NOT NULL DEFAULT 0,
  created_by BIGINT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_pci_project FOREIGN KEY (project_id) REFERENCES projects(id),
  CONSTRAINT fk_pci_assignee FOREIGN KEY (assigned_to) REFERENCES users(id),
  CONSTRAINT fk_pci_assigner FOREIGN KEY (assigned_by) REFERENCES users(id),
  CONSTRAINT fk_pci_reviewer FOREIGN KEY (reviewed_by) REFERENCES users(id),
  CONSTRAINT fk_pci_creator FOREIGN KEY (created_by) REFERENCES users(id),
  INDEX idx_pci_project (project_id, sort_order),
  INDEX idx_pci_assignee (assigned_to, status),
  INDEX idx_pci_status (status)
);

-- Internal comments (staff only; never shown to clients).
CREATE TABLE IF NOT EXISTS checklist_item_comments (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  item_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  body TEXT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_cic_item FOREIGN KEY (item_id) REFERENCES project_checklist_items(id),
  CONSTRAINT fk_cic_user FOREIGN KEY (user_id) REFERENCES users(id),
  INDEX idx_cic_item (item_id)
);

-- Review decisions (history of every approve / change request).
CREATE TABLE IF NOT EXISTS checklist_item_reviews (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  item_id BIGINT NOT NULL,
  reviewer_id BIGINT NOT NULL,
  decision ENUM('APPROVED','CHANGES_REQUESTED') NOT NULL,
  comment TEXT NULL,
  reviewed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_cir_item FOREIGN KEY (item_id) REFERENCES project_checklist_items(id),
  CONSTRAINT fk_cir_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id),
  INDEX idx_cir_item (item_id)
);

-- ---------------------------------------------------------------------
-- 8. Documents and versions (files stored outside the web folder).
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS checklist_documents (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  item_id BIGINT NOT NULL,
  project_id BIGINT NOT NULL,
  title VARCHAR(255) NOT NULL,
  current_version INT NOT NULL DEFAULT 1,
  client_visible TINYINT(1) NOT NULL DEFAULT 0,
  created_by BIGINT NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  CONSTRAINT fk_cd_item FOREIGN KEY (item_id) REFERENCES project_checklist_items(id),
  CONSTRAINT fk_cd_project FOREIGN KEY (project_id) REFERENCES projects(id),
  CONSTRAINT fk_cd_creator FOREIGN KEY (created_by) REFERENCES users(id),
  INDEX idx_cd_item (item_id)
);

CREATE TABLE IF NOT EXISTS checklist_document_versions (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  document_id BIGINT NOT NULL,
  version_no INT NOT NULL,
  original_name VARCHAR(255) NOT NULL,
  stored_name VARCHAR(80) NOT NULL,
  content_type VARCHAR(120) NOT NULL,
  size_bytes BIGINT NOT NULL,
  sha256 CHAR(64) NOT NULL,
  uploaded_by BIGINT NOT NULL,
  uploaded_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uq_cdv_doc_version UNIQUE (document_id, version_no),
  CONSTRAINT uq_cdv_stored UNIQUE (stored_name),
  CONSTRAINT fk_cdv_doc FOREIGN KEY (document_id) REFERENCES checklist_documents(id),
  CONSTRAINT fk_cdv_uploader FOREIGN KEY (uploaded_by) REFERENCES users(id),
  INDEX idx_cdv_uploader (uploaded_by)
);

-- ---------------------------------------------------------------------
-- 9. NULL-only backfill: link projects that have no client account to the
--    one active client account whose company matches. This keeps today's
--    client visibility now that access uses the account link only.
--    Rows that already have client_user_id are never touched.
-- ---------------------------------------------------------------------
UPDATE projects p
JOIN (SELECT LOWER(TRIM(company_name)) AS company, MIN(id) AS uid, COUNT(*) AS n
      FROM users WHERE role = 'CLIENT' AND company_name IS NOT NULL
      GROUP BY LOWER(TRIM(company_name))) c
  ON c.company = LOWER(TRIM(p.client_name)) AND c.n = 1
SET p.client_user_id = c.uid
WHERE p.client_user_id IS NULL;
