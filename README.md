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
- Settings for every role: change password, email alerts on or off (v5)
- Alert emails: work assigned, submitted for review, changes requested, approved, and more (v5, needs SMTP)
- Client calls: upload a call recording, a local AI writes the transcript and a requirements draft, the manager approves it and turns it into a project with a team (v5, needs Whisper and Ollama on the computer)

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
Follow **CHANGES.md**: back up with `mysqldump`, then run the migrations you haven't run yet, in order:
```bash
mysql -u root -p < database/migration_v2_checklist_platform.sql
mysql -u root -p < database/migration_v3_workflow_updates.sql
mysql -u root -p < database/migration_v4_fixes.sql
mysql -u root -p < database/migration_v5_settings_emails_calls.sql
mysql -u root -p < database/fix_v5_2_old_archive_times.sql   # v5.2: old archive times (fixes once, safe to repeat)
```
They only add tables/columns and can be run more than once.
On macOS/Linux, `bash database/v5_2_setup.sh` does the v5.2 step for you: backup to `old-zips/`, the archive time fix and the demo data (see "Demo data").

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
- `APP_BASE_URL`: address used in reset links and alert emails (default `http://localhost:8080/checklist-management-system`).
- `WHISPER_COMMAND`, `WHISPER_MODEL`, `WHISPER_HINTS`, `WHISPER_ENGINE`, `OLLAMA_URL`, `OLLAMA_MODEL` and friends: the local AI for Client calls (see "AI setup" below).

### Email setup (alert emails and Forgot password)
Nothing is emailed until SMTP is set. The app works the same without it; Settings and Forgot password say email isn't set up.
1. For testing with Gmail: turn on 2-Step Verification on the Google account, then create an **App Password** (Google Account > Security > App passwords). Use that 16-character password, not your normal one.
2. In `config/local.env`:
   ```
   SMTP_HOST=smtp.gmail.com
   SMTP_PORT=587
   SMTP_STARTTLS=true
   SMTP_USERNAME=your.address@gmail.com
   SMTP_PASSWORD=your-16-character-app-password
   SMTP_FROM=your.address@gmail.com
   ```
   For the company mail server, ask IT for the SMTP host, port and login and put those in instead.
3. Stop Tomcat and run `./run.sh` again (settings are only read when Tomcat starts).
4. Test: Forgot password with your own address, or assign an item to an employee whose email you can read.

Alerts sent (each person can switch any of them off in Settings):
- Employee: work assigned to me, changes requested on my work, my work approved
- Manager: work submitted for my review, client asked for changes, call draft ready
- Client: a new document is ready to check
- Everyone: a safety email when their password is changed
Nobody gets an email about something they did themselves. Emails go out in the background, so a slow mail server never slows the page.

### AI setup (Client calls)
The Client calls page uses two free AI tools that run **on this computer only**. No recording, transcript or draft is sent to any online service.
- **Whisper** (by OpenAI) turns the recording into text with times. The "small" model is a good balance on a laptop.
- **Llama 3.1 8B** (by Meta), run by **Ollama**, writes the requirements draft from the transcript. It needs about 8 GB of free memory, so a 16 GB Mac is fine.

Without them the app still works: Client calls shows "AI not set up", and managers can upload calls and type the draft themselves.
Anyone who clones the project from GitHub installs these tools on their own computer; they are not part of the project files.

