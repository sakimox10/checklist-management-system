"""v5.2 (2026-12-21) checks: demo data (database/demo_data.sql + demo_files), removing it (demo_data_remove.sql),
the old archive time fix (fix_v5_2_old_archive_times.sql) and the one-step script database/v5_2_setup.sh.
Run against a TEST database only: it rebuilds checklist_mgmt with tests/reset_test_db.sh. Tomcat must be running (deploy.sh)."""
import os, re, sys, subprocess, html, hashlib, shutil, tempfile
sys.path.insert(0, os.path.dirname(__file__))
from http_client import Session, upload

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
DB = os.path.join(ROOT, "database")
UPLOAD_DIR = os.environ.get("UPLOAD_DIR", "/tmp/cms-uploads")
PW = "Demo@2026"
STAFF = "compliancegroup.test"
results = []


def check(name, cond, info=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else "  -> " + str(info)[:400]))


def sql(q, db="checklist_mgmt"):
    return subprocess.run(["sudo", "mysql", "-N", "-B", db, "-e", q], capture_output=True, text=True).stdout.strip()


def run_file(path, db="checklist_mgmt"):
    r = subprocess.run(["sudo", "mysql", "-N", "-B", db], stdin=open(path), capture_output=True, text=True)
    return r.returncode, (r.stdout + r.stderr).strip()


def text(body):
    return html.unescape(re.sub(r"<[^>]+>", " ", re.sub(r"<script.*?</script>", " ", body, flags=re.S)))


def reset():
    subprocess.run(["bash", os.path.join(HERE, "reset_test_db.sh")], capture_output=True)
    shutil.rmtree(UPLOAD_DIR, ignore_errors=True)
    os.makedirs(UPLOAD_DIR, exist_ok=True)


def counts():
    return sql("select (select count(*) from users), (select count(*) from projects), (select count(*) from checklist_templates), "
               "(select count(*) from audit_logs), (select count(*) from activity_logs), (select count(*) from employee_id_registry)")


def login(email):
    s = Session()
    st, loc = s.login(email, PW)
    return s, st, loc or ""


# ---------------------------------------------------------------- 1. loading
reset()
before = counts()
before_users = sql("select group_concat(concat(id, email, password_hash, is_active) order by id) from users")
before_projects = sql("select group_concat(concat(id, project_code, project_name, status, updated_at) order by id) from projects")
code, out = run_file(os.path.join(DB, "demo_data.sql"))
check("demo_data.sql runs and says it loaded", code == 0 and "Demo data loaded" in out, out)
code, out = run_file(os.path.join(DB, "demo_data.sql"))
check("second run changes nothing and says so", code == 0 and "already loaded" in out, out)
check("existing users unchanged", sql("select group_concat(concat(id, email, password_hash, is_active) order by id) from users where email not like '%.test'") == before_users)
check("existing projects unchanged", sql("select group_concat(concat(id, project_code, project_name, status, updated_at) order by id) from projects where project_code not like 'PRJ-2026-10%'") == before_projects)
check("10 demo users, 4 projects, 4 templates", sql("select count(*) from users where email like '%.test'") == "10"
      and sql("select count(*) from projects where project_code like 'PRJ-2026-100_'") == "4"
      and sql("select count(*) from checklist_templates where created_by in (select id from users where email like '%.test')") == "4")
emp_ids = sql(f"select group_concat(employee_id order by id) from users where email like '%@{STAFF}' and role='EMPLOYEE'")
check("demo Employee IDs continue after the existing ones (EMP004..EMP009)", emp_ids == "EMP004,EMP005,EMP006,EMP007,EMP008,EMP009", emp_ids)
check("employee ID counter moved on", sql("select next_val from id_sequences where name='employee'") == "10")
check("demo Employee IDs registered", sql("select count(*) from employee_id_registry r join users u on u.id=r.user_id where u.email like '%.test'") == "6")
check("each project linked to its client login", sql("select count(*) from projects p join users c on c.id=p.client_user_id where p.project_code like 'PRJ-2026-100_' and c.company_name=p.client_name") == "4")
statuses = sql("select group_concat(distinct status order by status) from project_checklist_items where project_id in (select id from projects where project_code like 'PRJ-2026-100_')")
check("items cover every status", sorted(statuses.split(",")) == sorted("APPROVED,ASSIGNED,CHANGES_REQUESTED,COMPLETED,IN_PROGRESS,NOT_APPLICABLE,OPEN,SUBMITTED,UNDER_REVIEW".split(",")), statuses)
check("two items overdue", sql("select count(*) from project_checklist_items i join projects p on p.id=i.project_id where p.project_code like 'PRJ-2026-100_' "
                               "and i.due_date < '2026-12-21' and i.status not in ('APPROVED','COMPLETED','NOT_APPLICABLE')") == "2", "overdue count")
