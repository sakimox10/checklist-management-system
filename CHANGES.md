# CHANGES: Checklist Management System, version 2

This version continues your existing project. Nothing was rebuilt from scratch: the original servlets, DAOs, services,
JSPs, login, roles, Project Activity and data model are all still there, and new work was added next to them.

It was built and tested on a cloud copy of the files you shared. Your Mac project was not touched.

---------------------------------------------------------------------------------------------------
## 1. Upgrade your existing database safely (do this first)

**Never run `database/schema.sql` on your existing database.** It drops every table and is only for new installs.

The only script your existing database needs is `database/migration_v2_checklist_platform.sql`. It:
- only creates new tables (`CREATE TABLE IF NOT EXISTS`) and adds missing columns;
- has no `DROP`, no `DELETE`, and changes existing rows in only two NULL-only ways:
  1. sets the Employee ID counter (`id_sequences`) to one above your highest existing EMP number, and records existing Employee IDs in `employee_id_registry`;
  2. for projects whose `client_user_id` is empty, links the project to the one active client account whose company name matches the project's client name (projects that already have a client account are never changed; if two client accounts share a company, nothing is linked and you choose in the project form);
- can be run more than once (tested: a second run changes nothing).

### Steps on your Mac (Terminal)

```bash
# 0. Stop Tomcat so nothing writes to the database while you upgrade
$TOMCAT_HOME/bin/shutdown.sh        # or: ~/Downloads/apache-tomcat-10.1.63/bin/shutdown.sh

# 1. Back up the whole database (keep this file somewhere safe)
mysqldump -u root -p --routines --single-transaction checklist_mgmt > ~/Desktop/checklist_mgmt_backup_$(date +%Y%m%d_%H%M).sql

# 2. Back up your project folder too
cp -R /Users/saki/Desktop/checklist-management-system /Users/saki/Desktop/checklist-management-system-backup

# 3. Write down today's row counts
mysql -u root -p checklist_mgmt -e "SELECT 'users',COUNT(*) FROM users UNION ALL SELECT 'projects',COUNT(*) FROM projects UNION ALL SELECT 'activity_logs',COUNT(*) FROM activity_logs;"

# 4. Run the migration (from the unzipped project folder)
mysql -u root -p < database/migration_v2_checklist_platform.sql

# 5. Check the counts again: users, projects and activity_logs must be exactly the same as in step 3
mysql -u root -p checklist_mgmt -e "SELECT 'users',COUNT(*) FROM users UNION ALL SELECT 'projects',COUNT(*) FROM projects UNION ALL SELECT 'activity_logs',COUNT(*) FROM activity_logs;"

# 6. Check the new tables exist (17 tables in total)
mysql -u root -p checklist_mgmt -e "SHOW TABLES;"
```

If anything looks wrong, restore the backup:
```bash
mysql -u root -p checklist_mgmt < ~/Desktop/checklist_mgmt_backup_YYYYMMDD_HHMM.sql
```

The earlier migrations you may already have run (`migration_add_client_role.sql`, `migration_archived_projects_metadata.sql`,
`migration_employee_id_correction.sql`, `migration_password_reset_and_employee_id.sql`) are kept unchanged. You do not need to run them
again: migration_v2 adds any of their columns that are missing.

---------------------------------------------------------------------------------------------------
## 2. Put the new code in place

1. Unzip `checklist-management-system-v2.zip` somewhere new (for example `~/Desktop/checklist-management-system-v2`). Don't unzip over your current folder.
2. **Keep your own `src/main/resources/db.properties`.** The one in the zip has the placeholder password `YOUR_MYSQL_PASSWORD`.
   Copy your existing file over it:
   `cp /Users/saki/Desktop/checklist-management-system/src/main/resources/db.properties ~/Desktop/checklist-management-system-v2/src/main/resources/`
3. Files from your Mac folder that were never shared with me (for example `.vscode/`, `.git/`, IDE settings) are not in the zip. Copy them across if you use them.
4. If you changed any file on your Mac after you sent me the project, compare that file with the zip before replacing it (section 6 lists every file this version changed).
5. Optional: `cp config/local.env.example config/local.env` and fill in SMTP and `UPLOAD_DIR` (see section 4).
6. Run `./run.sh` and sign in.

