-- Safe migration: password recovery codes + employee ID support (preserves existing data)
-- MySQL 8+ supports ADD COLUMN IF NOT EXISTS.
USE checklist_mgmt;

ALTER TABLE users ADD COLUMN IF NOT EXISTS recovery_code_hash VARCHAR(255) NULL AFTER password_hash;
ALTER TABLE users ADD COLUMN IF NOT EXISTS recovery_code_expires_at DATETIME NULL AFTER recovery_code_hash;
ALTER TABLE users ADD COLUMN IF NOT EXISTS recovery_code_generated_at DATETIME NULL AFTER recovery_code_expires_at;
