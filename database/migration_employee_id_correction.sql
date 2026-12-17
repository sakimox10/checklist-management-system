-- Safe migration: correct employee ID format (Employees only: EMP001...)
USE checklist_mgmt;

CREATE TABLE IF NOT EXISTS id_sequences (
  name VARCHAR(50) PRIMARY KEY,
  next_val INT NOT NULL
);

-- Migrate existing EMP-EMP-### employee IDs to EMP### (preserve identity by number).
UPDATE users
SET employee_id = CONCAT('EMP', LPAD(CAST(SUBSTRING(employee_id, 9) AS UNSIGNED), 3, '0'))
WHERE role = 'EMPLOYEE' AND employee_id REGEXP '^EMP-EMP-[0-9]+$';

-- Remove IDs from non-employee roles (Admin/Manager/Client must not have Employee IDs).
UPDATE users SET employee_id = NULL WHERE role <> 'EMPLOYEE';

-- Seed sequence based on max EMP### ever present (never reuse).
INSERT INTO id_sequences (name, next_val)
SELECT 'employee', GREATEST(COALESCE(MAX(CAST(SUBSTRING(employee_id, 4) AS UNSIGNED)), 0) + 1, 1)
FROM users WHERE employee_id REGEXP '^EMP[0-9]+$'
ON DUPLICATE KEY UPDATE next_val = GREATEST(next_val, VALUES(next_val));