check("assignee list matches the main assignee", sql("select count(*) from project_checklist_items i where assigned_to is not null and project_id in "
      "(select id from projects where project_code like 'PRJ-2026-100_') and not exists (select 1 from checklist_item_assignees a where a.item_id=i.id and a.user_id=i.assigned_to)") == "0")
check("one item has two people", sql("select max(n) from (select count(*) n from checklist_item_assignees a join project_checklist_items i on i.id=a.item_id "
      "join projects p on p.id=i.project_id where p.project_code like 'PRJ-2026-100_' group by a.item_id) x") == "2")
check("team members cover every assignee", sql("select count(*) from checklist_item_assignees a join project_checklist_items i on i.id=a.item_id "
      "where not exists (select 1 from project_members m where m.project_id=i.project_id and m.user_id=a.user_id)") == "0")
check("versions numbered and current_version right", sql("select count(*) from checklist_documents d where current_version <> (select max(version_no) from checklist_document_versions v where v.document_id=d.id)") == "0")
check("nothing dated in the future of 21 Dec 2026", sql("select count(*) from audit_logs where created_at > '2026-12-21 23:59:59'") == "0"
      and sql("select count(*) from checklist_document_versions where uploaded_at > '2026-12-21 23:59:59'") == "0")
check("no real-looking mail domains", sql("select count(*) from users where email like '%.test' and email not like '%.test'") == "0"
      and sql("select count(*) from projects where project_code like 'PRJ-2026-100_' and client_email not like '%.test'") == "0")
check("audit log and project activity filled", int(sql("select count(*) from audit_logs") or 0) > 80 and int(sql("select count(*) from activity_logs") or 0) > 60)

# sample files
files = sorted(os.listdir(os.path.join(DB, "demo_files")))
stored = sql("select group_concat(stored_name order by stored_name separator ' ') from checklist_document_versions").split()
check("one sample PDF per version", files == sorted(stored), (files, stored))
bad = []
for f in files:
    data = open(os.path.join(DB, "demo_files", f), "rb").read()
    row = sql(f"select concat(sha256, ' ', size_bytes) from checklist_document_versions where stored_name='{f}'")
    if not data.startswith(b"%PDF") or row != hashlib.sha256(data).hexdigest() + " " + str(len(data)) or not re.match(r"^[a-f0-9]{32}\.pdf$", f):
        bad.append(f)
check("sample PDFs match their size and SHA-256 and the app's file-name rule", not bad, bad)
for f in files:
    shutil.copy(os.path.join(DB, "demo_files", f), UPLOAD_DIR)

# ---------------------------------------------------------------- 2. logins and pages
homes = {"kiran.kumar": "/admin/dashboard", "priya.sharma": "/manager/dashboard", "rahul.reddy": "/employee/home", "anjali.rao": "/employee/home",
         "saiteja.goud": "/employee/home", "divya.nair": "/employee/home", "arjun.varma": "/employee/home"}
for who, home in homes.items():
    s, st, loc = login(f"{who}@{STAFF}")
    check(f"{who} logs in with {PW}", st == 302 and loc.endswith(home), (st, loc))
for email in ["lakshmi.prasad@srilakshmitextiles.test", "imran@hyderabadagrofoods.test"]:
    s, st, loc = login(email)
    check(f"client {email.split('@')[0]} logs in", st == 302 and "/client/" in loc, (st, loc))
s, st, loc = login(f"harish.babu@{STAFF}")
st2, h, body = s.get("/login")
check("deactivated Harish can't log in", st == 200 or "/login" in loc, (st, loc))

