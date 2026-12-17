-- Optional demo data: one example checklist template, so a new install has something to apply.
-- Safe to run more than once (does nothing if a template with this name already exists).
-- It is an example only and does not make any project compliant with any regulation.
USE checklist_mgmt;

INSERT INTO checklist_templates (name, description, category, is_active, created_by)
SELECT 'Equipment qualification (example)', 'Example steps for qualifying a new piece of lab equipment.', 'Qualification', 1,
       (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY id LIMIT 1)
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM checklist_templates WHERE name = 'Equipment qualification (example)');

SET @t := (SELECT id FROM checklist_templates WHERE name = 'Equipment qualification (example)');
SET @fresh := (SELECT COUNT(*) = 0 FROM checklist_template_sections WHERE template_id = @t);

INSERT INTO checklist_template_sections (template_id, name, sort_order)
SELECT @t, s.name, s.ord FROM (SELECT 'Planning' AS name, 1 AS ord UNION ALL SELECT 'Installation', 2 UNION ALL SELECT 'Operation', 3) s
WHERE @fresh;

INSERT INTO checklist_template_items (template_id, section_id, title, description, evidence_required, evidence_notes, priority, sort_order)
SELECT @t, sec.id, i.title, i.descr, i.ev, i.notes, i.prio, i.ord
FROM (SELECT 'Planning' AS sec, 'Approve the user requirements' AS title, 'Collect and sign off what the equipment must do.' AS descr, 1 AS ev, 'Signed requirements document' AS notes, 'HIGH' AS prio, 1 AS ord
      UNION ALL SELECT 'Planning', 'Write the qualification plan', 'Scope, responsibilities and acceptance criteria.', 1, 'Approved plan (PDF)', 'HIGH', 2
      UNION ALL SELECT 'Installation', 'Check delivery against the order', 'Compare items, serial numbers and manuals with the purchase order.', 1, 'Completed delivery checklist', 'MEDIUM', 1
      UNION ALL SELECT 'Installation', 'Confirm utilities and environment', 'Power, temperature and space meet the supplier requirements.', 0, NULL, 'MEDIUM', 2
      UNION ALL SELECT 'Operation', 'Run the operational tests', 'Execute each test in the plan and record results.', 1, 'Signed test records', 'CRITICAL', 1
      UNION ALL SELECT 'Operation', 'Train the users', 'Record who was trained and when.', 1, 'Training records', 'MEDIUM', 2) i
JOIN checklist_template_sections sec ON sec.template_id = @t AND sec.name = i.sec
WHERE @fresh;
