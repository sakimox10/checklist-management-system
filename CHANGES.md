# CHANGES: version 5.2 (21 Dec 2026)

Built on version 5.1. No change to the Java code or pages. Database scripts and docs only.

1. **Demo data** that looks like a real firm's work: `database/demo_data.sql` with sample PDFs in `database/demo_files/`.
   1 admin, 1 manager, 6 employees (1 deactivated), 2 clients with portal logins (Sri Lakshmi Textiles Pvt Ltd,
   Hyderabad Agro Foods), 4 templates (GSTR-9, quarterly TDS, GST additional place of business, ROC AOC-4 and MGT-7) and
   4 projects, 2 per client, with items in every status, versions, reviews, client answers, comments, Project Activity and
   Audit Logs. Password `Demo@2026` for every demo login; list in README, "Demo data". It only adds rows, does nothing when run
   twice, and is all-or-nothing. `database/demo_data_remove.sql` takes it out again (and refuses if a demo person is used in your
   own projects). No Client calls entry, since a call needs a real recording.
2. **Old archive times fixed:** projects archived before v4 showed their archive time 5 h 30 min early.
   `database/fix_v5_2_old_archive_times.sql` moves only archived projects without an archive reason (v4 made the reason
   required, so those are exactly the old ones), keeps "last updated" as it was, and records that it ran so a second run
   changes nothing.
3. **`database/v5_2_setup.sh`** (macOS/Linux) does it all in one go: asks for the MySQL password once, saves a backup to
   `old-zips/`, runs the fix, copies the sample PDFs to your UPLOAD_DIR (from `config/local.env`, default `~/checklist-uploads`)
   and loads the demo. `--remove-demo` takes the demo out again.

Tests: 838 of 838 automated checks pass (721 earlier + 117 new in `tests/test_v5_2.py`), plus 13 real-browser checks of the demo
(`tests/browser_v5_2.js`). Tested on a cloud test server set up like your Mac, not on your Mac itself.

# CHANGES: version 5.1 (21 Dec 2026)

Built on version 5. Only the Client calls transcription changed; nothing else behaves differently. No database change.

1. **Hint words for Whisper** (so it writes "PAN card", not "PAN cat"): a short list of terms is given to Whisper as its
   initial prompt on every call. Built-in list for an Indian compliance firm (PAN card, Aadhaar, GST, GSTIN, GSTR-1, GSTR-3B,
   TDS, TAN, ITR, Form 16, ROC, MCA, DIN, DSC, MSME, Udyam, EPF, ESIC, FSSAI, LUT, e-way bill, KYC and more).
   Change it with `WHISPER_HINTS="..."` in `config/local.env`, or `WHISPER_HINTS=none` to turn it off. With openai-whisper
   20250625 or newer, the words are repeated for every 30-second part of the call (the app checks the version itself).
2. **Faster Whisper on Apple chips (optional):** `WHISPER_ENGINE=mlx` uses MLX Whisper (`pipx install mlx-whisper`), usually
   several times faster on an M-series Mac. Same hint words and language. If it isn't installed, or fails on a call, the normal
   `whisper` is used, so nothing breaks. `WHISPER_MODEL=turbo` picks large-v3-turbo on MLX. The draft's "written by" line
   now says which Whisper made the transcript (for example "MLX Whisper small").
3. **README** ("AI setup"): hint words, MLX install steps, faster-whisper for an NVIDIA server, and the limit that an
   hour-long call can't be transcribed in 1 to 2 minutes on a laptop.

Tests: new `tests/test_v5_1.py` with a stand-in for MLX Whisper (`tests/fake_mlx_whisper.py`); all earlier suites still pass.

# CHANGES: version 5 (21 Dec 2026)

Built on version 4 (the copy installed on your Mac). Nothing was removed. Tested on a cloud test server set up like your
Mac, with stand-in programs for Whisper, Ollama and the mail server, not on your Mac itself.

