# Test results (last run 2026-12-21, cloud test server)

Environment: Java 21, Apache Tomcat 10.1.34, MySQL 8.0.46, Maven (cloud test machine, not your Mac).
Set up like your Mac for v4: MySQL on India time (+05:30), Java on Asia/Kolkata, database URL with `serverTimezone=UTC`.
Database: rebuilt for every suite from your original `schema.sql`, `sample_data.sql` and earlier migrations, then upgraded
with `migration_v2_checklist_platform.sql`, `migration_v3_workflow_updates.sql`, `migration_v4_fixes.sql` and `migration_v5_settings_emails_calls.sql` (v5.1 adds no migration), so the tests run on the same shape of database you will have.
Each suite drives the real application over HTTP (sign-in, forms with CSRF tokens, uploads, downloads) and checks the database.

| Suite | Checks | Result |
|---|---|---|
| `test_phase_b_users_audit.py`: Employee IDs (locked from v4), user edits, deactivation, Audit Logs | 57 | 57 passed |
| `test_phase_cd_projects_checklist.py`: client isolation, team, templates, claims, workflow, review rules, archive, CSRF, XSS | 82 | 82 passed |
| `test_phase_e_documents.py`: upload rules, storage, versions, download permissions, client access | 51 | 51 passed |
| `test_phase_fg_reviews_reset.py`: Review Queue, client progress, password reset | 46 | 46 passed |
| `test_e2e_all_roles.py`: all four roles end to end | 62 | 62 passed |
| `test_team_picker.py`: Add to team popup | 35 | 35 passed |
| `test_v3_changes.py`: several assignees, auto versions, client Accept / Request changes, status rules, search/filter/sort, Show filter, several templates, spacing | 104 | 104 passed |
| `test_v4_fixes.py`: local times, time format, status labels, page bar, locked Employee ID, Users menu, template/step reasons, archive reasons, junk-text check (server and page give the same answer), resubmit needs a new upload, section headings, migration re-run | 85 | 85 passed |
| `test_v5.py`: Settings for each role, password change rules, alert switches, alert emails (local test mail server), Client calls with stand-in Whisper and Ollama (upload rules, transcript, draft with times, failure and Try again, manual draft, approve, add to project, create project with team and workload, restart recovery, recording byte ranges), who can see what (admin read only, other managers, employees only approved text, clients nothing), dashboard count, migration re-run | 166 | 166 passed |
| `test_v5_1.py`: Whisper hint words (default list, own list, off, cut when too long, repeated per part only on new whisper), custom command `{prompt}`, MLX Whisper (model names, option names, hints, label, falls back to normal whisper when missing or failing), "AI not set up" names both programs, docs | 33 | 33 passed |
| **Total** | **721** | **721 passed, 0 failed** |

v5 real browser (headless Chrome, `tests/browser_v5.js`): 20 of 20 passed. Client sees Settings; switches turn off and save; empty password
form stopped in the page; Upload call popup opens and closes; transcript left, draft right; clicking a time marks that line; Approve
confirm popup, Cancel keeps the draft, Approve keeps text typed on screen; read view with time buttons; Create project from the call
fills the form; team picker counts ticks and search narrows it; no script errors.
The real Whisper, MLX Whisper and Llama models were not run on the test machine (stand-ins with the same command line and API were used; MLX's option names were checked against mlx-whisper 0.4.3).

v4 real browser (headless Chrome, `tests/browser_v4.js`): 22 of 22 passed. Users menu View only; Deactivate popup on the user page
refuses "alr thanks" and keyboard mashing inline; template reason popup and the reason shown after; page bar and Go to page
(3, and 999 lands on the last page); archive popup (no reason, Other with junk); Request changes junk check; Submit greyed out
with "Upload a new version before resubmitting."; section headings once, also after sorting; no script errors.

Also checked on the test machine:
- Real browser (headless Chrome): filter popup is small, Apply with nothing changed does nothing, count badge, sort, search width about a third,
  status popup only allows next stages, assign and template popups, in-page search/sort/filter (17 of 17 checks).
- Browser sweep of every page for every role, all tabs and open sections: no text, field or button closer than 12 px to its card edge
  (the same sweep finds the old problem when the fix is removed).
- `migration_v3_workflow_updates.sql` run twice on an upgraded copy: users 7, projects 4, activity_logs 5, checklist items unchanged;
  an existing assignee was copied into the new table.
- Without the v3 script the app shows "Database upgrade needed" and recovers after the script runs, without a restart.
- Fresh install with the new `schema.sql` creates the same 20 tables as an upgraded database.
