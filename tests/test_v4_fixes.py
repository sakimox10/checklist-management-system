"""v4 (2026-12-19) checks for the 11 fixes from the user's testing:
times in local time, readable time format, one spelling for statuses, page bar, locked Employee ID,
Users menu View only, template/step deactivation reasons, archive reasons, junk-text check,
no resubmit without a new upload, checklist sections shown once.
Run against a TEST database only (it changes data), after tests/reset_test_db.sh.
The sandbox runs like the user's Mac: MySQL on +05:30, Java on Asia/Kolkata, db url with serverTimezone=UTC."""
import re, sys, subprocess, html, json, os
from datetime import datetime, timedelta
from zoneinfo import ZoneInfo
sys.path.insert(0, os.path.dirname(__file__))
from http_client import Session, flash, upload

results = []
def check(name, cond, info=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else "  -> " + str(info)[:300]))

def sql(q):
    return subprocess.run(["sudo", "mysql", "-N", "-B", "checklist_mgmt", "-e", q], capture_output=True, text=True).stdout.strip()

def fl(body):
    k, m = flash(body)
    return k, html.unescape(m or "")

def visible_text(body):
    """Text a person sees: no tags, no attribute values, no scripts."""
    b = re.sub(r"<script.*?</script>", " ", body, flags=re.S)
    b = re.sub(r"<[^>]+>", " ", b)
    return html.unescape(b)

def fmt(t):  # same as Dates.when: "19 Dec, 4:50 PM" (year added when not this year)
    s = t.strftime("%d %b, %I:%M %p").lstrip("0").replace(", 0", ", ")
    return s if t.year == datetime.now(ZoneInfo("Asia/Kolkata")).year else t.strftime("%d %b %Y, %I:%M %p").lstrip("0").replace(", 0", ", ")

PDF = b"%PDF-1.4\n% test\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF\n"
GOOD = "Client asked us to stop this work for now."
JUNK_LONG = "dfknfdkgflkgmas;kftorwtjrighjeirghntkegmasr;lpkfgojqhoitgijretog"
admin = Session(); admin.login("admin@checklist.local", "Admin@123")
mgr = Session(); mgr.login("manager@checklist.local", "Manager@123")        # id 2, manages 1, 2, 4
emp = Session(); emp.login("employee@checklist.local", "Employee@123")       # id 4
cli = Session(); cli.login("client@checklist.local", "Client@123")           # id 7, linked to project 1

# ---------- database ----------
for t, c in (("projects", "archive_reason"), ("projects", "archive_comment"), ("checklist_templates", "deactivation_reason"),
             ("checklist_template_items", "deactivation_reason"), ("project_checklist_items", "needs_new_version")):
    check(f"column exists: {t}.{c}", sql(f"select count(*) from information_schema.columns where table_schema='checklist_mgmt' and table_name='{t}' and column_name='{c}'") == "1")
check("sandbox MySQL runs on India time like the user's Mac", sql("select @@time_zone") == "+05:30")

