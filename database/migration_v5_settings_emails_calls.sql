-- =====================================================================================
-- Checklist Management System: upgrade v5 (2026-12-21)
--   * Settings: each person's email alert switches (user_notification_prefs)
--   * Client calls: uploaded call recordings, their transcript and the requirements draft (client_calls)
-- Safe to run more than once (MySQL 8). It only ADDS tables; nothing is dropped and no data is removed.
-- Run it AFTER migration_v4_fixes.sql, on your existing checklist_mgmt database.
-- =====================================================================================
USE checklist_mgmt;

-- One row per person per alert they changed. No row means the alert is ON (the default).
CREATE TABLE IF NOT EXISTS user_notification_prefs (
  user_id BIGINT NOT NULL,
  alert_key VARCHAR(40) NOT NULL,
  enabled TINYINT(1) NOT NULL DEFAULT 1,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id, alert_key),
  CONSTRAINT fk_unp_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- A client call: the recording (kept on disk in UPLOAD_DIR/calls), the transcript with times,
-- and the requirements draft the manager edits and approves. Clients never see any of it.
CREATE TABLE IF NOT EXISTS client_calls (
  id BIGINT NOT NULL AUTO_INCREMENT,
  title VARCHAR(200) NOT NULL,
  client_name VARCHAR(160) NOT NULL,
  client_user_id BIGINT NULL,
  call_date DATE NOT NULL,
  project_id BIGINT NULL,
  manager_id BIGINT NOT NULL,
  uploaded_by BIGINT NOT NULL,
  original_file_name VARCHAR(255) NOT NULL,
  stored_file_name VARCHAR(255) NOT NULL,
  file_size BIGINT NOT NULL DEFAULT 0,
  status ENUM('WAITING','TRANSCRIBING','DRAFTING','DRAFT_READY','APPROVED','FAILED') NOT NULL DEFAULT 'WAITING',
  error_message VARCHAR(1000) NULL,
  duration_seconds INT NULL,
  transcript_json MEDIUMTEXT NULL,
  draft_summary TEXT NULL,
  draft_requirements TEXT NULL,
  draft_documents TEXT NULL,
  draft_dates TEXT NULL,
  draft_questions TEXT NULL,
  ai_model VARCHAR(120) NULL,
  transcribed_at DATETIME NULL,
  drafted_at DATETIME NULL,
  draft_edited_by BIGINT NULL,
  draft_edited_at DATETIME NULL,
  approved_by BIGINT NULL,
  approved_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_calls_manager (manager_id, status),
  KEY idx_calls_project (project_id),
  KEY idx_calls_status (status),
  CONSTRAINT fk_calls_client FOREIGN KEY (client_user_id) REFERENCES users(id),
  CONSTRAINT fk_calls_project FOREIGN KEY (project_id) REFERENCES projects(id),
  CONSTRAINT fk_calls_manager FOREIGN KEY (manager_id) REFERENCES users(id),
  CONSTRAINT fk_calls_uploader FOREIGN KEY (uploaded_by) REFERENCES users(id),
  CONSTRAINT fk_calls_editor FOREIGN KEY (draft_edited_by) REFERENCES users(id),
  CONSTRAINT fk_calls_approver FOREIGN KEY (approved_by) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