## What changed
1. **Settings works for all 4 roles** (clients can open it now). Two cards:
   - **Change password:** current password, new password, confirm. Same rules as everywhere (8+ characters, upper, lower,
     number, special). Wrong current password, mismatch, weak or unchanged passwords are refused with a clear message.
     A change is written to Audit Logs (never the password), old emailed reset links stop working, and a safety email goes out.
   - **Email alerts:** on/off switches. Each role sees only its own alerts. All are on until someone turns them off.
   Your details stay on the Profile page.
2. **Alert emails** through the existing mail code (`MailService`), only when SMTP is set in `config/local.env`:
   - Employee: work assigned to me, changes requested on my work (with the comment), my work approved
   - Manager: work submitted for my review, client asked for changes, call draft ready
   - Client: a new document is ready to check
   - Everyone: "your password was changed"
   Nobody is emailed about their own action. Emails go out in the background. Forgot password stays an emailed one-time link.
3. **Client calls** (new item in the Manager menu, `/calls`; Admin sees every call, read only):
   - **Upload call:** client account (or a typed name), call date, optional title, the recording (MP3, M4A, WAV, MP4 and
     other audio/video, up to 300 MB). Also from a project's new **Client calls** tab, so later calls join that project.
   - **The AI, on this computer only:** Whisper ("small") makes the transcript with times; Llama 3.1 8B through Ollama writes
     the draft: summary, requirements, documents the client must provide, dates, open questions, each line with the time
     it came from, like [03:12]. It runs in the background, one call at a time; the page updates by itself.
   - **Open a call:** recording player and transcript on the left (click any time to hear that moment), the editable draft
     on the right. Save draft, then Approve (it can't be changed after approval). If the AI fails, the reason is shown with
     Try again. Without Whisper/Ollama the page says "AI not set up" and you can type the draft yourself.
   - **After approval:** Create project from this call (the form is filled in from the call), or Add to existing project.
   - Statuses: Waiting for AI, Transcribing, Writing draft, Draft ready, Approved, Failed. Recordings are kept.
   - Who sees what: managers (their calls and calls on their projects), admins (all, read only), employees only the approved
     requirements on the project page and only if they're on the team, clients never.
4. **Pick the team when creating a project:** the new-project form has a Team section listing every active employee with
   the other active projects they're on and how many open checklist items they hold. Tick several people. The Add to team
   popup on the Team tab shows the same workload line.
5. **Manager dashboard:** a small "calls waiting for review" count with a link to Client calls. Nothing else changed there.
6. **README:** email setup (Gmail App Password) and AI setup steps for a Mac (ffmpeg, Whisper, Ollama, `ollama pull llama3.1:8b`).

## Database
Run **one new script** on your existing database: `database/migration_v5_settings_emails_calls.sql` (after v4).
It only adds two tables: `user_notification_prefs` (alert switches) and `client_calls` (recordings, transcripts, drafts).
No DROP, no DELETE, no ALTER; safe to run twice (tested). If you forget it, the "Database upgrade needed" page appears.

## Tests (cloud test server)
All earlier checks still pass, plus `tests/test_v5.py` (Settings for each role, password rules, alert switches and emails,
Client calls with stand-in Whisper/Ollama: upload, transcript, draft, failure and Try again, approve, create project with
team, add to project, recording playback with byte ranges, and who can see what). See `tests/results/SUMMARY.md`.
The real Whisper and Llama were not run here (too large for the test server); test them on your Mac after the setup steps.

---------------------------------------------------------------------------------------------------

# CHANGES: version 4 (19 Dec 2026)

Built on version 3 (the copy you installed and pushed today). Nothing was removed. Tested on a cloud test server set up like
your Mac (MySQL on India time, Java on Asia/Kolkata, `serverTimezone=UTC` in the database URL), not on your Mac itself.

## What changed
1. **Times are right (no more 5 h 30 min ahead).** Cause: `db.properties` says `serverTimezone=UTC`, but MySQL on your Mac
   runs on India time, so the driver read every saved time as UTC and then added 5:30. The app now tells the driver to use
   this computer's time zone (`DbUtil.withAppTimeZone`, it replaces `serverTimezone` in the URL), so you don't need to edit
   your `db.properties`. Stored data is not changed. To force a zone, add `db.timeZone=Asia/Kolkata` to `db.properties`.
   One small leftover: projects archived *before* v4 saved their archive time from Java, so those old archive times show
   5:30 too early. New archives use the database clock like everything else.
2. **Readable times everywhere:** "19 Dec, 4:50 PM" (the year is added for other years), dates as "31 Dec 2026".
   One formatter (`util/Dates.java`, used in pages as `cms:when(...)`).
3. **One spelling for statuses:** "In Progress", never "IN_PROGRESS" or "IN PROGRESS", in activity, dashboards and Audit Logs
   (`util/Labels.java`). Older activity lines written with codes are shown with labels too; names typed in capitals are left alone.
4. **Page bar** (one shared tag `WEB-INF/tags/pager.tag`): First, Previous, page 1 and the last page always shown with two pages
   either side (1 … 11 12 13 14 15 … 19), Next, Last, and a small "Go to page" box (type a number, press Enter).
   Audit Logs is the only list that is split into pages today; any new paged list can reuse the tag.
5. **Employee ID is locked** on Admin > Edit user, like name, email and role. The server refuses a change. IDs are still given
   automatically (EMP001, EMP002 ...) and never reused.
6. **Users page:** the three-dot menu has **View** only. Edit and Deactivate (or Activate) are buttons at the top right of the
   user's page. Deactivation keeps its reason popup and history.
7. **Templates:** deactivating a template or a single step opens a reason popup. The reason is saved, shown on the template
   page (when and by whom) and in Audit Logs. Activating again clears it from the page; Audit Logs keeps the history.
8. **Archive project** opens a popup with a required reason: Completed, Cancelled by client, On hold for a long time,
   Contract ended, Duplicate or created by mistake, Merged into another project, Other (Other needs a comment).
   Blocked in the page and on the server without a reason, or with Other and a blank or junk comment. The reason is saved
   with the project, shown on Archived Projects and the project page, and in Audit Logs. Restore clears it.
9. **Junk-text check** on every reason and comment box (user, template and step deactivation, archive Other, manager and client
   Request changes). One rule set on the server (`util/TextCheck.java`) and the same in the page (`CmsText` in `app.js`):
   at least 15 characters, at least 3 real words separated by spaces, no word longer than 20 letters, longer words need a vowel,
   no letter repeated 3 or more times in a row. Short abbreviations like GST or PAN are fine. "alr thanks" and keyboard mashing
   are refused with a clear message under the box. Polite non-changes that are long enough can still pass (question for your mentor).
10. **Resubmit bug fixed:** after Request changes (manager, or client on a shared document) the employee must upload a new
    document or version before Submit for review works. The server answers "Upload a new version before resubmitting." and
    the item page shows that line with the Submit button greyed out.
11. **Checklist sections show once** as a heading row with their items under it: employee project page, manager project
    Checklist tab and the client's checklist. Search, filter and sort keep the headings (sorting happens inside each section).
    Lists that mix several projects (My Work, Review Queue) keep the small section label on each row.

## Database
Run **one new script** on your existing database: `database/migration_v4_fixes.sql` (after v3).
It only adds columns (`projects.archive_reason`, `projects.archive_comment`, `deactivation_reason/at/by` on templates and template
steps, `project_checklist_items.needs_new_version`) and marks items that were already sent back with Request changes and not
re-uploaded since. No DROP, no DELETE; safe to run twice (tested). If you forget it, the "Database upgrade needed" page appears.

## Tests (cloud test server)
522 of 522 automated checks pass (437 earlier checks, updated where v4 changes the rules, plus 85 new in `tests/test_v4_fixes.py`),
and 22 real-browser checks of the new popups, inline messages, page bar and section headings. See `tests/results/SUMMARY.md`.

---------------------------------------------------------------------------------------------------

# CHANGES: version 3 (19 Dec 2026)

Built on top of version 2 and the fixes from 18 Dec (Projects menu View only, "No changes detected", Add to team popup,
employee Upload popup). Nothing was removed. Tested on a cloud test server, not on your Mac.

## What changed
1. **Several employees on one checklist item.** Manager > project > Checklist > Assign (or Change) opens a tick list of the team.
   Any assigned person can start, upload and submit. Unticking everyone returns the item to Open. Self pick-up still works.
2. **Automatic versions.** After the reviewer asks for changes, the next upload becomes v2, v3 ... of the same document
   (the upload popup and item page pre-select it; "A new, separate document" is still possible). Older versions stay downloadable.
   **Client answers:** on the client's project page each shared document has **Accept** and **Request changes** (comment required).
   Both buttons only work after the client has opened that version. The manager sees "Client accepted" / "Client requested changes"
   (with the comment) in the project Checklist and in a new "Client answers" section of the Review Queue, and can upload the next
   version even on an approved item. A new version goes back to the client for a new answer.
3. **Search, filter and sort on every list**, built once (`WEB-INF/tags/listtools.tag`, `filter.tag`, `app.css`, `app.js`) and reused:
   a short search box, a filter icon (small popup, one dropdown per field, Apply with nothing changed does nothing, the icon shows
   how many filters are on) and a sort icon (Newest first, Oldest first, Name A to Z, Name Z to A).
4. **Project status:** one status button; its popup shows Not Started → In Progress → On Hold → Completed, with Cancelled aside.
   Only the allowed next stages can be clicked, and the server enforces the same rules (also on the Edit project form).
   Completed and Cancelled are final.
5. **Projects page:** the Active / Archived / All tabs are gone; use the filter's **Show** dropdown (default Active).
   The Archived Projects menu item still works and restore is unchanged.
6. **Spacing:** content inside tabbed cards (Checklist, Team, My Work) no longer touches the card's left edge; all list toolbars
   use the same padding as cards. Every page was checked in a real browser.
7. **Add from template:** pick several templates at once (already-added ones are greyed out), one due date for all.

## Database
Run **one new script** on your existing database: `database/migration_v3_workflow_updates.sql`.
It only creates 3 new tables (`checklist_item_assignees`, `client_document_views`, `client_document_feedback`) and copies each
item's current assignee into the first one. No DROP, no DELETE; it can be run twice safely. If you forget it, the app shows a
"Database upgrade needed" page instead of errors, and recovers by itself once the script has run (no restart).
New installs use `schema.sql` as before (never on an existing database).

## Tests (cloud test server)
438 of 438 automated checks pass (334 existing + 104 new in `tests/test_v3_changes.py`), plus 17 real-browser checks and a
browser sweep of every page for each role. See `tests/results/SUMMARY.md`.

---------------------------------------------------------------------------------------------------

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
### If a page says "Database upgrade needed" or "The app can't reach the database"
The app now checks the database when it starts and on each request until everything is in place. Instead of a generic error page you get a page that says what is wrong:
- **Database upgrade needed**: lists the missing tables or columns. Run step 4 above (`migration_v2_checklist_platform.sql`, never `schema.sql`), then reload the page. No restart needed.
- **The app can't reach the database**: MySQL is stopped, or the password/URL in `db.properties` (or `config/local.env`) is wrong.

### After updating, if a button does nothing
Stylesheet and script links now carry a version (`app.js?v=...`) that changes each time Tomcat starts, so browsers load the new files. If you still see old behaviour once, do a hard reload (Safari: Option+Cmd+R).

## 6. Files

Your shared files were first combined with the 15 fixes from the earlier code review (see the earlier review notes); those fixes are part of this copy.

### New files
- `src/main/java/com/checklist/util/SchemaCheck.java`, `filter/SchemaGuardFilter.java`, `util/AppStartupListener.java`, `WEB-INF/views/setup-required.jsp`: setup check page and asset version
- `tests/test_browser_deactivate.py`: real-browser test of Deactivate (Playwright)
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
- `WEB-INF/web.xml`: setup check filter runs first
- every JSP that loads `app.css`/`app.js`: links carry `?v=` so cached copies are replaced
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