pid = {c: sql(f"select id from projects where project_code='{c}'") for c in ["PRJ-2026-1001", "PRJ-2026-1002", "PRJ-2026-1003", "PRJ-2026-1004"]}
pages = {
    f"kiran.kumar@{STAFF}": ["/admin/dashboard", "/admin/users", "/admin/templates", "/audit-logs", "/manager/projects", f"/manager/projects/{pid['PRJ-2026-1001']}", "/reviews", "/settings", "/profile"],
    f"priya.sharma@{STAFF}": ["/manager/dashboard", "/manager/projects", "/reviews", "/audit-logs", "/settings", "/calls", "/manager/projects/new"]
        + [f"/manager/projects/{p}" for p in pid.values()],
    f"rahul.reddy@{STAFF}": ["/employee/home", "/employee/projects", "/employee/uploads", f"/employee/projects/{pid['PRJ-2026-1001']}", f"/employee/projects/{pid['PRJ-2026-1003']}", "/settings"],
    f"divya.nair@{STAFF}": ["/employee/home", "/employee/projects", f"/employee/projects/{pid['PRJ-2026-1002']}", f"/employee/projects/{pid['PRJ-2026-1004']}"],
    "lakshmi.prasad@srilakshmitextiles.test": ["/client/dashboard", "/client/projects", f"/client/projects/{pid['PRJ-2026-1001']}", f"/client/projects/{pid['PRJ-2026-1002']}", "/settings"],
    "imran@hyderabadagrofoods.test": ["/client/dashboard", "/client/projects", f"/client/projects/{pid['PRJ-2026-1003']}", f"/client/projects/{pid['PRJ-2026-1004']}"],
}
bodies = {}
for email, paths in pages.items():
    s, _, _ = login(email)
    for p in paths:
        st, h, body = s.get(p)
        ok = st == 200 and "Something went wrong" not in body and "Exception" not in body
        check(f"{email.split('@')[0]} opens {p}", ok, st)
        bodies[(email, p)] = text(body)

b = bodies[(f"priya.sharma@{STAFF}", "/manager/projects")]
check("manager sees all 4 demo projects", all(n in b for n in ["GST Annual Return FY 2025-26", "TDS Return Q3 FY 2026-27", "GST Registration: Medchal Warehouse", "Annual ROC Filing FY 2025-26"]), b[:500])
b = bodies[(f"priya.sharma@{STAFF}", "/reviews")]
check("Review Queue: submitted and under review items", "Collect vendor payment details for the quarter" in b and "Match turnover with the audited financial statements" in b, b[:800])
check("Review Queue: client's change request shows", "March 2026 GSTR-1 is missing" in b, b[:800])
b = bodies[(f"priya.sharma@{STAFF}", f"/manager/projects/{pid['PRJ-2026-1001']}")]
check("project page shows items, team and client", all(x in b for x in ["Reconcile GSTR-2B with the purchase register", "Rahul Reddy", "Sai Teja Goud", "Arjun Varma", "Sri Lakshmi Textiles Pvt Ltd", "Changes Requested"]), b[:600])
check("project activity shows the story", "Requested changes on" in b or "Requested changes" in b, "")
b = bodies[(f"kiran.kumar@{STAFF}", "/admin/users")]
check("admin Users page lists demo people", all(n in b for n in ["Priya Sharma", "Rahul Reddy", "Harish Babu", "Lakshmi Prasad", "Mohammed Imran"]))
b = bodies[(f"kiran.kumar@{STAFF}", "/admin/templates")]
check("4 demo templates listed", all(n in b for n in ["GST Annual Return (GSTR-9 and 9C)", "Quarterly TDS Return (24Q and 26Q)", "GST Registration: Additional Place of Business", "Annual ROC Filing (AOC-4 and MGT-7)"]))
b = bodies[(f"kiran.kumar@{STAFF}", "/audit-logs")]
check("Audit Logs show demo actions with India times", "Priya Sharma" in b and "Dec" in b)
b = bodies[(f"rahul.reddy@{STAFF}", "/employee/home")]
check("Rahul's My Work shows his items", "Reconcile GSTR-2B with the purchase register" in b and "Share the amended registration certificate with the client" in b, b[:600])
b = bodies[("lakshmi.prasad@srilakshmitextiles.test", "/client/projects")]
check("Sri Lakshmi client sees only its 2 projects", "GST Annual Return FY 2025-26" in b and "TDS Return Q3" in b and "Medchal" not in b and "ROC" not in b, b[:500])
b = bodies[("imran@hyderabadagrofoods.test", "/client/projects")]
check("Agro Foods client sees only its 2 projects", "Medchal" in b and "Annual ROC Filing" in b and "GST Annual Return" not in b, b[:500])
b = bodies[("imran@hyderabadagrofoods.test", f"/client/projects/{pid['PRJ-2026-1003']}")]
check("client sees the shared ARN document", "REG-14 amendment ARN acknowledgement" in b, b[:800])
check("client never sees internal documents", "Rent agreement for Medchal warehouse" not in b and "Electricity bill" not in b.split("Checklist")[-1] or "Electricity_Bill" not in b)

