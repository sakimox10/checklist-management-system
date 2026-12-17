# Checklist Management System
**Compliance & Quality Operations Portal**

A Java 21 / Jakarta Servlets / JSP / MySQL web application (Maven WAR) implementing:
- Login (Admin, Manager, Employee, Client)
- Admin / User Management (incl. Client accounts)
- Manager / Project Management
- Client portal (own-company projects only)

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

Create schema and load demo data (edit user/password as needed):
```bash
mysql -u root -p < database/schema.sql
mysql -u root -p < database/sample_data.sql
```
Windows (Command Prompt, from the project folder):
```bat
mysql -u root -p < database\schema.sql
mysql -u root -p < database\sample_data.sql
```

This creates database `checklist_mgmt` with demo users and projects.

For an existing database (preserve data), apply the safe migration instead of recreating:
```bash
mysql -u root -p < database/migration_add_client_role.sql
```
Windows:
```bat
mysql -u root -p < database\migration_add_client_role.sql
```

## 2. Configure DB connection
Edit `src/main/resources/db.properties`:
```properties
db.url=jdbc:mysql://localhost:3306/checklist_mgmt?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&useUnicode=true&characterEncoding=UTF-8
db.username=root
db.password=YOUR_MYSQL_PASSWORD
```

You can also override with environment variables (useful for deployment):
- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`

> Do not commit real credentials.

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

## Known limitations / prototype notes
- "Forgot password" is a documented prototype limitation (admin-managed reset). No email/reset token flow.
- "Remember me" remembers the email address only (not an auth token).
- No pagination UI (lists show all matching records; fine for prototype scale).
- Settings are informational (no password change/notification prefs yet).
- No file uploads, checklist workspace, AI, client portal, or reports (out of scope for this phase).
- Demo data is clearly seeded by `database/sample_data.sql`.
- Not a certified regulatory system (no FDA/GxP/21 CFR Part 11 claims).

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
6. Client: sees only own-company projects; direct URL to other project/admin/manager returns 403.
7. Confirm `./run.sh` and VS Code Command+Shift+B still start the app.
