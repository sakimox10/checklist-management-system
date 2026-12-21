-- =====================================================================================
-- Checklist Management System: REMOVE DEMO DATA (v5.2)
--
-- Deletes exactly what database/demo_data.sql added (the 10 demo users, the 4 demo projects
-- PRJ-2026-1001 to 1004, the 4 demo templates) plus anything done inside those demo projects since.
-- Your own users and projects are not touched.
-- If a demo user was used in one of YOUR projects (added to a team, assigned an item, ...), it stops
-- and changes nothing, so no real record loses its history.
-- Run database/demo_data.sql again afterwards to get a fresh demo.
-- The sample PDF files stay in UPLOAD_DIR; they are small and harmless.
-- =====================================================================================
USE checklist_mgmt;

DROP PROCEDURE IF EXISTS cms_remove_demo;
DELIMITER //
CREATE PROCEDURE cms_remove_demo()
main: BEGIN
  DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; DROP TABLE IF EXISTS cms_demo_ids; RESIGNAL; END;

  -- a scratch list of the demo rows' ids (removed again at the end)
  DROP TABLE IF EXISTS cms_demo_ids;
  CREATE TABLE cms_demo_ids (kind CHAR(1) NOT NULL, id BIGINT NOT NULL, PRIMARY KEY (kind, id));
  INSERT INTO cms_demo_ids SELECT 'u', id FROM users WHERE email IN ('kiran.kumar@compliancegroup.test', 'priya.sharma@compliancegroup.test', 'rahul.reddy@compliancegroup.test', 'anjali.rao@compliancegroup.test', 'saiteja.goud@compliancegroup.test', 'divya.nair@compliancegroup.test', 'arjun.varma@compliancegroup.test', 'harish.babu@compliancegroup.test', 'lakshmi.prasad@srilakshmitextiles.test', 'imran@hyderabadagrofoods.test');
  INSERT INTO cms_demo_ids SELECT 'p', id FROM projects WHERE project_code IN ('PRJ-2026-1001', 'PRJ-2026-1002', 'PRJ-2026-1003', 'PRJ-2026-1004')
         AND manager_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  INSERT INTO cms_demo_ids SELECT 't', id FROM checklist_templates WHERE name IN ('GST Annual Return (GSTR-9 and 9C)', 'Quarterly TDS Return (24Q and 26Q)', 'GST Registration: Additional Place of Business', 'Annual ROC Filing (AOC-4 and MGT-7)')
         AND created_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  INSERT INTO cms_demo_ids SELECT 'i', id FROM project_checklist_items WHERE project_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p');
  INSERT INTO cms_demo_ids SELECT 'd', id FROM checklist_documents WHERE project_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p');

  IF NOT EXISTS (SELECT 1 FROM cms_demo_ids WHERE kind IN ('u', 'p')) THEN
    DROP TABLE IF EXISTS cms_demo_ids;
    SELECT 'No demo data found. Nothing was changed.' AS message;
    LEAVE main;
  END IF;

  -- Stop if a demo user or template is used outside the demo projects.
  IF EXISTS (SELECT 1 FROM projects WHERE id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'p')
               AND (manager_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR client_user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')
                    OR created_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR archived_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')))
     OR EXISTS (SELECT 1 FROM project_members WHERE project_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'p')
               AND (user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR added_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')))
     OR EXISTS (SELECT 1 FROM project_checklist_items WHERE project_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'p')
               AND (assigned_to IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR assigned_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR reviewed_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')
                    OR created_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR template_id IN (SELECT id FROM cms_demo_ids WHERE kind = 't')))
     OR EXISTS (SELECT 1 FROM checklist_item_assignees WHERE item_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'i')
               AND (user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR assigned_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')))
     OR EXISTS (SELECT 1 FROM checklist_item_comments WHERE item_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'i') AND user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'))
     OR EXISTS (SELECT 1 FROM checklist_item_reviews WHERE item_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'i') AND reviewer_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'))
     OR EXISTS (SELECT 1 FROM checklist_documents WHERE project_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'p') AND created_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'))
     OR EXISTS (SELECT 1 FROM checklist_document_versions WHERE document_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'd') AND uploaded_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'))
     OR EXISTS (SELECT 1 FROM client_calls WHERE (project_id IS NULL OR project_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'p'))
               AND (client_user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR manager_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR uploaded_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')
                    OR draft_edited_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR approved_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')))
     OR EXISTS (SELECT 1 FROM checklist_templates WHERE id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 't') AND created_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'))
     OR EXISTS (SELECT 1 FROM user_status_history WHERE user_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') AND performed_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')) THEN
    DROP TABLE IF EXISTS cms_demo_ids;
    SELECT 'A demo user or demo template is used in your own projects, users or templates. Nothing was removed.' AS message;
    LEAVE main;
  END IF;

  START TRANSACTION;
  DELETE FROM client_document_feedback WHERE document_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'd');
  DELETE FROM client_document_views WHERE document_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'd');
  DELETE FROM checklist_document_versions WHERE document_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'd');
  DELETE FROM checklist_documents WHERE id IN (SELECT id FROM cms_demo_ids WHERE kind = 'd');
  DELETE FROM checklist_item_assignees WHERE item_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'i');
  DELETE FROM checklist_item_comments WHERE item_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'i');
  DELETE FROM checklist_item_reviews WHERE item_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'i');
  DELETE FROM project_checklist_items WHERE id IN (SELECT id FROM cms_demo_ids WHERE kind = 'i');
  DELETE FROM project_members WHERE project_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p');
  DELETE FROM client_calls WHERE project_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p');
  DELETE FROM activity_logs WHERE (entity_type = 'PROJECT' AND entity_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p'))
                               OR user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')
                               OR (entity_type = 'USER' AND entity_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'));
  DELETE FROM audit_logs WHERE project_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p')
                            OR actor_user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')
                            OR (record_type = 'USER' AND record_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'))
                            OR (record_type = 'TEMPLATE' AND record_id IN (SELECT id FROM cms_demo_ids WHERE kind = 't'));
  DELETE FROM projects WHERE id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p');
  DELETE FROM checklist_template_items WHERE template_id IN (SELECT id FROM cms_demo_ids WHERE kind = 't');
  DELETE FROM checklist_template_sections WHERE template_id IN (SELECT id FROM cms_demo_ids WHERE kind = 't');
  DELETE FROM checklist_templates WHERE id IN (SELECT id FROM cms_demo_ids WHERE kind = 't');
  DELETE FROM user_notification_prefs WHERE user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  DELETE FROM password_reset_tokens WHERE user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  DELETE FROM user_status_history WHERE user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  -- id_sequences is left as it is, so the demo Employee IDs are not handed out again
  DELETE FROM employee_id_registry WHERE user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  DELETE FROM users WHERE id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  COMMIT;
  DROP TABLE IF EXISTS cms_demo_ids;
  SELECT 'Demo data removed.' AS message;
END //
DELIMITER ;

CALL cms_remove_demo();
DROP PROCEDURE IF EXISTS cms_remove_demo;