# ---------- 1 + 3: times are local, statuses spelled one way ----------
st0 = sql("select status from projects where id=1")
target = {"NOT_STARTED": "IN_PROGRESS", "IN_PROGRESS": "ON_HOLD", "ON_HOLD": "IN_PROGRESS"}.get(st0)
check("project 1 can change status for the time test", target is not None, st0)
mgr.get("/manager/projects/1")
now = datetime.now(ZoneInfo("Asia/Kolkata")).replace(tzinfo=None)
st, loc, body = mgr.post("/manager/projects/1/status", {"status": target})
st, h, body = mgr.get("/manager/projects/1")
txt = visible_text(body)
near = [fmt(now + timedelta(minutes=d)) for d in (-1, 0, 1, 2)]
ahead = [fmt(now + timedelta(hours=5, minutes=30 + d)) for d in (-1, 0, 1, 2)]
check("1: activity time shows local time now", any(n in txt for n in near), (near, re.findall(r"\d{1,2} \w{3}, \d{1,2}:\d{2} [AP]M", txt)[:5]))
check("1: activity time is not 5h30 ahead", not any(a in txt for a in ahead), ahead)
st, h, body = admin.get("/audit-logs")
check("1: audit log time shows local time now", any(n in visible_text(body) for n in near))
ip = {"NOT_STARTED": "Not Started", "IN_PROGRESS": "In Progress", "ON_HOLD": "On Hold"}
check("3: new activity line uses labels", f"Status changed from {ip[st0]} to {ip[target]}" in txt, re.findall(r"Status changed from [^<]{0,40}", txt))
sql("insert into activity_logs (user_id, action, entity_type, entity_id, description) values (2,'PROJECT_STATUS_CHANGED','PROJECT',1,'Status changed from COMPLETED to IN PROGRESS')")
st, h, body = mgr.get("/manager/projects/1")
txt = visible_text(body)
check("3: old activity line written with codes is shown with labels", "Status changed from Completed to In Progress" in txt and "COMPLETED" not in txt)
st, h, body = admin.get("/audit-logs?q=PROJECT_STATUS")
at = visible_text(body)
check("3: audit previous/new values shown as labels", ip[target] in at and target not in at, re.findall(r"[A-Z]{2,}_[A-Z_]+", at)[:5])
sql("insert into projects (project_code, project_name, description, project_category, client_name, client_contact_person, client_email, start_date, expected_completion_date, deadline, manager_id, department, priority, status) "
    "values ('PRJ-T-CAPS','GST CLIENT ONBOARDING','x','Tax','Acme','A','a@a.com','2026-01-01','2026-12-31','2026-12-31',2,'Tax','LOW','NOT_STARTED')")
capsid = sql("select id from projects where project_code='PRJ-T-CAPS'")
sql(f"insert into activity_logs (user_id, action, entity_type, entity_id, description) values (2,'PROJECT_CREATED','PROJECT',{capsid},'Created project PRJ-T-CAPS (GST CLIENT ONBOARDING)')")
st, h, body = mgr.get(f"/manager/projects/{capsid}")
check("3: names typed in capitals are left alone", "Created project PRJ-T-CAPS (GST CLIENT ONBOARDING)" in visible_text(body))

# ---------- 2: readable time format, no raw timestamps ----------
raw = re.compile(r"\d{4}-\d{2}-\d{2}[T ]\d{2}:\d{2}")
rawday = re.compile(r"\b20\d\d-\d\d-\d\d\b")
pages = [(admin, "/admin/dashboard"), (admin, "/admin/users"), (admin, "/admin/users/4"), (admin, "/audit-logs"), (admin, "/admin/templates"),
         (mgr, "/manager/dashboard"), (mgr, "/manager/projects"), (mgr, "/manager/projects/1"), (mgr, "/manager/projects?archived=archived"),
         (mgr, "/reviews"), (emp, "/employee/home"), (emp, "/employee/projects"), (emp, "/employee/uploads"), (cli, "/client/dashboard"),
         (cli, "/client/projects"), (cli, "/client/projects/1"), (mgr, "/profile")]
bad = []
for who, path in pages:
    st, h, body = who.get(path)
    t = visible_text(body)
    if st != 200: bad.append((path, st))
    elif raw.search(t) or rawday.search(t): bad.append((path, (raw.search(t) or rawday.search(t)).group(0)))
check("2: no raw timestamps or ISO dates shown on %d pages" % len(pages), not bad, bad)
st, h, body = mgr.get("/manager/projects/1")
check("2: project dates read like '31 Dec 2026'", re.search(r"\b\d{1,2} [A-Z][a-z]{2} 20\d\d\b", visible_text(body)) is not None)

# ---------- 4: page bar ----------
sql("insert into audit_logs (actor_user_id, actor_name, actor_role, action, module, result, details) "
    "with recursive seq(n) as (select 1 union all select n + 1 from seq where n < 190) "
    "select 1, 'Admin', 'ADMIN', 'TEST_PAGING', 'Users', 'SUCCESS', concat('paging row ', n) from seq")