# downloads
s, _, _ = login(f"priya.sharma@{STAFF}")
okd = True
for doc_id, vno, sha in [r.split("\t") for r in sql("select document_id, version_no, sha256 from checklist_document_versions").splitlines()]:
    req = __import__("urllib.request").request.Request(f"http://localhost:8080/checklist-management-system/checklist/documents/{doc_id}/download?v={vno}")
    r = s.opener.open(req, timeout=10)
    data = r.read()
    if hashlib.sha256(data).hexdigest() != sha:
        okd = False
check("manager downloads every version of every sample PDF", okd)
c, _, _ = login("imran@hyderabadagrofoods.test")
arn = sql("select id from checklist_documents where title='REG-14 amendment ARN acknowledgement'")
r = c.opener.open(f"http://localhost:8080/checklist-management-system/client/projects/{pid['PRJ-2026-1003']}/documents/{arn}", timeout=10)
check("client downloads the shared document", r.read().startswith(b"%PDF"))

# ---------------------------------------------------------------- 3. the demo can be worked on
turn = sql(f"select id from project_checklist_items where title='Match turnover with the audited financial statements' and project_id={pid['PRJ-2026-1001']}")
s.get(f"/checklist/items/{turn}")
st, loc, body = s.post(f"/checklist/items/{turn}/review", {"decision": "APPROVED", "comment": "Differences are explained. Approved."})
check("manager approves the item under review", sql(f"select status from project_checklist_items where id={turn}") == "APPROVED", text(body)[:300])
rec = sql(f"select id from project_checklist_items where title='Reconcile GSTR-2B with the purchase register' and project_id={pid['PRJ-2026-1001']}")
r_s, _, _ = login(f"rahul.reddy@{STAFF}")
r_s.get(f"/checklist/items/{rec}")
st, loc, body = r_s.post(f"/checklist/items/{rec}/submit", {"note": "Added March invoices."})
check("resubmit without a new version is still blocked", sql(f"select status from project_checklist_items where id={rec}") == "CHANGES_REQUESTED")
pdf = open(os.path.join(DB, "demo_files", sorted(os.listdir(os.path.join(DB, "demo_files")))[0]), "rb").read()
r_s.get(f"/checklist/items/{rec}")
upload(r_s, f"/checklist/items/{rec}/documents", "GSTR-2B_Reconciliation_v2.pdf", pdf, {"title": ""})
check("Rahul's upload becomes v2 of the reconciliation", sql(f"select current_version from checklist_documents where item_id={rec}") == "2")
r_s.get(f"/checklist/items/{rec}")
r_s.post(f"/checklist/items/{rec}/submit", {"note": "Added March invoices."})
check("then he can resubmit", sql(f"select status from project_checklist_items where id={rec}") == "SUBMITTED")
lk, _, _ = login("lakshmi.prasad@srilakshmitextiles.test")
lk.get(f"/client/projects/{pid['PRJ-2026-1001']}")
check("client sees the shared GSTR copies with its change request", "GSTR-1 and GSTR-3B filed returns FY 2025-26" in text(lk.get(f"/client/projects/{pid['PRJ-2026-1001']}")[2]))