---------------------------------------------------------------------------------------------------
## 3. Time zone note

`db.properties` uses `serverTimezone=UTC`. If your MySQL server runs on India time, new timestamps written by the app and by MySQL's
`NOW()` can show 5 h 30 min apart. Password reset expiry is safe either way (it is computed by MySQL alone). To keep all times consistent,
set `serverTimezone=Asia/Kolkata` in `db.properties` if your MySQL uses the Mac's local time.

---------------------------------------------------------------------------------------------------
## 4. New settings (environment variables, never committed)

| Setting | Needed for | Default |
|---|---|---|
| `UPLOAD_DIR` | Folder for evidence files, outside the web app | `~/checklist-uploads` |
| `SMTP_HOST`, `SMTP_FROM` | Password reset email (both required) | not set: no email is sent, and the page says so |
| `SMTP_PORT` | | 587 |
| `SMTP_USERNAME`, `SMTP_PASSWORD` | SMTP login | none |
| `SMTP_STARTTLS` / `SMTP_SSL` | Encryption | STARTTLS on |
| `APP_BASE_URL` | Address used inside reset emails | `http://localhost:8080/checklist-management-system` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Optional override of db.properties | |

`./run.sh` loads `config/local.env` (git-ignored). Back up `UPLOAD_DIR` together with the database: the database holds the file list,
the folder holds the files.

**Credentials needed for real email:** an SMTP account. For Gmail that means 2-step verification plus an App Password
(SMTP_HOST=smtp.gmail.com, SMTP_PORT=587, SMTP_USERNAME and SMTP_FROM = the Gmail address, SMTP_PASSWORD = the 16-character App Password).
A company mail server works the same way with its own host and login. Email sending was tested with a local test mail server only.

---------------------------------------------------------------------------------------------------
## 5. What was added, by requirement

| Requirement | What you'll find |
|---|---|
| Employee ID rules | Auto EMP001…, unique, never reused (`employee_id_registry`), clear duplicate message |
| User edit rules | Phone and Employee ID editable (department/designation too); name/email/role locked; "No changes detected. Nothing to update." with no DB write or audit; "Changes saved successfully." |
| Deactivation | Three-dot menu, modal, reason of 15+ characters, history in `user_status_history`, Admin-only on the server |
| Client access | Access only through the project's linked client account (`client_user_id`); the old company-name fallback is no longer used for access |
| Checklist templates | Admin › Checklist Templates: sections, steps, priority, evidence required, ordering, activate/deactivate |
| Project checklist | Manager project page › Checklist tab: apply template (once), add custom items, assign, reorder, progress bar |
| Team | Manager adds/removes employees on a project; removal blocked while they hold open work |
| Employee workspace | My Work tabs, My Projects, My Uploads, Employee ID shown |
| Self-selection | "Pick up" uses a conditional UPDATE so only one of two simultaneous claims wins (tested 11 times) |
| Workflow | Open › In Progress › Submitted › Under Review › Changes Requested / Approved › Completed, plus Not Applicable (reason) and reopen |
| Review | Review Queue page; approve or request changes (comment of 10+ characters required); no self-review; AI never approves |
| Documents | Upload, versions, download, visibility; type and size checks; content must match extension; random stored names outside the web app; SHA-256; path traversal blocked; every access checked and audited |
| Client portal | Progress %, item status, timeline, approved and shared documents only; no internal names, comments or reviews |
| Central Audit Logs | Sidebar "Audit Logs" below the main menu and above Profile (Admin, Manager); filters; exactly 10 per page; "Showing 1–10 of N records"; read-only; no secrets logged |
| Project Activity | Unchanged and still written. Old activity was not copied into audit_logs (no duplicated or invented history) |
| Archived Projects | Admin and Manager sidebar link; Project ID, name, client, manager, previous status, archived time, archived by; restore keeps everything |
| Forgot password | Email link for all roles, 15 minutes, single use, SHA-256 hash stored, same answer for known and unknown emails, honest message when SMTP isn't set up. The admin recovery-code flow is retired; its old columns are left in place, untouched |
| Fresh installs | `schema.sql` now builds the full v2 schema (checked identical to an upgraded database) |
| AI suggestions (plan day 13) | **Not built**, waiting for company approval and credentials, as you instructed |

---------------------------------------------------------------------------------------------------
## 6. Files

