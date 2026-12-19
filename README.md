# Checklist Management System
**Compliance & Quality Operations Portal**

A Java 21 / Jakarta Servlets / JSP / MySQL web application (Maven WAR) implementing:
- Login (Admin, Manager, Employee, Client)
- Admin / User Management (incl. Client accounts)
- Manager / Project Management
- Client portal (only projects linked to the client's own account)
- Checklist templates, project checklists, work allocation and self-selection
- Evidence documents with versions, review queue (approve / request changes), client progress portal
- Central Audit Logs, user deactivation history, Employee ID rules
- Email-based password reset for all roles

> **Upgrading an existing installation?** Read `CHANGES.md` first. Never run `database/schema.sql` on a database that holds data.

## Stack
- Frontend: HTML5, CSS3, JavaScript (no frameworks)
- Backend: Java 21, Jakarta Servlets 6, JSP/JSTL
- Database: MySQL 8+
- Build: Maven (WAR)
- Server: Apache Tomcat 10.1+

## Project structure
```
checklist-management-system/
  pom.xml
  database/
    schema.sql
    sample_data.sql
  src/main/java/com/checklist/
    controller/   (Servlets)
    dao/          (JDBC DAOs)
    model/        (Entities/enums)
    service/      (Business logic)
    filter/       (Auth/CSRF)
    util/         (DB, password, validation)
  src/main/resources/
    db.properties
  src/main/webapp/
    assets/css/app.css
    assets/js/app.js
    WEB-INF/views/ (JSPs)
    WEB-INF/web.xml
```

## Prerequisites
### macOS
- Java 21 (Homebrew): `brew install openjdk@21`
- Maven: `brew install maven`
- MySQL: `brew install mysql`
- Tomcat 10.1: download from tomcat.apache.org (or `brew install tomcat@10`)

Ensure Java 21 is on PATH (Homebrew):
```bash
export PATH="/opt/homebrew/opt/openjdk@21/bin:$PATH"
java -version
mvn -v
```

### Windows
- Java 21 JDK (e.g. Eclipse Temurin / Oracle JDK 21) — set `JAVA_HOME` and add `%JAVA_HOME%\bin` to `PATH`
- Apache Maven — add Maven `bin` to `PATH`
- MySQL 8+ (MySQL Server + MySQL Client) — ensure MySQL service is running
- Apache Tomcat 10.1 (zip) — extract to a folder (e.g. `C:\apache-tomcat-10.1.xx`) and set `TOMCAT_HOME`

Verify in a new Command Prompt:
```bat
java -version
mvn -v
mysql --version
echo %TOMCAT_HOME%
```

## 1. Database setup
Start MySQL:
- macOS: `brew services start mysql` (or `mysql.server start`)
- Windows: start the **MySQL** Windows service (Services app) or `net start MySQL80` (service name may vary)

### Existing database (keep your data)
Follow **CHANGES.md**: back up with `mysqldump`, then run only
```bash
mysql -u root -p < database/migration_v2_checklist_platform.sql
```
It only adds tables/columns and can be run more than once.

### New, empty install only
`schema.sql` **drops all application tables**. Use it only for a brand-new database:
```bash
mysql -u root -p < database/schema.sql
mysql -u root -p checklist_mgmt < database/sample_data.sql                  # optional demo users/projects
mysql -u root -p checklist_mgmt < database/migration_v2_checklist_platform.sql
mysql -u root -p checklist_mgmt < database/sample_checklist_template.sql    # optional example template
```
Windows (Command Prompt, from the project folder): same commands with `database\...` paths.

## 2. Configure DB connection
Copy `src/main/resources/db.properties.example` to `src/main/resources/db.properties` (it is kept out of git and out of the zips) and edit it:
```properties
db.url=jdbc:mysql://localhost:3306/checklist_mgmt?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8
db.username=root
db.password=YOUR_MYSQL_PASSWORD
```

You can also override with environment variables (useful for deployment):
- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`

> Do not commit real credentials. `db.properties.example` shows the format.

### Other settings (environment variables)
Copy `config/local.env.example` to `config/local.env` (ignored by Git) and fill in what you need; `./run.sh` loads it before starting Tomcat:
- `UPLOAD_DIR`: folder for uploaded evidence files, outside the web app (default `~/checklist-uploads`). Back it up together with the database.
- `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_FROM`, `SMTP_STARTTLS`: email for password reset. Without `SMTP_HOST` and `SMTP_FROM` no email is sent and the Forgot password page says so.
- `APP_BASE_URL`: address used in reset links (default `http://localhost:8080/checklist-management-system`).

## 3. Build (Maven)
From the project root:
```bash
mvn clean package
```
Output WAR:
`target/checklist-management-system.war`

## 4. Run / deploy (recommended)
### macOS
From the project root:
```bash
./run.sh
```
`run.sh` uses `TOMCAT_HOME` if set, otherwise defaults to `~/Downloads/apache-tomcat-10.1.63`. It checks Java 21/Maven/Tomcat, builds the WAR, deploys it, starts Tomcat only if not already running, waits for the login endpoint, then opens:
- http://localhost:8080/checklist-management-system/login

If startup fails, the script prints the error and Tomcat log tails (it does not open a broken URL).

### Windows
1. Set `TOMCAT_HOME` to your Tomcat 10.1 folder (once):
```bat
setx TOMCAT_HOME "C:\apache-tomcat-10.1.xx"
```
Open a new Command Prompt, then from the project root:
```bat
run.bat
```
`run.bat` checks Java 21/Maven/Tomcat (and warns if MySQL client is missing), builds the WAR, deploys to `%TOMCAT_HOME%\webapps`, starts Tomcat only if port 8080 is not already listening, waits for the login endpoint (HTTP 200/302), then opens the browser. On failure it prints the error and Tomcat log tails.

### Manual deploy (alternative)
```bash
mvn clean package
```
Copy `target/checklist-management-system.war` to your Tomcat `webapps/` folder, start Tomcat if not running (`bin/startup.sh` or `bin\startup.bat`), then open http://localhost:8080/checklist-management-system/login.

## 5. Demo login credentials (local only)
| Role | Email | Password |
|---|---|---|
| Admin | admin@checklist.local | Admin@123 |
| Manager | manager@checklist.local | Manager@123 |
| Employee | employee@checklist.local | Employee@123 |
| Client | client@checklist.local | Client@123 |

Additional demo users (password `Manager@123` / `Employee@123`): `priya.shah@checklist.local`, `maya.lin@checklist.local`, `jordan.lee@checklist.local` (inactive). Demo client (`client@checklist.local`, Northwind Labs) is associated with project PRJ-2026-0001.

**Change/remove demo credentials before any shared deployment.**

## Implemented features
### Login / Security
- Email + password login against MySQL
- PBKDF2-HMAC-SHA256 password hashing (salted, 65536 iterations)
- Role-based redirect (Admin/Manager/Employee)
- Session-based auth, session invalidation on logout, session fixation protection
- Inactive users blocked from login
- CSRF tokens on all state-changing POST forms
- Server-side role/ownership authorization filters (direct URL access blocked)
- Prepared statements for all DB access
- Output escaping in JSP (`c:out`)

### Admin / User Management
- Dashboard with live counts (total/active/inactive/managers/employees) and recent users/activity
- User list with search, role/status filters, sort, and real DB results
- Add user (validation, duplicate email check, password policy, save to DB)
- View user details + activity
- Edit user (update DB, role/status changes)
- Activate/Deactivate (confirmation, DB update, inactive cannot log in; protects last/self admin)
- Profile and Settings pages

### Manager / Project Management
- Dashboard with live project metrics, recent projects, upcoming deadlines, activity
- Project list with search (name/ID), status/priority/date filters, sort, archived view
- Create project (sectioned form, auto unique project code PRJ-YYYY-NNNN, validation, manager ownership)
- Project details page with Overview/Details/Activity tabs
- Edit project (DB update, timestamps, activity log)
- Status change (DB + dashboard/list refresh + activity log)
- Archive/restore (soft-archive, preserved records)
- Manager can only access own projects (server-side enforced); admin may manage/oversee

### Client Portal
- Dedicated client dashboard (welcome, company name, total/active/completed/on-hold counts, recent project updates)
- My Projects list (search/status/sort) and project details (name/ID, description, category, status, priority, timeline, company)
- Access limited to projects associated with the client's own account/company (`client_user_id` or company match)
- Read-only: no create/edit/archive/status change, no internal team/manager/activity details
- Separate client sidebar (Dashboard, My Projects, Profile, Logout); no admin/manager/employee navigation
- Server-side role/ownership enforcement blocks direct URL/ID access to other clients or internal areas

### Checklist work (new)
- Admin: checklist templates with sections and steps (create, edit, reorder, activate/deactivate)
- Manager: project team, apply a template once, add custom items, assign/reassign, reorder, mark Not Applicable (reason), complete
- Employee: My Work (assigned, available, changes requested, submitted, approved, deadlines), My Projects, My Uploads; pick up open items (database-safe against two people claiming at once), start, submit, comment
- Statuses: Open, In Progress, Submitted, Under Review, Changes Requested, Approved, Completed, Not Applicable
- Review Queue (Admin: all projects; Manager: own projects); "Request changes" needs a comment; nobody reviews their own work; nothing is approved automatically
- Evidence documents: PDF, Word, Excel, CSV, text, PNG, JPG up to 10 MB; content checked against the extension; stored outside the web app under random names with SHA-256; versions kept; every upload/download permission-checked and audited
- Client portal: checklist progress, item status, timeline, and only approved documents a manager marked as shareable

### Records
- Project Activity (unchanged) plus Central Audit Logs (Admin: everything; Manager: own actions and projects), 10 per page, read-only
- Deactivation needs a reason (15+ characters); history kept

### Password reset
- "Forgot password?" emails a one-time link (15 minutes, single use, only a hash stored, older links cancelled, max 3 per 15 minutes per account); same answer whether or not the email has an account

## Known limitations
- AI suggestions (plan day 13) are not built; they need company approval and credentials first.
- Password reset email needs SMTP settings; it was tested with a local test mail server, not a real provider.
- "Remember me" remembers the email address only (not an auth token).
- Most lists show all matching records (only Audit Logs are paginated).
- Settings are informational.
- Demo data is clearly seeded by `database/sample_data.sql`.
- Not a certified regulatory system: no FDA, GxP or 21 CFR Part 11 compliance is claimed.

## Tests
`tests/` holds the automated checks used for this version (Python 3 HTTP tests against a running app and a TEST database), and `tests/results/` the output of the last run. `tests/run_all_tests.sh` **drops and recreates the `checklist_mgmt` database**, so only run it on a test machine, never where real data lives.

## VS Code
- Open the folder: `File > Open Folder...` > `checklist-management-system`
- Recommended extensions: "Extension Pack for Java", "Maven for Java", "Tomcat for Java" (Community Server Connectors).
- Run `./run.sh` from the integrated terminal, or use **Terminal > Run Build Task...** / **Command + Shift + B** (runs `./run.sh` via `.vscode/tasks.json`).

## Quick smoke test checklist
1. Start MySQL, load schema+sample data (or run migration), set `db.properties`.
2. `./run.sh` (or `mvn clean package` + deploy) on Tomcat 10.1.
3. Login as admin/manager/employee/client; confirm role redirects.
4. Admin: add/edit/deactivate a user (incl. Client role + company); confirm login blocked when inactive.
5. Manager: create/edit/status-change/archive a project; confirm list/dashboard update and details/activity.
6. Client: sees only own projects; direct URL to other project/admin/manager returns 403.
7. Manager: apply a template, assign an item; Employee: upload evidence and submit; Manager: review in Review Queue; Client: sees progress and the approved document.
8. Confirm `./run.sh` and VS Code Command+Shift+B still start the app.