st, h, body = admin.get("/audit-logs?q=paging")
total = int(sql("select count(*) from audit_logs where details like '%paging%' or action like '%paging%'"))
last = (total + 9) // 10
check("4: 19 pages of test rows", last == 19, last)
nav = re.search(r'<nav class="pagination".*?</nav>', body, re.S); nav = nav.group(0) if nav else ""
check("4: page 1 has First and Previous greyed out", '<span class="disabled">First</span><span class="disabled">Previous</span>' in re.sub(r"\s+", "", nav).replace('<spanclass', '<span class'), nav[:300])
check("4: page 1 shows 1 … last", ">1<" in nav and "&hellip;" in nav and f'page={last}&amp;q=paging">{last}</a>' in nav, nav[-400:])
check("4: Next and Last links", 'data-pager="next"' in nav and f'page={last}&amp;q=paging" data-pager="last">Last' in nav)
check("4: Go to page box", 'data-pager-go' in body and f'max="{last}"' in body and "Go to page" in body)
st, h, body = admin.get("/audit-logs?q=paging&page=13")
nav = re.search(r'<nav class="pagination".*?</nav>', body, re.S).group(0)
nums = re.findall(r">(\d+)<", nav)
check("4: page 13 shows 1 … 11 12 13 14 15 … 19", nums == ["1", "11", "12", "13", "14", "15", "19"] and nav.count("&hellip;") == 2, nums)
check("4: First link goes to page 1", 'page=1&amp;q=paging" data-pager="first">First' in nav)
st, h, body = admin.get("/audit-logs?q=paging&page=999")
check("4: a page past the end shows the last page", '<span class="current" aria-current="page">19</span>' in body)
st, h, body = admin.get("/audit-logs?q=paging&page=19")
nav = re.search(r'<nav class="pagination".*?</nav>', body, re.S).group(0)
check("4: last page greys out Next and Last", '<span class="disabled">Next</span><span class="disabled">Last</span>' in nav)
sql("delete from audit_logs where action='TEST_PAGING'")

# ---------- 5: Employee ID locked ----------
st, h, body = admin.get("/admin/users/4/edit")
check("5: edit page shows Employee ID as locked text", 'name="employeeId"' not in body and "Employee ID <span class=\"muted\">(locked)</span>" in body)
emp_id = sql("select employee_id from users where id=4")
f = dict(phone="", department=sql("select department from users where id=4"), designation=sql("select designation from users where id=4"))
st, loc, body = admin.post("/admin/users/4/edit", dict(f, employeeId="EMP777"))
check("5: server refuses an Employee ID change", fl(body)[0] == "error" and "can't be changed" in fl(body)[1] and sql("select employee_id from users where id=4") == emp_id, fl(body))
check("5: EMP777 never registered", sql("select count(*) from employee_id_registry where employee_id='EMP777'") == "0")

# ---------- 6: Users menu View only; Edit + Deactivate on the View page ----------
st, h, body = admin.get("/admin/users")
menus = re.findall(r'<div class="action-menu-list" role="menu">(.*?)</div>', body, re.S)
check("6: every Users menu has View only", menus and all(">View</a>" in m and "/edit" not in m and "data-deactivate" not in m and "Activate" not in m for m in menus), menus[:1])
st, h, body = admin.get("/admin/users/5")
top = re.search(r'<div class="topbar-right">(.*?)</header>', body, re.S).group(1)
check("6: View page has Edit and Deactivate at the top right", '/admin/users/5/edit">Edit</a>' in top and "data-deactivate=" in top)
check("6: View page includes the deactivation reason popup", 'id="deactivateModal"' in body)

# ---------- 9: junk-text check (server) on user deactivation ----------
admin.get("/admin/users/5")
for txt_ in (JUNK_LONG, "alr thanks", "aaaaa bbbbbb ccccc dddd", "test test test test test", "bcdfg hjklm npqrs tvwxz"):
    st, loc, body = admin.post("/admin/users/5/status", {"active": "false", "reason": txt_, "returnTo": "/admin/users/5"})
    check("9: deactivation refuses %r" % txt_[:24], fl(body)[0] == "error" and sql("select is_active from users where id=5") == "1", fl(body))
st, loc, body = admin.post("/admin/users/5/status", {"active": "false", "reason": "GST audit finished, contract ended.", "returnTo": "/admin/users/5"})
check("9: a real reason with an abbreviation (GST) is accepted", sql("select is_active from users where id=5") == "0", fl(body))
admin.post("/admin/users/5/status", {"active": "true", "returnTo": "/admin/users/5"})

# ---------- 9: the browser runs the same rules (app.js CmsText.check) ----------
samples = [JUNK_LONG, "alr thanks", "aaaaa bbbbbb ccccc dddd", "test test test test test", "bcdfg hjklm npqrs tvwxz",
           "GST audit finished, contract ended.", GOOD, "Please add the signatures page.", "ok", "",
           "Need the 2026 audit dates added.", "Supercalifragilisticexpialidocious is not a reason"]
