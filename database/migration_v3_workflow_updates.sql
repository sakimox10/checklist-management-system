-- =====================================================================================
-- Checklist Management System: upgrade v3 (2026-12-19)
--   * several employees on one checklist item          -> checklist_item_assignees
--   * client opens a shared document before deciding   -> client_document_views
--   * client Accept / Request changes on documents     -> client_document_feedback
-- Safe to run more than once. It only ADDS tables and rows; nothing is dropped or changed.
-- Run it AFTER migration_v2_checklist_platform.sql, on your existing checklist_mgmt database.
-- =====================================================================================
USE checklist_mgmt;

CREATE TABLE IF NOT EXISTS checklist_item_assignees (
  item_id BIGINT NOT NULL,
  user_id BIGINT NOT NULL,
  assigned_by BIGINT NULL,
  assigned_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (item_id, user_id),
  CONSTRAINT fk_cia_item FOREIGN KEY (item_id) REFERENCES project_checklist_items(id),
  CONSTRAINT fk_cia_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_cia_by FOREIGN KEY (assigned_by) REFERENCES users(id),
  INDEX idx_cia_user (user_id)
);

-- everyone who already holds an item keeps it
INSERT IGNORE INTO checklist_item_assignees (item_id, user_id, assigned_by, assigned_at)
SELECT id, assigned_to, assigned_by, COALESCE(assigned_at, NOW())
FROM project_checklist_items WHERE assigned_to IS NOT NULL;

CREATE TABLE IF NOT EXISTS client_document_views (
  document_id BIGINT NOT NULL,
  version_no INT NOT NULL,
  client_user_id BIGINT NOT NULL,
  first_viewed_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (document_id, version_no, client_user_id),
  CONSTRAINT fk_cdvw_doc FOREIGN KEY (document_id) REFERENCES checklist_documents(id),
  CONSTRAINT fk_cdvw_user FOREIGN KEY (client_user_id) REFERENCES users(id)
);

CREATE TABLE IF NOT EXISTS client_document_feedback (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  document_id BIGINT NOT NULL,
  version_no INT NOT NULL,
  client_user_id BIGINT NOT NULL,
  decision ENUM('ACCEPTED','CHANGES_REQUESTED') NOT NULL,
  comment TEXT NULL,
  created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  CONSTRAINT fk_cdf_doc FOREIGN KEY (document_id) REFERENCES checklist_documents(id),
  CONSTRAINT fk_cdf_user FOREIGN KEY (client_user_id) REFERENCES users(id),
  INDEX idx_cdf_doc (document_id, version_no)
);
