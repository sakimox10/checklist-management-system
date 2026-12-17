-- Safe migration: add CLIENT role support (preserves existing data)
USE checklist_mgmt;

-- Extend role enum to include CLIENT
ALTER TABLE users MODIFY COLUMN role ENUM('ADMIN','MANAGER','EMPLOYEE','CLIENT') NOT NULL;

-- Add client company name (used for client accounts; nullable for existing/internal users)
ALTER TABLE users ADD COLUMN company_name VARCHAR(160) NULL AFTER designation;

-- Add explicit client account association for projects (nullable; preserves existing rows)
ALTER TABLE projects ADD COLUMN client_user_id BIGINT NULL AFTER client_phone;
ALTER TABLE projects ADD CONSTRAINT fk_projects_client_user FOREIGN KEY (client_user_id) REFERENCES users(id);
CREATE INDEX idx_projects_client_user ON projects(client_user_id);

-- Backfill client_user_id for any existing rows where a client user's email matches project client_email
UPDATE projects p
JOIN users u ON LOWER(u.email) = LOWER(p.client_email) AND u.role = 'CLIENT'
SET p.client_user_id = u.id
WHERE p.client_user_id IS NULL;