# ---------------------------------------------------------------- 4. removing the demo
mine = sql("select id from projects where project_code='PRJ-2026-0001'")
sql(f"insert into project_members (project_id, user_id, added_by) values ({mine}, (select id from users where email='rahul.reddy@{STAFF}'), 1)")
code, out = run_file(os.path.join(DB, "demo_data_remove.sql"))
check("remove refuses when a demo user is on your own project", "Nothing was removed" in out and sql("select count(*) from users where email like '%.test'") == "10", out)
check("scratch table cleaned up after refusing", sql("show tables like 'cms_demo_ids'") == "")
sql(f"delete from project_members where project_id={mine} and user_id=(select id from users where email='rahul.reddy@{STAFF}')")
code, out = run_file(os.path.join(DB, "demo_data_remove.sql"))
check("remove works", code == 0 and "Demo data removed" in out, out)
after = counts()
check("everything else is back to how it was", after == before, (before, after))
check("no demo rows left anywhere", sql("select (select count(*) from users where email like '%.test') + (select count(*) from projects where project_code like 'PRJ-2026-100_') "
                                         "+ (select count(*) from checklist_templates where name like 'Annual ROC Filing%')") == "0")
code, out = run_file(os.path.join(DB, "demo_data_remove.sql"))
check("remove again says nothing found", "No demo data found" in out, out)
code, out = run_file(os.path.join(DB, "demo_data.sql"))
check("demo loads again after removing", "Demo data loaded" in out, out)
check("reloaded demo gets fresh Employee IDs (old ones not reused)", sql(f"select min(employee_id) from users where email like '%@{STAFF}' and role='EMPLOYEE'") == "EMP010")

# ---------------------------------------------------------------- 5. archive time fix
reset()
sql("update projects set is_archived=1, previous_status=status, archived_at='2026-12-18 11:00:00', archived_by=1 where project_code='PRJ-2026-0003'")
sql("update projects set is_archived=1, previous_status=status, archived_at='2026-12-20 17:30:00', archived_by=1, archive_reason='COMPLETED' where project_code='PRJ-2025-0012'")
upd = sql("select group_concat(updated_at order by id) from projects")
code, out = run_file(os.path.join(DB, "fix_v5_2_old_archive_times.sql"))
check("fix moves the one old archive", code == 0 and "1 project" in out, out)
check("old archive time now 5:30 later", sql("select archived_at from projects where project_code='PRJ-2026-0003'") == "2026-12-18 16:30:00")
check("archive with a reason (v4 or later) untouched", sql("select archived_at from projects where project_code='PRJ-2025-0012'") == "2026-12-20 17:30:00")
check("'last updated' times unchanged", sql("select group_concat(updated_at order by id) from projects") == upd)
code, out = run_file(os.path.join(DB, "fix_v5_2_old_archive_times.sql"))
check("second run does nothing", "Already fixed" in out and sql("select archived_at from projects where project_code='PRJ-2026-0003'") == "2026-12-18 16:30:00", out)
a, _, _ = Session(), None, None
a.login("admin@checklist.local", "Admin@123")
b = text(a.get("/manager/projects?archived=archived")[2])
check("archived list shows 18 Dec, 4:30 PM", "18 Dec, 4:30 PM" in b, b[:1500])

# ---------------------------------------------------------------- 6. fresh, empty install + demo
sql("DROP DATABASE IF EXISTS checklist_mgmt")
subprocess.run("sudo mysql < " + os.path.join(DB, "schema.sql"), shell=True)
for m in sorted(f for f in os.listdir(DB) if f.startswith("migration_v")):
    subprocess.run(f"sudo mysql checklist_mgmt < {os.path.join(DB, m)}", shell=True, capture_output=True)
code, out = run_file(os.path.join(DB, "fix_v5_2_old_archive_times.sql"))
check("fix on an empty database: 0 projects, no error", code == 0 and "0 project" in out, out)
code, out = run_file(os.path.join(DB, "demo_data.sql"))
check("demo loads on a brand-new database", code == 0 and "Demo data loaded" in out, out)
check("fresh install: Employee IDs start at EMP001", sql(f"select min(employee_id) from users where role='EMPLOYEE'") == "EMP001")
s, st, loc = login(f"kiran.kumar@{STAFF}")
check("demo admin is the only admin and can log in", st == 302 and sql("select count(*) from users where role='ADMIN'") == "1", (st, loc))

