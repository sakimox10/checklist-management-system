-- Reviewed: MySQL has no "ADD COLUMN IF NOT EXISTS" (that is MariaDB syntax), so run this ONCE on an
-- existing database that does not have these columns yet. Not needed with review/database/schema.sql.
USE checklist_mgmt;

ALTER TABLE users
  ADD COLUMN recovery_code_hash VARCHAR(255) NULL AFTER password_hash,
  ADD COLUMN recovery_code_expires_at DATETIME NULL AFTER recovery_code_hash,
  ADD COLUMN recovery_code_generated_at DATETIME NULL AFTER recovery_code_expires_at;
