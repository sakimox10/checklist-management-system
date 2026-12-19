# Test results (last run 2026-12-19, cloud test server)

Environment: Java 21, Apache Tomcat 10.1.34, MySQL 8.0.46, Maven (cloud test machine, not your Mac).
Database: rebuilt for every suite from your original `schema.sql`, `sample_data.sql` and earlier migrations, then upgraded
with `migration_v2_checklist_platform.sql` and `migration_v3_workflow_updates.sql`, so the tests run on the same shape of database you will have.
Each suite drives the real application over HTTP (sign-in, forms with CSRF tokens, uploads, downloads) and checks the database.

| Suite | Checks | Result |
|---|---|---|
| `test_phase_b_users_audit.py`: Employee IDs, user edits, deactivation, Audit Logs | 59 | 59 passed |
| `test_phase_cd_projects_checklist.py`: client isolation, team, templates, claims, workflow, review rules, archive, CSRF, XSS | 81 | 81 passed |
| `test_phase_e_documents.py`: upload rules, storage, versions, download permissions, client access | 51 | 51 passed |
| `test_phase_fg_reviews_reset.py`: Review Queue, client progress, password reset | 46 | 46 passed |
| `test_e2e_all_roles.py`: all four roles end to end | 62 | 62 passed |
| `test_team_picker.py`: Add to team popup | 35 | 35 passed |
| `test_v3_changes.py`: several assignees, auto versions, client Accept / Request changes, status rules, search/filter/sort, Show filter, several templates, spacing | 104 | 104 passed |
| **Total** | **438** | **438 passed, 0 failed** |

Also checked on the test machine:
- Real browser (headless Chrome): filter popup is small, Apply with nothing changed does nothing, count badge, sort, search width about a third,
  status popup only allows next stages, assign and template popups, in-page search/sort/filter (17 of 17 checks).
- Browser sweep of every page for every role, all tabs and open sections: no text, field or button closer than 12 px to its card edge
  (the same sweep finds the old problem when the fix is removed).
- `migration_v3_workflow_updates.sql` run twice on an upgraded copy: users 7, projects 4, activity_logs 5, checklist items unchanged;
  an existing assignee was copied into the new table.
- Without the v3 script the app shows "Database upgrade needed" and recovers after the script runs, without a restart.
- Fresh install with the new `schema.sql` creates the same 20 tables as an upgraded database.