appjs = os.path.join(os.path.dirname(__file__), "..", "src", "main", "webapp", "assets", "js", "app.js")
node = """
const fs=require('fs'); const src=fs.readFileSync(process.argv[1],'utf8');
const noop=()=>{}; const el={addEventListener:noop,querySelectorAll:()=>[],querySelector:()=>null,getAttribute:()=>null,classList:{add:noop,remove:noop,toggle:noop,contains:()=>false}};
global.document={addEventListener:noop,querySelectorAll:()=>[],querySelector:()=>null,getElementById:()=>null,body:el};
global.window={addEventListener:noop,location:{search:'',href:'http://x/'},history:{replaceState:noop}};
global.URLSearchParams=URLSearchParams; global.URL=URL; global.setTimeout=setTimeout;
const CmsText=new Function(src+'\\n;return CmsText;')();
console.log(JSON.stringify(JSON.parse(process.argv[2]).map(s=>CmsText.check(s,'reason for deactivation'))));
"""
r = subprocess.run(["node", "-e", node, appjs, json.dumps(samples)], capture_output=True, text=True)
try:
    js = json.loads(r.stdout)
except Exception:
    js = None
check("9: app.js check runs", js is not None, r.stderr[-300:])
if js:
    admin.get("/admin/users/5")
    mismatch = []
    for s_, j in zip(samples, js):
        if not s_: continue
        st, loc, body = admin.post("/admin/users/5/status", {"active": "false", "reason": s_, "returnTo": "/admin/users/5"})
        server = fl(body)[1] if fl(body)[0] == "error" else ""
        if sql("select is_active from users where id=5") == "0":
            admin.post("/admin/users/5/status", {"active": "true", "returnTo": "/admin/users/5"})
        if (server or "") != (j or ""):
            mismatch.append((s_[:20], server, j))
    check("9: page and server give the same answer and message for every sample", not mismatch, mismatch)

# ---------- 7: template and step deactivation need a reason ----------
admin.get("/admin/templates")
admin.post("/admin/templates", {"name": "V4 Reason Test", "category": "Test"})
tid = sql("select id from checklist_templates where name='V4 Reason Test'")
admin.post(f"/admin/templates/{tid}/sections", {"name": "Main"})
sid = sql(f"select id from checklist_template_sections where template_id={tid}")
admin.post(f"/admin/templates/{tid}/items", {"sectionId": sid, "title": "Collect PAN copy", "priority": "MEDIUM"})
step = sql(f"select id from checklist_template_items where template_id={tid}")
st, h, body = admin.get(f"/admin/templates/{tid}")
check("7: template page opens a reason popup to deactivate", f'data-reason-open="/checklist-management-system/admin/templates/{tid}/deactivate"' in body and 'id="reasonModal"' in body)
check("7: step Deactivate opens the same popup", f'/admin/templates/{tid}/items/{step}/deactivate"' in body)
check("7: popup reason box has the junk check", 'data-junk-check="reason for deactivation"' in body)
st, loc, body = admin.post(f"/admin/templates/{tid}/deactivate", {})
check("7: no reason: template stays active", sql(f"select is_active from checklist_templates where id={tid}") == "1" and fl(body)[0] == "error", fl(body))
st, loc, body = admin.post(f"/admin/templates/{tid}/deactivate", {"reason": JUNK_LONG})
check("7: junk reason refused", sql(f"select is_active from checklist_templates where id={tid}") == "1" and fl(body)[0] == "error", fl(body))
st, loc, body = admin.post(f"/admin/templates/{tid}/items/{step}/deactivate", {"reason": "alr thanks"})
check("7: junk step reason refused", sql(f"select is_active from checklist_template_items where id={step}") == "1", fl(body))
st, loc, body = admin.post(f"/admin/templates/{tid}/items/{step}/deactivate", {"reason": "PAN copy is no longer needed by the firm."})
check("7: step deactivated with reason saved", sql(f"select concat(is_active,'|',deactivation_reason) from checklist_template_items where id={step}") == "0|PAN copy is no longer needed by the firm.", fl(body))
check("7: step reason in audit log", sql(f"select reason from audit_logs where action='TEMPLATE_STEP_DEACTIVATED' and record_id={tid} order by id desc limit 1") == "PAN copy is no longer needed by the firm.")
st, loc, body = admin.post(f"/admin/templates/{tid}/deactivate", {"reason": "Replaced by the new 2027 onboarding template."})
check("7: template deactivated with reason saved", sql(f"select concat(is_active,'|',deactivation_reason,'|',deactivated_by) from checklist_templates where id={tid}") == "0|Replaced by the new 2027 onboarding template.|1", fl(body))
check("7: template reason in audit log", sql(f"select reason from audit_logs where action='TEMPLATE_DEACTIVATED' and record_id={tid} order by id desc limit 1") == "Replaced by the new 2027 onboarding template.")
st, h, body = admin.get(f"/admin/templates/{tid}")
t = visible_text(body)
check("7: template page shows the reason, when and who", "Replaced by the new 2027 onboarding template." in t and "Deactivated" in t and "by Alicia Morgan" in t, t[:200])
check("7: template page shows the step reason", "PAN copy is no longer needed by the firm." in t)
admin.post(f"/admin/templates/{tid}/activate", {})
check("7: activating clears the reason (audit keeps it)", sql(f"select concat(is_active,'|',coalesce(deactivation_reason,'none')) from checklist_templates where id={tid}") == "1|none")

