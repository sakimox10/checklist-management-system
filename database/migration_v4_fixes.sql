-- =====================================================================================
-- Checklist Management System: upgrade v4 (2026-12-19)
--   * reason when a checklist template or a template step is deactivated
--   * reason (and comment for "Other") when a project is archived
--   * an item sent back with "Request changes" needs a new upload before it can be resubmitted
-- Safe to run more than once (MySQL 8). It only ADDS columns; nothing is dropped and no data is removed.
-- Run it AFTER migration_v3_workflow_updates.sql, on your existing checklist_mgmt database.
-- =====================================================================================
USE checklist_mgmt;

DROP PROCEDURE IF EXISTS cms_add_column;
DELIMITER //
CREATE PROCEDURE cms_add_column(IN t VARCHAR(64), IN c VARCHAR(64), IN def VARCHAR(255))
BEGIN
  IF NOT EXISTS (SELECT 1 FROM information_schema.COLUMNS
                 WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = t AND COLUMN_NAME = c) THEN
    SET @ddl = CONCAT('ALTER TABLE `', t, '` ADD COLUMN `', c, '` ', def);
    PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
  END IF;
END //
DELIMITER ;

CALL cms_add_column('checklist_templates', 'deactivation_reason', 'VARCHAR(1000) NULL');
CALL cms_add_column('checklist_templates', 'deactivated_at', 'DATETIME NULL');
CALL cms_add_column('checklist_templates', 'deactivated_by', 'BIGINT NULL');
CALL cms_add_column('checklist_template_items', 'deactivation_reason', 'VARCHAR(1000) NULL');
CALL cms_add_column('checklist_template_items', 'deactivated_at', 'DATETIME NULL');
CALL cms_add_column('checklist_template_items', 'deactivated_by', 'BIGINT NULL');
CALL cms_add_column('projects', 'archive_reason', 'VARCHAR(60) NULL');
CALL cms_add_column('projects', 'archive_comment', 'VARCHAR(1000) NULL');
CALL cms_add_column('project_checklist_items', 'needs_new_version', 'TINYINT(1) NOT NULL DEFAULT 0');

DROP PROCEDURE IF EXISTS cms_add_column;

-- Items already sent back with "Request changes" and not re-uploaded since then need a new upload too.
UPDATE project_checklist_items i
SET i.needs_new_version = 1
WHERE i.status IN ('CHANGES_REQUESTED', 'IN_PROGRESS')
  AND i.needs_new_version = 0
  AND EXISTS (SELECT 1 FROM checklist_item_reviews r WHERE r.item_id = i.id AND r.decision = 'CHANGES_REQUESTED')
  AND NOT EXISTS (
      SELECT 1 FROM checklist_document_versions v JOIN checklist_documents d ON d.id = v.document_id
      WHERE d.item_id = i.id
        AND v.uploaded_at > (SELECT MAX(r2.reviewed_at) FROM checklist_item_reviews r2
                             WHERE r2.item_id = i.id AND r2.decision = 'CHANGES_REQUESTED'));
