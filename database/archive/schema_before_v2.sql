-- Checklist Management System - MySQL schema (reviewed: includes archive columns and id_sequences,
-- so a fresh install needs no migrations)
CREATE DATABASE IF NOT EXISTS checklist_mgmt CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE checklist_mgmt;

DROP TABLE IF EXISTS activity_logs;
DROP TABLE IF EXISTS id_sequences;
DROP TABLE IF EXISTS projects;
DROP TABLE IF EXISTS users;

CREATE TABLE users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    employee_id VARCHAR(30) NULL,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL,
    phone VARCHAR(30) NULL,
    department VARCHAR(80) NOT NULL,
    designation VARCHAR(80) NOT NULL,
    company_name VARCHAR(160) NULL,
    password_hash VARCHAR(255) NOT NULL,
    recovery_code_hash VARCHAR(255) NULL,
    recovery_code_expires_at DATETIME NULL,
    recovery_code_generated_at DATETIME NULL,
    role ENUM('ADMIN','MANAGER','EMPLOYEE','CLIENT') NOT NULL,
    is_active TINYINT(1) NOT NULL DEFAULT 1,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT uq_users_employee_id UNIQUE (employee_id)
);

CREATE TABLE projects (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    project_code VARCHAR(30) NOT NULL,
    project_name VARCHAR(160) NOT NULL,
    description TEXT NOT NULL,
    project_category VARCHAR(80) NOT NULL,
    client_name VARCHAR(160) NOT NULL,
    client_contact_person VARCHAR(120) NOT NULL,
    client_email VARCHAR(160) NOT NULL,
    client_phone VARCHAR(30) NULL,
    client_user_id BIGINT NULL,
    start_date DATE NOT NULL,
    expected_completion_date DATE NOT NULL,
    deadline DATE NOT NULL,
    manager_id BIGINT NOT NULL,
    department VARCHAR(80) NOT NULL,
    priority ENUM('LOW','MEDIUM','HIGH','CRITICAL') NOT NULL DEFAULT 'MEDIUM',
    status ENUM('NOT_STARTED','IN_PROGRESS','ON_HOLD','COMPLETED','CANCELLED') NOT NULL DEFAULT 'NOT_STARTED',
    is_archived TINYINT(1) NOT NULL DEFAULT 0,
    previous_status VARCHAR(30) NULL,
    archived_at DATETIME NULL,
    archived_by BIGINT NULL,
    created_by BIGINT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_projects_code UNIQUE (project_code),
    CONSTRAINT fk_projects_manager FOREIGN KEY (manager_id) REFERENCES users(id),
    CONSTRAINT fk_projects_creator FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT fk_projects_client_user FOREIGN KEY (client_user_id) REFERENCES users(id),
    CONSTRAINT fk_projects_archived_by FOREIGN KEY (archived_by) REFERENCES users(id) ON DELETE SET NULL
);

CREATE TABLE activity_logs (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NULL,
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(40) NOT NULL,
    entity_id BIGINT NULL,
    description VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_logs_user FOREIGN KEY (user_id) REFERENCES users(id)
);

-- next_val = the next employee number to hand out (EMP001 = 1)
CREATE TABLE id_sequences (
    name VARCHAR(50) PRIMARY KEY,
    next_val INT NOT NULL
);
INSERT INTO id_sequences (name, next_val) VALUES ('employee', 1);

CREATE INDEX idx_users_role ON users(role);
CREATE INDEX idx_users_active ON users(is_active);
CREATE INDEX idx_projects_manager ON projects(manager_id);
CREATE INDEX idx_projects_status ON projects(status);
CREATE INDEX idx_projects_priority ON projects(priority);
CREATE INDEX idx_projects_archived ON projects(is_archived);
CREATE INDEX idx_projects_deadline ON projects(deadline);
CREATE INDEX idx_projects_client_user ON projects(client_user_id);
CREATE INDEX idx_logs_entity ON activity_logs(entity_type, entity_id);
CREATE INDEX idx_logs_created ON activity_logs(created_at);