# ---------- 8: archive needs a reason ----------
sql("insert into projects (project_code, project_name, description, project_category, client_name, client_contact_person, client_email, start_date, expected_completion_date, deadline, manager_id, department, priority, status) "
    "values ('PRJ-T-ARCH','Archive Reason Test','x','Tax','Acme','A','a@a.com','2026-01-01','2026-12-31','2026-12-31',2,'Tax','LOW','IN_PROGRESS')")
pid = sql("select id from projects where project_code='PRJ-T-ARCH'")
st, h, body = mgr.get(f"/manager/projects/{pid}")
check("8: Archive button opens the reason popup", "data-archive-open" in body and 'id="archiveModal"' in body)
opts = re.findall(r'<option value="([A-Z_]+)">([^<]+)</option>', re.search(r'id="archiveReason".*?</select>', body, re.S).group(0))
check("8: reason list as agreed", [o[1] for o in opts] == ["Completed", "Cancelled by client", "On hold for a long time", "Contract ended",
                                                          "Duplicate or created by mistake", "Merged into another project", "Other"], opts)
arch = lambda: sql(f"select is_archived from projects where id={pid}")
st, loc, body = mgr.post(f"/manager/projects/{pid}/archive", {})
check("8: no reason: not archived", arch() == "0" and "Choose a reason" in fl(body)[1], fl(body))
st, loc, body = mgr.post(f"/manager/projects/{pid}/archive", {"archiveReason": "MADE_UP"})
check("8: unknown reason refused", arch() == "0", fl(body))
st, loc, body = mgr.post(f"/manager/projects/{pid}/archive", {"archiveReason": "OTHER", "archiveComment": ""})
check("8: Other with blank comment refused", arch() == "0" and fl(body)[0] == "error", fl(body))
st, loc, body = mgr.post(f"/manager/projects/{pid}/archive", {"archiveReason": "OTHER", "archiveComment": JUNK_LONG})
check("8: Other with junk comment refused", arch() == "0" and fl(body)[0] == "error", fl(body))
st, loc, body = mgr.post(f"/manager/projects/{pid}/archive", {"archiveReason": "OTHER", "archiveComment": "Client moved this work to their own team."})
check("8: Other with a real comment archives", arch() == "1", fl(body))
check("8: reason and comment saved", sql(f"select concat(archive_reason,'|',archive_comment) from projects where id={pid}") == "OTHER|Client moved this work to their own team.")
check("8: reason in audit log", sql(f"select reason from audit_logs where action='PROJECT_ARCHIVED' and record_id={pid} order by id desc limit 1") == "Other: Client moved this work to their own team.")
st, h, body = mgr.get("/manager/projects?archived=archived")
check("8: Archived Projects shows the reason", "<th>Reason</th>" in body and "Other: Client moved this work to their own team." in html.unescape(body))
st, h, body = mgr.get(f"/manager/projects/{pid}")
check("8: project page shows the reason", "Other: Client moved this work to their own team." in visible_text(body))
mgr.post(f"/manager/projects/{pid}/restore", {})
check("8: restore clears the reason", sql(f"select concat(is_archived,'|',coalesce(archive_reason,'none')) from projects where id={pid}") == "0|none")
st, loc, body = mgr.post(f"/manager/projects/{pid}/archive", {"archiveReason": "CONTRACT_ENDED", "archiveComment": "ignored text here"})
check("8: a listed reason needs no comment (comment ignored)", sql(f"select concat(is_archived,'|',archive_reason,'|',coalesce(archive_comment,'none')) from projects where id={pid}") == "1|CONTRACT_ENDED|none", fl(body))
emp.get("/employee/home")
st, loc, body = emp.post(f"/manager/projects/{pid}/archive", {"archiveReason": "COMPLETED"})
check("8: employee still cannot archive", st in (302, 303, 403) and sql(f"select archived_by from projects where id={pid}") == "2")