Your shared files were first combined with the 15 fixes from the earlier code review (see the earlier review notes); those fixes are part of this copy.

### New files
```
CHANGES.md
config/local.env.example
.gitignore
database/migration_v2_checklist_platform.sql
database/sample_checklist_template.sql
database/archive/schema_before_v2.sql              (previous schema.sql, for reference)
src/main/resources/db.properties.example
src/main/java/com/checklist/controller/AdminTemplatesServlet.java
src/main/java/com/checklist/controller/AuditLogsServlet.java
src/main/java/com/checklist/controller/ChecklistServlet.java
src/main/java/com/checklist/controller/ResetPasswordServlet.java
src/main/java/com/checklist/controller/ReviewQueueServlet.java
src/main/java/com/checklist/dao/AuditLogDao.java
src/main/java/com/checklist/dao/ChecklistItemDao.java
src/main/java/com/checklist/dao/DocumentDao.java
src/main/java/com/checklist/dao/JdbcHelper.java
src/main/java/com/checklist/dao/PasswordResetTokenDao.java
src/main/java/com/checklist/dao/ProjectMemberDao.java
src/main/java/com/checklist/dao/TemplateDao.java
src/main/java/com/checklist/dao/UserStatusHistoryDao.java
src/main/java/com/checklist/model/AuditLog.java, ChecklistDocument.java, ChecklistItem.java, ChecklistStatus.java,
    ChecklistTemplate.java, DocumentVersion.java, ItemComment.java, ItemReview.java, TemplateItem.java,
    TemplateSection.java, UserStatusEvent.java
src/main/java/com/checklist/service/AuditService.java, ChecklistService.java, DocumentService.java, MailService.java, TemplateService.java
src/main/java/com/checklist/util/AuditContext.java
src/main/webapp/WEB-INF/views/admin/templates.jsp, admin/template-view.jsp
src/main/webapp/WEB-INF/views/audit-logs.jsp
src/main/webapp/WEB-INF/views/checklist/item.jsp, checklist/documents.jspf
src/main/webapp/WEB-INF/views/common/deactivate-modal.jspf
src/main/webapp/WEB-INF/views/employee/projects.jsp, project-view.jsp, uploads.jsp, item-table.jspf, project-table.jspf
src/main/webapp/WEB-INF/views/manager/reviews.jsp
src/main/webapp/WEB-INF/views/reset-password.jsp
tests/  (test scripts, test mail server, results)
```

### Changed files
```
README.md, run.sh (loads config/local.env), pom.xml (adds Jakarta Mail / Angus Mail 2.0.3)
database/schema.sql (full v2 schema for NEW installs only)
controller: AdminUsersServlet, ClientDashboardServlet, ClientProjectsServlet, EmployeeHomeServlet,
            ForgotPasswordServlet, LogoutServlet, ManagerProjectsServlet
dao: ProjectDao, UserDao        filter: AuthFilter
service: AuthService, PasswordResetService, ProjectService, UserService
views: admin/user-form.jsp, admin/user-view.jsp, admin/users.jsp, client/dashboard.jsp, client/project-view.jsp,
       common/sidebar.jspf, employee/home.jsp, forgot-password.jsp, manager/project-form.jsp, manager/project-view.jsp
assets: css/app.css, js/app.js
```
`RecoveryCodeUtil.java` is still in the project but no longer used.

---------------------------------------------------------------------------------------------------
## 7. Design decisions worth knowing

- Department and designation stay editable (the spec locks only name, email and role).
- A Manager's audit view shows their own actions and records tied to projects they manage.
- Progress % = (Approved + Completed) ÷ (all items − Not Applicable). The client's % counts only items shared with the client.
- Employees can upload evidence only on items they hold while the item is workable; approved or in-review evidence is locked.
- Only Managers/Admins decide whether a document is shared with the client, and the client sees it only after the item is approved.
- Sessions of a user whose password was reset are not ended automatically on other devices (the user is reloaded on every request, so a deactivated user is still blocked at once).

---------------------------------------------------------------------------------------------------
## 8. Test results

See `tests/results/SUMMARY.md`. All suites were run against a MySQL 8 test database rebuilt from your original schema, demo data and
earlier migrations, then upgraded with migration_v2, on Tomcat 10.1.34 and Java 21.
