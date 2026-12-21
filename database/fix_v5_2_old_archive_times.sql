-- =====================================================================================
-- Checklist Management System: fix v5.2 (2026-12-21)
--   Projects archived BEFORE v4 show their archive time 5 h 30 min too early.
--
-- Why: before v4 the archive time was sent from Java while the database link was set to UTC, so it was
-- saved 5:30 behind India time. Since v4 the time comes from the database clock and is right.
-- Which rows: archived projects with no archive reason. v4 made the reason required, so every project
-- archived with v4 or later has one, and only the old ones are moved.
--
-- Safe to run more than once: it records that it ran (table cms_data_fixes) and never moves a time twice.
-- It changes only projects.archived_at on those rows. Nothing else, not even "last updated".
-- Run it AFTER migration_v5_settings_emails_calls.sql, on your existing checklist_mgmt database.
-- A brand-new database has nothing to fix; running it there just records that it ran.
-- =====================================================================================
USE checklist_mgmt;

CREATE TABLE IF NOT EXISTS cms_data_fixes (
  name VARCHAR(80) NOT NULL,
  rows_changed INT NOT NULL DEFAULT 0,
  applied_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

DROP PROCEDURE IF EXISTS cms_fix_archive_times;
DELIMITER //
CREATE PROCEDURE cms_fix_archive_times()
main: BEGIN
  DECLARE n INT DEFAULT 0;
  DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;

  IF EXISTS (SELECT 1 FROM cms_data_fixes WHERE name = 'archive_times_before_v4') THEN
    SELECT 'Already fixed earlier. Nothing was changed.' AS message;
    LEAVE main;
  END IF;

  START TRANSACTION;
  UPDATE projects
     SET archived_at = archived_at + INTERVAL 330 MINUTE,
         updated_at = updated_at            -- keep "last updated" as it was
   WHERE is_archived = 1
     AND archived_at IS NOT NULL
     AND archive_reason IS NULL;
  SET n = ROW_COUNT();
  INSERT INTO cms_data_fixes (name, rows_changed) VALUES ('archive_times_before_v4', n);
  COMMIT;
  SELECT CONCAT('Fixed the archive time of ', n, ' project(s) archived before v4.') AS message;
END //
DELIMITER ;

CALL cms_fix_archive_times();
DROP PROCEDURE IF EXISTS cms_fix_archive_times;