Mac steps (Terminal, with [Homebrew](https://brew.sh) installed):
```bash
brew install ffmpeg                 # Whisper uses it to read audio and video files
brew install openai-whisper         # installs the "whisper" command
brew install ollama                 # or download the Ollama app from ollama.com
brew services start ollama          # or open the Ollama app; it runs at http://localhost:11434
ollama pull llama3.1:8b             # one-time download, about 4.9 GB
```
Check them:
```bash
whisper --help | head -3            # prints usage
ollama list                         # shows llama3.1:8b
```
The first transcription downloads the Whisper "small" model once (about 460 MB). After that, both run offline.

Then restart the app (stop Tomcat, `./run.sh`). Open **Client calls** as a manager: the "AI not set up" note should be gone.
If it isn't, the note says what's missing. Settings in `config/local.env` (all optional):
- `WHISPER_COMMAND`: the whisper program, or its full path if the app can't find it (find it with `which whisper`). Default `whisper`.
- `WHISPER_MODEL`: `tiny`, `base`, `small` (default), `medium`. Bigger is more accurate and slower.
- `WHISPER_LANGUAGE`: such as `en` or `hi`. Empty lets Whisper detect the language.
- `WHISPER_HINTS`: words Whisper should expect, such as PAN card, GST and TDS (see "Hint words" below). Default: a built-in list.
- `WHISPER_ENGINE`: `openai` (default) or `mlx` for the faster MLX Whisper on Apple chips (see below).
- `OLLAMA_URL`: default `http://localhost:11434`.
- `OLLAMA_MODEL`: default `llama3.1:8b`. For a lighter, faster model use `llama3.2:3b` (run `ollama pull llama3.2:3b` first).
- `OLLAMA_NUM_CTX`: how much text Llama reads at once, default 16384 (about an hour of talk). Longer calls are split into parts automatically.
- `AI_TIMEOUT_MINUTES` (default 90), `CALL_MAX_MB` (largest upload, default 300), `AI_ENABLED=false` to switch the AI off.

How long it takes: Whisper "small" can take roughly as long as the call itself on a laptop (less on newer Macs), and the draft a few more minutes. Try `WHISPER_MODEL=base` if it's too slow, or the faster MLX Whisper below.
The page updates by itself; you can leave it and come back. One call is processed at a time.

#### Hint words (so Whisper writes "PAN card", not "PAN cat")
Whisper doesn't know compliance terms, so it can mishear them. The app gives Whisper a short list of words to expect
(its "initial prompt") on every call. Without any setting it uses a built-in list for an Indian compliance firm:
PAN card, Aadhaar, GST, GSTIN, GSTR-1, GSTR-3B, GSTR-9, TDS, TCS, TAN, ITR, Form 16, Form 26AS, ROC, MCA, CIN, DIN, DSC,
AOC-4, MGT-7, MSME, Udyam, EPF, ESIC, professional tax, FSSAI, IEC, LUT, e-way bill, e-invoice, input tax credit, KYC.

To use your own list, put it in `config/local.env` (comma-separated, inside quotes), then stop Tomcat and run `./run.sh`:
```
WHISPER_HINTS="PAN card, GST, GSTIN, TDS, Udyam, client names you hear often"
```
- `WHISPER_HINTS=none` sends no hint words.
- Keep it to about 30 words. Whisper only reads a short prompt, so the app cuts a longer list (about 600 characters).
- Hints make the right spelling more likely; they don't guarantee it. The manager still checks the draft.
- With openai-whisper 20250625 or newer, the hints are repeated for every 30-second part of the call
  (`--carry_initial_prompt`); older versions use them at the start of the call. The app checks this by itself.
- A custom `WHISPER_COMMAND` can use `{prompt}`, for example `... --prompt {prompt}`; with no hints, both words are left out.

#### Faster Whisper on Apple chips (MLX Whisper, optional)
On a Mac with an Apple chip (M1 to M4), [MLX Whisper](https://pypi.org/project/mlx-whisper/) runs Whisper on the Mac's
graphics chip and is usually several times faster than the normal `whisper`. The normal one stays installed as the backup.
```bash
brew install pipx                   # installs pipx (keeps Python tools in their own space)
pipx ensurepath                     # then open a new Terminal window
pipx install mlx-whisper            # installs the "mlx_whisper" command into ~/.local/bin
mlx_whisper --help | head -3        # check: prints usage
```
If `pipx install mlx-whisper` fails on a brand-new Python, try `pipx install --python python3.12 mlx-whisper` (after `brew install python@3.12`).

Then in `config/local.env`:
```
WHISPER_ENGINE=mlx
# optional: WHISPER_MLX_COMMAND=/Users/you/.local/bin/mlx_whisper   (if the app can't find it; run: which mlx_whisper)
# optional: WHISPER_MODEL=turbo   (large-v3-turbo: more accurate, still fast on MLX, about 1.6 GB)
```
Stop Tomcat and run `./run.sh` again. The first call downloads the MLX model once from Hugging Face
(`small` is about 480 MB); after that it runs offline. The draft's "Draft first written by" line then says "MLX Whisper small".

How the app chooses:
- `WHISPER_ENGINE=mlx` and `mlx_whisper` found: MLX Whisper is used, with the same hint words and language.
- `mlx_whisper` not found, or it fails on a call (for example the model couldn't be downloaded): the normal `whisper` is used, so nothing breaks.
- `WHISPER_MODEL` is mapped to the MLX model: `small` -> `mlx-community/whisper-small-mlx`, `base` -> `mlx-community/whisper-base-mlx`,
  `turbo` -> `mlx-community/whisper-large-v3-turbo`. To pick another, set `WHISPER_MLX_MODEL` to its Hugging Face name or a local folder.
- A custom `WHISPER_COMMAND` with `{input}` is always used first (for whisper.cpp or others).

On a server: MLX only works on Apple chips. On a deployed Linux server with an NVIDIA graphics card,
[faster-whisper](https://github.com/SYSTRAN/faster-whisper) (or its `whisper-ctranslate2` command) is the better choice.
Plug it in with a custom `WHISPER_COMMAND` using `{input}`, `{outdir}`, `{model}`, `{language}` and `{prompt}`.

Limitation (worth saying in the demo): even with MLX, an hour-long call can't be turned into text in 1 to 2 minutes on a laptop.
Expect several minutes for the transcript (it depends on the chip and the model), plus a few minutes for Llama to write the draft.
The page updates by itself, so the manager can leave it and come back.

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

## 5. Demo data (v5.2): ready-made demo for showing the app
Plain Indian names and everyday compliance work, so the app looks like a real firm's: 2 clients with 2 projects each,
4 checklist templates, items in every status (two of them overdue), sample PDFs with versions, review comments, client answers,
Project Activity and Audit Logs. Everything is made up: emails end in `.test` (no alert email can reach anyone) and there are
no real PAN, GSTIN, Aadhaar or bank numbers. It only adds rows; your own users and projects are not touched.

**Load it (macOS/Linux, from the project folder):**
```bash
bash database/v5_2_setup.sh               # backup to old-zips/, archive time fix, sample PDFs to UPLOAD_DIR, demo data
bash database/v5_2_setup.sh --remove-demo # backup, then take the demo out again
```
**Windows** (Command Prompt, from the project folder; use your UPLOAD_DIR if you set one):
```bat
mysqldump -u root -p checklist_mgmt > old-zips\db-backup-before-demo.sql
mysql -u root -p checklist_mgmt < database\fix_v5_2_old_archive_times.sql
mkdir "%USERPROFILE%\checklist-uploads"
copy database\demo_files\*.pdf "%USERPROFILE%\checklist-uploads\"
mysql -u root -p checklist_mgmt < database\demo_data.sql
```
Running `demo_data.sql` again does nothing (it says the demo is already there). For a fresh demo:
`demo_data_remove.sql`, then `demo_data.sql` again. The remove script stops without changing anything if a demo person
was used in one of your own projects. `tests/make_demo_data.py` rebuilds the SQL and PDFs if the demo needs changes.

**Demo logins** (all use the password `Demo@2026`):

| Role | Name | Email |
|---|---|---|
| Admin | Kiran Kumar | kiran.kumar@compliancegroup.test |
| Manager | Priya Sharma (manages all 4 projects) | priya.sharma@compliancegroup.test |
| Employee | Rahul Reddy, GST Associate | rahul.reddy@compliancegroup.test |
| Employee | Anjali Rao, Senior Associate, TDS | anjali.rao@compliancegroup.test |
| Employee | Sai Teja Goud, Associate | saiteja.goud@compliancegroup.test |
| Employee | Divya Nair, CS Associate | divya.nair@compliancegroup.test |
| Employee | Arjun Varma, Junior Associate | arjun.varma@compliancegroup.test |
| Employee | Harish Babu (deactivated: left the company) | harish.babu@compliancegroup.test |
| Client | Lakshmi Prasad, Sri Lakshmi Textiles Pvt Ltd | lakshmi.prasad@srilakshmitextiles.test |
| Client | Mohammed Imran, Hyderabad Agro Foods | imran@hyderabadagrofoods.test |

**Projects:**

| Code | Project | Client | Status | Story to show |
|---|---|---|---|---|
| PRJ-2026-1001 | GST Annual Return FY 2025-26 | Sri Lakshmi Textiles | In Progress, due 31 Dec | Approved items, a change request on the GSTR-2B reconciliation (overdue), an item under review, the client asking for March GSTR-1 |
| PRJ-2026-1002 | TDS Return Q3 FY 2026-27 (Oct to Dec) | Sri Lakshmi Textiles | In Progress, due 31 Jan | Vendor payments waiting in the Review Queue |
| PRJ-2026-1003 | GST Registration: Medchal Warehouse | Hyderabad Agro Foods | In Progress, due 10 Jan | Electricity bill v1 sent back, v2 approved; ARN shared and accepted by the client; one step Not Applicable; certificate step overdue |
| PRJ-2026-1004 | Annual ROC Filing FY 2025-26 (AOC-4 and MGT-7) | Hyderabad Agro Foods | Not Started, due 13 Feb | Just set up: first items assigned |

Client calls has no demo entry, because a call needs a real recording: upload a short real call during the demo.
Two items are overdue on purpose; more become overdue as the days pass after 21 Dec 2026.

## 6. Older demo login credentials (local only, from sample_data.sql)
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

### Settings, emails and Client calls (v5)
- Settings for all 4 roles (clients included): change password (current, new, confirm; same password rules; audited) and email alert switches, each role seeing only its own alerts
- Alert emails through SMTP, off until `config/local.env` has SMTP settings; respects each person's switches
- Client calls (Manager menu; Admin can view all, read only): upload a recording (also from a project's Client calls tab), local Whisper transcript with times, Llama draft (summary, requirements, documents the client must provide, dates, open questions, each line linked to its time in the call), edit, approve, then create a project from it (with a team picker showing each employee's other projects and open items) or add it to an existing project
- Employees on the project team see only the approved requirements; clients never see recordings, transcripts or drafts; recordings are kept in `UPLOAD_DIR/calls`
- Manager dashboard: "calls waiting for review" count

### Password reset
- "Forgot password?" emails a one-time link (15 minutes, single use, only a hash stored, older links cancelled, max 3 per 15 minutes per account); same answer whether or not the email has an account

## Known limitations
- The AI for Client calls (Whisper and Ollama) must be installed on the computer; it was tested with stand-in programs, not the real models.
- Emails need SMTP settings; they were tested with a local test mail server, not a real provider.
- "Remember me" remembers the email address only (not an auth token).
- Most lists show all matching records (only Audit Logs are paginated).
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