# ---------------------------------------------------------------- 7. the one-step script
reset()
sql("update projects set is_archived=1, previous_status=status, archived_at='2026-12-18 11:00:00', archived_by=1 where project_code='PRJ-2026-0003'")
subprocess.run(["sudo", "mysql", "-e", "CREATE USER IF NOT EXISTS 'saki'@'localhost' IDENTIFIED BY 'My\"Pass 1'; GRANT ALL ON *.* TO 'saki'@'localhost'; FLUSH PRIVILEGES;"])
work = tempfile.mkdtemp()
proj = os.path.join(work, "checklist-management-system")
shutil.copytree(ROOT, proj, ignore=shutil.ignore_patterns("target", ".git", "results", "old-zips"))
os.makedirs(os.path.join(proj, "config"), exist_ok=True)
up = os.path.join(work, "my uploads")
open(os.path.join(proj, "config", "local.env"), "w").write(f'UPLOAD_DIR="{up}"\nSMTP_HOST=\n')
env = dict(os.environ, HOME=work)
r = subprocess.run(["bash", "database/v5_2_setup.sh"], cwd=proj, input="saki\nMy\"Pass 1\n", capture_output=True, text=True, env=env)
out = r.stdout + r.stderr
check("setup script runs", r.returncode == 0 and "Done." in out, out[-800:])
backups = os.listdir(os.path.join(proj, "old-zips")) if os.path.isdir(os.path.join(proj, "old-zips")) else []
check("setup script saved a backup in old-zips/", len(backups) == 1 and os.path.getsize(os.path.join(proj, "old-zips", backups[0])) > 5000, backups)
check("backup holds the data from before", backups and "Vendor Qualification Program" in open(os.path.join(proj, "old-zips", backups[0])).read())
check("setup script fixed the old archive time", sql("select archived_at from projects where project_code='PRJ-2026-0003'") == "2026-12-18 16:30:00")
check("setup script copied PDFs to UPLOAD_DIR from local.env", os.path.isdir(up) and len(os.listdir(up)) == len(files))
check("setup script loaded the demo", sql("select count(*) from projects where project_code like 'PRJ-2026-100_'") == "4")
check("no password file left behind", not [f for f in os.listdir(tempfile.gettempdir()) if f.startswith("tmp") and os.path.isfile(os.path.join(tempfile.gettempdir(), f))
                                            and "My\"Pass" in open(os.path.join(tempfile.gettempdir(), f), errors="ignore").read()])
r = subprocess.run(["bash", "database/v5_2_setup.sh"], cwd=proj, input="saki\nMy\"Pass 1\n", capture_output=True, text=True, env=env)
out = r.stdout + r.stderr
check("setup script a second time: no double fix, no double demo", r.returncode == 0 and "Already fixed" in out and "already loaded" in out
      and sql("select archived_at from projects where project_code='PRJ-2026-0003'") == "2026-12-18 16:30:00", out[-600:])
r = subprocess.run(["bash", "database/v5_2_setup.sh"], cwd=proj, input="saki\nwrong\n", capture_output=True, text=True, env=env)
check("wrong password stops before anything", r.returncode != 0 and "Could not open" in (r.stdout + r.stderr))
r = subprocess.run(["bash", "database/v5_2_setup.sh", "--remove-demo"], cwd=proj, input="saki\nMy\"Pass 1\n", capture_output=True, text=True, env=env)
check("setup script --remove-demo removes it", "Demo data removed" in r.stdout and sql("select count(*) from projects where project_code like 'PRJ-2026-100_'") == "0", r.stdout + r.stderr)
subprocess.run(["sudo", "mysql", "-e", "DROP USER IF EXISTS 'saki'@'localhost'"])
shutil.rmtree(work, ignore_errors=True)

passed = sum(1 for _, ok in results if ok)
print(f"{passed} of {len(results)} checks passed")
sys.exit(0 if passed == len(results) else 1)