# ---------- 10 + 9: no resubmit without a new upload; junk check on Request changes ----------
mgr.get("/manager/projects/1")
mgr.post("/checklist/projects/1/items", {"title": "V4 Board minutes", "section": "Governance", "priority": "MEDIUM", "evidenceRequired": "on"})
mgr.post("/checklist/projects/1/items", {"title": "V4 Share register", "section": "Governance", "priority": "MEDIUM"})
mgr.post("/checklist/projects/1/items", {"title": "V4 GST returns", "section": "Tax filings", "priority": "MEDIUM"})
item = sql("select id from project_checklist_items where project_id=1 and title='V4 Board minutes'")
mgr.post("/manager/projects/1/members", {"userId": ["4"]})
st, loc, body = mgr.post(f"/checklist/items/{item}/assign", {"userId": ["4"]})
emp.get(f"/checklist/items/{item}")
st, loc, body = upload(emp, f"/checklist/items/{item}/documents", "minutes.pdf", PDF, {"title": "Minutes"})
doc = sql(f"select id from checklist_documents where item_id={item}")
st, loc, body = emp.post(f"/checklist/items/{item}/submit", {"note": ""})
check("10: first submit works", sql(f"select status from project_checklist_items where id={item}") == "SUBMITTED", fl(body))
mgr.get(f"/checklist/items/{item}")
st, loc, body = mgr.post(f"/checklist/items/{item}/review", {"decision": "CHANGES_REQUESTED", "comment": "alr thanks"})
check("9: manager Request changes refuses 'alr thanks'", sql(f"select status from project_checklist_items where id={item}") == "SUBMITTED" and fl(body)[0] == "error", fl(body))
st, loc, body = mgr.post(f"/checklist/items/{item}/review", {"decision": "CHANGES_REQUESTED", "comment": JUNK_LONG})
check("9: manager Request changes refuses keyboard mash", sql(f"select status from project_checklist_items where id={item}") == "SUBMITTED", fl(body))
st, h, body = mgr.get(f"/checklist/items/{item}")
check("9: review comment box has the junk check only for Request changes", 'data-junk-check="comment" data-junk-when="CHANGES_REQUESTED"' in body)
st, loc, body = mgr.post(f"/checklist/items/{item}/review", {"decision": "CHANGES_REQUESTED", "comment": "Please add the signed page of the minutes."})
check("10: changes requested sets the upload-first flag", sql(f"select concat(status,'|',needs_new_version) from project_checklist_items where id={item}") == "CHANGES_REQUESTED|1", fl(body))
st, loc, body = emp.post(f"/checklist/items/{item}/submit", {"note": "same file"})
check("10: resubmit without a new upload refused", sql(f"select status from project_checklist_items where id={item}") == "CHANGES_REQUESTED"
      and fl(body)[1] == "Upload a new version before resubmitting.", fl(body))
