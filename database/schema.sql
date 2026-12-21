-- =====================================================================
-- Checklist Management System - FULL SCHEMA FOR A NEW, EMPTY INSTALL ONLY
--
--   !!! WARNING: this file DROPS every application table and all its data. !!!
--   !!! NEVER run it against your existing database.                         !!!
--   To upgrade an existing database, follow CHANGES.md and run
--   database/migration_v2_checklist_platform.sql instead (it only adds things).
--
-- Fresh install order:
--   1. mysql -u root -p < database/schema.sql
--   2. mysql -u root -p checklist_mgmt < database/sample_data.sql                (optional demo users/projects)
--   3. mysql -u root -p checklist_mgmt < database/migration_v2_checklist_platform.sql
--        (safe on a fresh install too: it registers the demo Employee IDs and sets the ID counter)
--   4. mysql -u root -p checklist_mgmt < database/sample_checklist_template.sql (optional demo template)
--
-- Generated from a database built with the previous schema.sql plus migration_v2,
-- and checked to match an upgraded existing database table for table.
-- =====================================================================
CREATE DATABASE IF NOT EXISTS checklist_mgmt CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE checklist_mgmt;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS client_calls;
DROP TABLE IF EXISTS user_notification_prefs;
DROP TABLE IF EXISTS client_document_feedback;
DROP TABLE IF EXISTS client_document_views;
DROP TABLE IF EXISTS checklist_item_assignees;
DROP TABLE IF EXISTS checklist_document_versions;
DROP TABLE IF EXISTS checklist_documents;
DROP TABLE IF EXISTS checklist_item_reviews;
DROP TABLE IF EXISTS checklist_item_comments;
DROP TABLE IF EXISTS project_checklist_items;
DROP TABLE IF EXISTS checklist_template_items;
DROP TABLE IF EXISTS checklist_template_sections;
DROP TABLE IF EXISTS checklist_templates;
DROP TABLE IF EXISTS project_members;
DROP TABLE IF EXISTS password_reset_tokens;
DROP TABLE IF EXISTS user_status_history;
DROP TABLE IF EXISTS audit_logs;
DROP TABLE IF EXISTS employee_id_registry;
DROP TABLE IF EXISTS activity_logs;
DROP TABLE IF EXISTS id_sequences;
DROP TABLE IF EXISTS projects;
DROP TABLE IF EXISTS users;

