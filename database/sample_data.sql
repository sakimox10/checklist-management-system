USE checklist_mgmt;

INSERT INTO users (employee_id, full_name, email, phone, department, designation, company_name, password_hash, recovery_code_hash, recovery_code_expires_at, recovery_code_generated_at, role, is_active) VALUES
(NULL, 'Alicia Morgan', 'admin@checklist.local', '555-0101', 'Administration', 'System Administrator', NULL,
 'pbkdf2$65536$tyzbFWJAvrQldKqG8b+sKA==$sgxbVqsAVWH6R620BYGL1bW91vVQp7/EVI21oS+uTRE=', NULL, NULL, NULL, 'ADMIN', 1),
(NULL, 'Daniel Carter', 'manager@checklist.local', '555-0102', 'Quality Operations', 'Compliance Manager', NULL,
 'pbkdf2$65536$Lfo3e1ycXj7Cei78WVOdjA==$nLvKqHKEAUX8j9hJYDuhrh5dRzD+PxLG2KZAH1rOC20=', NULL, NULL, NULL, 'MANAGER', 1),
(NULL, 'Priya Shah', 'priya.shah@checklist.local', '555-0104', 'Quality Operations', 'Senior QA Manager', NULL,
 'pbkdf2$65536$Lfo3e1ycXj7Cei78WVOdjA==$nLvKqHKEAUX8j9hJYDuhrh5dRzD+PxLG2KZAH1rOC20=', NULL, NULL, NULL, 'MANAGER', 1),
('EMP001', 'Ethan Brooks', 'employee@checklist.local', '555-0103', 'Quality Operations', 'QA Associate', NULL,
 'pbkdf2$65536$iRAaRfgQhDi7UQWzJkWVBg==$ROx3/PcG5ekTNC2+5tSJruMgam//V9JcqCIbZQjp+mM=', NULL, NULL, NULL, 'EMPLOYEE', 1),
('EMP002', 'Maya Lin', 'maya.lin@checklist.local', '555-0105', 'Regulatory Affairs', 'Documentation Specialist', NULL,
 'pbkdf2$65536$iRAaRfgQhDi7UQWzJkWVBg==$ROx3/PcG5ekTNC2+5tSJruMgam//V9JcqCIbZQjp+mM=', NULL, NULL, NULL, 'EMPLOYEE', 1),
('EMP003', 'Jordan Lee', 'jordan.lee@checklist.local', '555-0106', 'Quality Operations', 'QA Analyst', NULL,
 'pbkdf2$65536$iRAaRfgQhDi7UQWzJkWVBg==$ROx3/PcG5ekTNC2+5tSJruMgam//V9JcqCIbZQjp+mM=', NULL, NULL, NULL, 'EMPLOYEE', 0),
(NULL, 'Olivia Bennett', 'client@checklist.local', '555-0201', 'Client', 'Compliance Lead', 'Northwind Labs',
 'pbkdf2$65536$h6HmH45stW8pxsu7jF8tRw==$Vty+AEioJL+/FgJx5MYimWxOkrakSrol+tA/Xl8D9Po=', NULL, NULL, NULL, 'CLIENT', 1);

-- Demo projects (owned by Daniel Carter manager_id will resolve by email in app-agnostic SQL via subselect)
INSERT INTO projects (project_code, project_name, description, project_category, client_name, client_contact_person, client_email, client_phone, client_user_id,
                      start_date, expected_completion_date, deadline, manager_id, department, priority, status, is_archived, created_by)
VALUES
('PRJ-2026-0001', 'Vendor Qualification Program', 'Establish a standardized vendor qualification checklist and review cadence for critical suppliers.',
 'Supplier Quality', 'Northwind Labs', 'Olivia Bennett', 'client@checklist.local', '555-0201', (SELECT id FROM users WHERE email='client@checklist.local'),
 '2026-03-01', '2026-05-15', '2026-05-20',
 (SELECT id FROM users WHERE email='manager@checklist.local'), 'Quality Operations', 'HIGH', 'IN_PROGRESS', 0,
 (SELECT id FROM users WHERE email='admin@checklist.local')),
('PRJ-2026-0002', 'Change Control Readiness', 'Prepare change control documentation and approval workflow readiness for upcoming process updates.',
 'Change Control', 'Acme Manufacturing', 'Robert Diaz', 'robert.diaz@acme.example', '555-1002', NULL,
 '2026-04-01', '2026-06-30', '2026-07-05',
 (SELECT id FROM users WHERE email='manager@checklist.local'), 'Quality Operations', 'CRITICAL', 'NOT_STARTED', 0,
 (SELECT id FROM users WHERE email='admin@checklist.local')),
('PRJ-2026-0003', 'Internal Audit Action Tracker', 'Track remediation actions from the Q1 internal audit with clear owners and due dates.',
 'Internal Audit', 'Contoso Biologics', 'Sana Iqbal', 'sana.iqbal@contoso.example', '555-1003', NULL,
 '2026-02-10', '2026-04-10', '2026-04-15',
 (SELECT id FROM users WHERE email='priya.shah@checklist.local'), 'Quality Operations', 'MEDIUM', 'ON_HOLD', 0,
 (SELECT id FROM users WHERE email='admin@checklist.local')),
('PRJ-2025-0012', 'SOP Refresh Cycle', 'Completed annual refresh of core SOP checklists and sign-off records.',
 'Document Control', 'Globex Pharma', 'Tom Richards', 'tom.richards@globex.example', NULL, NULL,
 '2025-09-01', '2025-12-15', '2025-12-20',
 (SELECT id FROM users WHERE email='manager@checklist.local'), 'Quality Operations', 'LOW', 'COMPLETED', 0,
 (SELECT id FROM users WHERE email='admin@checklist.local'));

INSERT INTO activity_logs (user_id, action, entity_type, entity_id, description) VALUES
((SELECT id FROM users WHERE email='admin@checklist.local'), 'USER_CREATED', 'USER', (SELECT id FROM users WHERE email='manager@checklist.local'), 'Created manager account for Daniel Carter'),
((SELECT id FROM users WHERE email='admin@checklist.local'), 'USER_CREATED', 'USER', (SELECT id FROM users WHERE email='employee@checklist.local'), 'Created employee account for Ethan Brooks'),
((SELECT id FROM users WHERE email='admin@checklist.local'), 'PROJECT_CREATED', 'PROJECT', (SELECT id FROM projects WHERE project_code='PRJ-2026-0001'), 'Created project PRJ-2026-0001 (Vendor Qualification Program)'),
((SELECT id FROM users WHERE email='manager@checklist.local'), 'PROJECT_STATUS_CHANGED', 'PROJECT', (SELECT id FROM projects WHERE project_code='PRJ-2026-0001'), 'Status changed to In Progress'),
((SELECT id FROM users WHERE email='admin@checklist.local'), 'PROJECT_CREATED', 'PROJECT', (SELECT id FROM projects WHERE project_code='PRJ-2026-0002'), 'Created project PRJ-2026-0002 (Change Control Readiness)');

-- Employees EMP001-EMP003 exist, so the next one is EMP004
UPDATE id_sequences SET next_val = 4 WHERE name = 'employee';