emp.post(f"/checklist/items/{item}/start", {})
st, loc, body = emp.post(f"/checklist/items/{item}/submit", {"note": "after start"})
check("10: still refused after Start work", sql(f"select status from project_checklist_items where id={item}") == "IN_PROGRESS" and "Upload a new version" in fl(body)[1], fl(body))
st, h, body = emp.get(f"/checklist/items/{item}")
check("10: item page says upload first and Submit is disabled", "data-needs-new-version" in body and re.search(r'<button class="btn btn-primary" type="submit" style="margin-top:10px;" disabled', body) is not None)
st, loc, body = upload(emp, f"/checklist/items/{item}/documents", "minutes-signed.pdf", PDF, {"versionOf": doc})
check("10: new version uploaded clears the flag", sql(f"select needs_new_version from project_checklist_items where id={item}") == "0", body[:200])
st, loc, body = emp.post(f"/checklist/items/{item}/submit", {"note": "signed"})
check("10: resubmit works after the new upload", sql(f"select status from project_checklist_items where id={item}") == "SUBMITTED", fl(body))
mgr.get(f"/checklist/items/{item}")
mgr.post(f"/checklist/items/{item}/review", {"decision": "APPROVED", "comment": ""})
mgr.post(f"/checklist/documents/{doc}/visibility", {"visible": "1"})
cli.get("/client/projects/1"); cli.get(f"/client/projects/1/documents/{doc}")
st, h, body = cli.get("/client/projects/1")
check("9: client Request changes box has the junk check", 'data-junk-check="comment"' in body)
st, loc, body = cli.post(f"/client/projects/1/documents/{doc}/decision", {"decision": "CHANGES_REQUESTED", "comment": "alr thanks"})
check("9: client Request changes refuses 'alr thanks'", sql(f"select count(*) from client_document_feedback where document_id={doc}") == "0" and fl(body)[0] == "error", fl(body))
st, loc, body = cli.post(f"/client/projects/1/documents/{doc}/decision", {"decision": "CHANGES_REQUESTED", "comment": "Please add the director signatures."})
check("10: client change request also sets the upload-first flag", sql(f"select needs_new_version from project_checklist_items where id={item}") == "1", fl(body))
# migration backfill: an item sent back before v4 with no upload since then gets the flag
it3 = sql("select id from project_checklist_items where project_id=1 and title='V4 Share register'")
sql(f"update project_checklist_items set status='CHANGES_REQUESTED', needs_new_version=0 where id={it3}")
sql(f"insert into checklist_item_reviews (item_id, reviewer_id, decision, comment) values ({it3}, 2, 'CHANGES_REQUESTED', 'old request before v4')")
mig = os.path.join(os.path.dirname(__file__), "..", "database", "migration_v4_fixes.sql")
r = subprocess.run("sudo mysql checklist_mgmt < " + mig, shell=True, capture_output=True, text=True)
check("10: migration runs again without errors", r.returncode == 0, r.stderr[-300:])
check("10: migration flags items sent back before v4", sql(f"select needs_new_version from project_checklist_items where id={it3}") == "1")

# ---------- 11: sections shown once ----------
mgr.post(f"/checklist/items/{it3}/assign", {"userId": ["4"]})
st, h, body = emp.get("/employee/projects/1")
heads = re.findall(r'<tr class="group-row"[^>]*><th[^>]*>([^<]+)</th></tr>', body)
check("11: employee project list shows each section once as a heading", heads.count("Governance") == 1 and "Tax filings" in heads, heads)
rows_gov = re.findall(r'<tr data-lt-group="Governance"', body)
check("11: items sit under their heading (2 Governance rows, no repeated label)", len(rows_gov) == 2 and '<div class="small muted">Governance</div>' not in body, len(rows_gov))
st, h, body = mgr.get("/manager/projects/1")
heads = re.findall(r'<tr class="group-row"[^>]*><th[^>]*>([^<]+)</th></tr>', body)
check("11: manager checklist tab too", heads.count("Governance") == 1 and '<div class="small muted">Governance</div>' not in body, heads)
mgr.post(f"/checklist/items/{it3}/edit", {"title": "V4 Share register", "section": "Governance", "priority": "MEDIUM", "clientVisible": "on"})
st, h, body = cli.get("/client/projects/1")
heads = re.findall(r'<tr class="group-row"[^>]*><th[^>]*>([^<]+)</th></tr>', body)
check("11: client checklist shows sections as headings, no Section column", "Governance" in heads and "<th>Section</th>" not in body, heads)

print()
passed = sum(1 for _, ok in results if ok)
print(f"{passed} of {len(results)} checks passed")
sys.exit(0 if passed == len(results) else 1)
