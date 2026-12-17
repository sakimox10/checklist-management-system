# Test results (last run 2026-12-17, 18:51 UTC)

Environment: Java 21.0.13, Apache Tomcat 10.1.34, MySQL 8.0.46, Maven 3.9.11 (cloud test machine, not your Mac).
Database: rebuilt for every suite from your original `schema.sql`, `sample_data.sql` and earlier migrations, then upgraded
with `migration_v2_checklist_platform.sql`, so the tests run on the same shape of database you have today.
Each suite drives the real application over HTTP (sign-in, forms with CSRF tokens, uploads, downloads) and checks the database.

| Suite | Checks | Result |
|---|---|---|
| `test_phase_b_users_audit.py`: Employee ID rules, user edit rules, deactivation with reason, Audit Logs (10 per page, filters, access) | 59 | 59 passed |
| `test_phase_cd_projects_checklist.py`: client isolation, project team, templates, apply template, simultaneous claims, workflow, review rules, progress, archive, CSRF, XSS, open redirect | 81 | 81 passed |
| `test_phase_e_documents.py`: upload rules (type, size, content vs extension, empty, CSRF), random storage outside web app, versions, download permissions, client access only after approval + sharing, audit | 51 | 51 passed |
| `test_phase_fg_reviews_reset.py`: Review Queue access per role, client progress, Archived Projects, password reset with and without SMTP (local test mail server), hashing, expiry, single use, rate limit, all roles | 46 | 46 passed |
| `test_e2e_all_roles.py`: all four roles sign in, every sidebar page of every role opens, full workflow from template to client download, cross-role blocking, Project Activity kept, audit trail, no data lost | 62 | 62 passed |
| **Total** | **299** | **299 passed, 0 failed** |

Also checked by hand on the test machine:
- `migration_v2_checklist_platform.sql` run twice on the upgraded database: users 7, projects 4, activity_logs 5 before and after.
- New `schema.sql` (fresh install) produces the same tables as an upgraded database; a fresh install with demo data and the example template signs in for all four roles.
- Maven build (`mvn clean package`) succeeds.

Not tested:
- Sending through a real email provider (only a local test mail server). Needs your SMTP credentials.
- Your Mac itself (`./run.sh` on macOS, Safari opening, your real database). Follow CHANGES.md and check after upgrading.
- Browsers: pages were checked through HTTP responses, not clicked through in a real browser.
- AI suggestions: not built (waiting for approval and credentials).

Full output of each suite is in the `.txt` files next to this one.