CREATE TABLE `activity_logs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint DEFAULT NULL,
  `action` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `entity_type` varchar(40) COLLATE utf8mb4_unicode_ci NOT NULL,
  `entity_id` bigint DEFAULT NULL,
  `description` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_logs_user` (`user_id`),
  KEY `idx_logs_entity` (`entity_type`,`entity_id`),
  KEY `idx_logs_created` (`created_at`),
  CONSTRAINT `fk_logs_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `audit_logs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `actor_user_id` bigint DEFAULT NULL,
  `actor_name` varchar(160) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `actor_role` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `action` varchar(60) COLLATE utf8mb4_unicode_ci NOT NULL,
  `module` varchar(40) COLLATE utf8mb4_unicode_ci NOT NULL,
  `record_type` varchar(40) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `record_id` bigint DEFAULT NULL,
  `project_id` bigint DEFAULT NULL,
  `previous_value` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `new_value` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `reason` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `result` varchar(20) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `details` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `ip_address` varchar(45) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `idx_audit_created` (`created_at`),
  KEY `idx_audit_actor` (`actor_user_id`),
  KEY `idx_audit_module` (`module`),
  KEY `idx_audit_action` (`action`),
  KEY `idx_audit_project` (`project_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `checklist_document_versions` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `document_id` bigint NOT NULL,
  `version_no` int NOT NULL,
  `original_name` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `stored_name` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `content_type` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `size_bytes` bigint NOT NULL,
  `sha256` char(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `uploaded_by` bigint NOT NULL,
  `uploaded_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_cdv_doc_version` (`document_id`,`version_no`),
  UNIQUE KEY `uq_cdv_stored` (`stored_name`),
  KEY `idx_cdv_uploader` (`uploaded_by`),
  CONSTRAINT `fk_cdv_doc` FOREIGN KEY (`document_id`) REFERENCES `checklist_documents` (`id`),
  CONSTRAINT `fk_cdv_uploader` FOREIGN KEY (`uploaded_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `checklist_documents` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `item_id` bigint NOT NULL,
  `project_id` bigint NOT NULL,
  `title` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `current_version` int NOT NULL DEFAULT '1',
  `client_visible` tinyint(1) NOT NULL DEFAULT '0',
  `created_by` bigint NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_cd_project` (`project_id`),
  KEY `fk_cd_creator` (`created_by`),
  KEY `idx_cd_item` (`item_id`),
  CONSTRAINT `fk_cd_creator` FOREIGN KEY (`created_by`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_cd_item` FOREIGN KEY (`item_id`) REFERENCES `project_checklist_items` (`id`),
  CONSTRAINT `fk_cd_project` FOREIGN KEY (`project_id`) REFERENCES `projects` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `checklist_item_comments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `item_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `body` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_cic_user` (`user_id`),
  KEY `idx_cic_item` (`item_id`),
  CONSTRAINT `fk_cic_item` FOREIGN KEY (`item_id`) REFERENCES `project_checklist_items` (`id`),
  CONSTRAINT `fk_cic_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `checklist_item_reviews` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `item_id` bigint NOT NULL,
  `reviewer_id` bigint NOT NULL,
  `decision` enum('APPROVED','CHANGES_REQUESTED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `comment` text COLLATE utf8mb4_unicode_ci,
  `reviewed_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_cir_reviewer` (`reviewer_id`),
  KEY `idx_cir_item` (`item_id`),
  CONSTRAINT `fk_cir_item` FOREIGN KEY (`item_id`) REFERENCES `project_checklist_items` (`id`),
  CONSTRAINT `fk_cir_reviewer` FOREIGN KEY (`reviewer_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `checklist_template_items` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `template_id` bigint NOT NULL,
  `section_id` bigint NOT NULL,
  `title` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` text COLLATE utf8mb4_unicode_ci,
  `evidence_required` tinyint(1) NOT NULL DEFAULT '0',
  `evidence_notes` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `priority` enum('LOW','MEDIUM','HIGH','CRITICAL') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'MEDIUM',
  `sort_order` int NOT NULL DEFAULT '0',
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `deactivation_reason` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `deactivated_at` datetime DEFAULT NULL,
  `deactivated_by` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `fk_cti_template` (`template_id`),
  KEY `idx_cti_section` (`section_id`,`sort_order`),
  CONSTRAINT `fk_cti_section` FOREIGN KEY (`section_id`) REFERENCES `checklist_template_sections` (`id`),
  CONSTRAINT `fk_cti_template` FOREIGN KEY (`template_id`) REFERENCES `checklist_templates` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `checklist_template_sections` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `template_id` bigint NOT NULL,
  `name` varchar(160) COLLATE utf8mb4_unicode_ci NOT NULL,
  `sort_order` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  KEY `idx_cts_template` (`template_id`,`sort_order`),
  CONSTRAINT `fk_cts_template` FOREIGN KEY (`template_id`) REFERENCES `checklist_templates` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `checklist_templates` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `name` varchar(160) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` text COLLATE utf8mb4_unicode_ci,
  `category` varchar(80) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `deactivation_reason` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `deactivated_at` datetime DEFAULT NULL,
  `deactivated_by` bigint DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_ct_creator` (`created_by`),
  CONSTRAINT `fk_ct_creator` FOREIGN KEY (`created_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `employee_id_registry` (
  `employee_id` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `user_id` bigint NOT NULL,
  `assigned_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `retired_at` datetime DEFAULT NULL,
  PRIMARY KEY (`employee_id`),
  KEY `fk_empreg_user` (`user_id`),
  CONSTRAINT `fk_empreg_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `id_sequences` (
  `name` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `next_val` int NOT NULL,
  PRIMARY KEY (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `password_reset_tokens` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `token_hash` char(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `expires_at` datetime NOT NULL,
  `used_at` datetime DEFAULT NULL,
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_prt_hash` (`token_hash`),
  KEY `idx_prt_user` (`user_id`),
  CONSTRAINT `fk_prt_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `project_checklist_items` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `project_id` bigint NOT NULL,
  `template_id` bigint DEFAULT NULL,
  `template_item_id` bigint DEFAULT NULL,
  `section` varchar(160) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'General',
  `title` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` text COLLATE utf8mb4_unicode_ci,
  `evidence_required` tinyint(1) NOT NULL DEFAULT '0',
  `evidence_notes` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `priority` enum('LOW','MEDIUM','HIGH','CRITICAL') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'MEDIUM',
  `due_date` date DEFAULT NULL,
  `status` enum('OPEN','ASSIGNED','IN_PROGRESS','SUBMITTED','UNDER_REVIEW','CHANGES_REQUESTED','APPROVED','COMPLETED','NOT_APPLICABLE') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'OPEN',
  `assigned_to` bigint DEFAULT NULL,
  `assigned_by` bigint DEFAULT NULL,
  `assigned_at` datetime DEFAULT NULL,
  `allocation_mode` enum('MANAGER','SELF') COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `submitted_at` datetime DEFAULT NULL,
  `reviewed_by` bigint DEFAULT NULL,
  `reviewed_at` datetime DEFAULT NULL,
  `na_reason` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `client_visible` tinyint(1) NOT NULL DEFAULT '1',
  `needs_new_version` tinyint(1) NOT NULL DEFAULT '0',
  `sort_order` int NOT NULL DEFAULT '0',
  `created_by` bigint DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `fk_pci_assigner` (`assigned_by`),
  KEY `fk_pci_reviewer` (`reviewed_by`),
  KEY `fk_pci_creator` (`created_by`),
  KEY `idx_pci_project` (`project_id`,`sort_order`),
  KEY `idx_pci_assignee` (`assigned_to`,`status`),
  KEY `idx_pci_status` (`status`),
  CONSTRAINT `fk_pci_assignee` FOREIGN KEY (`assigned_to`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_pci_assigner` FOREIGN KEY (`assigned_by`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_pci_creator` FOREIGN KEY (`created_by`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_pci_project` FOREIGN KEY (`project_id`) REFERENCES `projects` (`id`),
  CONSTRAINT `fk_pci_reviewer` FOREIGN KEY (`reviewed_by`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `project_members` (
  `project_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  `added_by` bigint DEFAULT NULL,
  `added_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`project_id`,`user_id`),
  KEY `fk_pm_added_by` (`added_by`),
  KEY `idx_pm_user` (`user_id`),
  CONSTRAINT `fk_pm_added_by` FOREIGN KEY (`added_by`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_pm_project` FOREIGN KEY (`project_id`) REFERENCES `projects` (`id`),
  CONSTRAINT `fk_pm_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `projects` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `project_code` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `project_name` varchar(160) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `project_category` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `client_name` varchar(160) COLLATE utf8mb4_unicode_ci NOT NULL,
  `client_contact_person` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `client_email` varchar(160) COLLATE utf8mb4_unicode_ci NOT NULL,
  `client_phone` varchar(30) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `client_user_id` bigint DEFAULT NULL,
  `start_date` date NOT NULL,
  `expected_completion_date` date NOT NULL,
  `deadline` date NOT NULL,
  `manager_id` bigint NOT NULL,
  `department` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `priority` enum('LOW','MEDIUM','HIGH','CRITICAL') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'MEDIUM',
  `status` enum('NOT_STARTED','IN_PROGRESS','ON_HOLD','COMPLETED','CANCELLED') COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'NOT_STARTED',
  `is_archived` tinyint(1) NOT NULL DEFAULT '0',
  `previous_status` varchar(30) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `archived_at` datetime DEFAULT NULL,
  `archived_by` bigint DEFAULT NULL,
  `archive_reason` varchar(60) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `archive_comment` varchar(1000) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_by` bigint DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_projects_code` (`project_code`),
  KEY `fk_projects_creator` (`created_by`),
  KEY `fk_projects_archived_by` (`archived_by`),
  KEY `idx_projects_manager` (`manager_id`),
  KEY `idx_projects_status` (`status`),
  KEY `idx_projects_priority` (`priority`),
  KEY `idx_projects_archived` (`is_archived`),
  KEY `idx_projects_deadline` (`deadline`),
  KEY `idx_projects_client_user` (`client_user_id`),
  CONSTRAINT `fk_projects_archived_by` FOREIGN KEY (`archived_by`) REFERENCES `users` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_projects_client_user` FOREIGN KEY (`client_user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_projects_creator` FOREIGN KEY (`created_by`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_projects_manager` FOREIGN KEY (`manager_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `user_status_history` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `action` enum('DEACTIVATED','ACTIVATED') COLLATE utf8mb4_unicode_ci NOT NULL,
  `reason` text COLLATE utf8mb4_unicode_ci,
  `performed_by` bigint NOT NULL,
  `performed_at` datetime(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  PRIMARY KEY (`id`),
  KEY `fk_ush_actor` (`performed_by`),
  KEY `idx_ush_user` (`user_id`,`performed_at`),
  CONSTRAINT `fk_ush_actor` FOREIGN KEY (`performed_by`) REFERENCES `users` (`id`),
  CONSTRAINT `fk_ush_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE TABLE `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `employee_id` varchar(30) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `full_name` varchar(120) COLLATE utf8mb4_unicode_ci NOT NULL,
  `email` varchar(160) COLLATE utf8mb4_unicode_ci NOT NULL,
  `phone` varchar(30) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `department` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `designation` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL,
  `company_name` varchar(160) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `password_hash` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `recovery_code_hash` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `recovery_code_expires_at` datetime DEFAULT NULL,
  `recovery_code_generated_at` datetime DEFAULT NULL,
  `role` enum('ADMIN','MANAGER','EMPLOYEE','CLIENT') COLLATE utf8mb4_unicode_ci NOT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_users_email` (`email`),
  UNIQUE KEY `uq_users_employee_id` (`employee_id`),
  KEY `idx_users_role` (`role`),
  KEY `idx_users_active` (`is_active`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- v3 (2026-12-19)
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

-- v5 (2026-12-21)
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

SET FOREIGN_KEY_CHECKS = 1;

-- next_val = the next employee number to hand out (EMP001 = 1)
INSERT INTO id_sequences (name, next_val) VALUES ('employee', 1);
