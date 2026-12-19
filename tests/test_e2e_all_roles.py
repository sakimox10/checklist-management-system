"""End-to-end check of the whole checklist workflow across all four roles, on the upgraded TEST database.
Run after tests/reset_test_db.sh and tests/deploy.sh. Loads the example template from database/sample_checklist_template.sql."""
import os, re, sys, subprocess, html
sys.path.insert(0, os.path.dirname(__file__))
from http_client import Session, flash, upload

HERE = os.path.dirname(os.path.abspath(__file__))
results = []
def check(name, cond, info=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else "  -> " + str(info)[:300]))
def sql(q):
    return subprocess.run(["sudo", "mysql", "-N", "-B", "checklist_mgmt", "-e", q], capture_output=True, text=True).stdout.strip()
def t(b): return html.unescape(b)
CTX = "/checklist-management-system"

def crawl(s, role, start):
    """Opens the start page and every sidebar link; none may fail."""
    st, h, body = s.get(start)
    links = sorted(set(re.findall(r'class="nav-link[^"]*" href="%s([^"]+)"' % CTX, body)))
    bad = []
    for l in links:
        st2, h2, b2 = s.get(html.unescape(l))
        if st2 != 200 or "Something went wrong" in b2: bad.append((l, st2))
    check("%s: every sidebar page opens (%d pages)" % (role, len(links)), st == 200 and links and not bad, bad or st)
    return links

subprocess.run("sudo mysql checklist_mgmt < %s/../database/sample_checklist_template.sql" % HERE, shell=True, check=True)
before = {tb: sql("select count(*) from %s" % tb) for tb in ("users", "projects", "activity_logs")}

admin = Session(); st, loc = admin.login("admin@checklist.local", "Admin@123")
check("admin signs in", (loc or "").endswith("/admin/dashboard"), loc)
mgr = Session(); st, loc = mgr.login("manager@checklist.local", "Manager@123")
check("manager signs in", (loc or "").endswith("/manager/dashboard"), loc)
emp = Session(); st, loc = emp.login("employee@checklist.local", "Employee@123")
check("employee signs in", (loc or "").endswith("/employee/home"), loc)
cli = Session(); st, loc = cli.login("client@checklist.local", "Client@123")
check("client signs in", (loc or "").endswith("/client/dashboard"), loc)
bad = Session(); st, loc = bad.login("employee@checklist.local", "wrong-password")
check("wrong password refused", not (loc or "").endswith("/employee/home"))
inactive = Session(); st, loc = inactive.login("jordan.lee@checklist.local", "Employee@123")
check("inactive account cannot sign in", not (loc or "").endswith("/employee/home"))

admin_links = crawl(admin, "Admin", "/admin/dashboard")
check("admin menu has users, projects, archived, templates, review queue, audit logs",
      all(any(k in l for l in admin_links) for k in ["/admin/users", "/manager/projects", "archived", "/admin/templates", "/reviews", "/audit-logs"]), admin_links)
mgr_links = crawl(mgr, "Manager", "/manager/dashboard")
emp_links = crawl(emp, "Employee", "/employee/home")
cli_links = crawl(cli, "Client", "/client/dashboard")
check("client menu shows no internal pages", not any(k in " ".join(cli_links) for k in ["/audit-logs", "/reviews", "/admin", "/manager", "/employee"]), cli_links)

# Admin: new employee
admin.get("/admin/users/new")
admin.post("/admin/users", dict(fullName="Ravi Kumar", email="ravi.kumar@checklist.local", phone="9000000001", department="QA",
                                designation="Analyst", role="EMPLOYEE", status="ACTIVE", password="Ravi@12345"))
ravi_id = sql("select id from users where email='ravi.kumar@checklist.local'")
check("admin creates employee with next Employee ID", sql("select employee_id from users where id=%s" % (ravi_id or 0)) == "EMP004")
ravi = Session(); st, loc = ravi.login("ravi.kumar@checklist.local", "Ravi@12345")
check("new employee signs in", (loc or "").endswith("/employee/home"), loc)

# Manager: team + template
mgr.get("/manager/projects/1")
for uid in ("4", ravi_id): mgr.post("/manager/projects/1/members", {"userId": uid})
check("manager builds project team", sql("select count(*) from project_members where project_id=1") == "2")
tid = sql("select id from checklist_templates where name='Equipment qualification (example)'")
mgr.post("/checklist/projects/1/apply-template", {"templateId": tid, "dueDate": "2027-01-31"})
check("template applied: 6 checklist items", sql("select count(*) from project_checklist_items where project_id=1") == "6")
item = lambda title: sql("select id from project_checklist_items where project_id=1 and title='%s'" % title)
req, plan, deliv, util, tests_, train = [item(x) for x in ["Approve the user requirements", "Write the qualification plan",
    "Check delivery against the order", "Confirm utilities and environment", "Run the operational tests", "Train the users"]]
mgr.post("/checklist/items/%s/assign" % req, {"userId": "4"})
check("manager assigns item to employee", sql("select assigned_to from project_checklist_items where id=%s" % req) == "4")

# Employee: assigned work, evidence, submit
st, h, body = emp.get("/employee/home")
check("employee sees assigned item and available items", "Approve the user requirements" in body and "Confirm utilities and environment" in body)
emp.get("/checklist/items/" + req)
emp.post("/checklist/items/%s/start" % req, {})
emp.get("/checklist/items/" + req)
st, loc, body = emp.post("/checklist/items/%s/submit" % req, {"note": "Ready"})
check("evidence-required item cannot be submitted without a file", sql("select status from project_checklist_items where id=%s" % req) == "IN_PROGRESS", flash(body))
st, loc, body = upload(emp, "/checklist/items/%s/documents" % req, "URS signed.pdf", b"%PDF-1.4\nURS\n%%EOF", {"title": "Signed URS", "clientVisible": "1"})
emp.get("/checklist/items/" + req)
emp.post("/checklist/items/%s/submit" % req, {"note": "Signed URS uploaded."})
check("employee uploads evidence and submits", sql("select status from project_checklist_items where id=%s" % req) == "SUBMITTED")

# Ravi picks up an available item
ravi.get("/employee/home")
ravi.post("/checklist/items/%s/claim" % util, {})
emp.post("/checklist/items/%s/claim" % util, {})
check("self-selection: one holder only", sql("select assigned_to from project_checklist_items where id=%s" % util) == ravi_id)
ravi.post("/checklist/items/%s/start" % util, {})
ravi.post("/checklist/items/%s/submit" % util, {"note": "Power and temperature checked."})

# Manager reviews
st, h, body = mgr.get("/reviews")
check("review queue lists both submissions", "Approve the user requirements" in body and "Confirm utilities and environment" in body)
mgr.get("/checklist/items/" + util)
mgr.post("/checklist/items/%s/review" % util, {"decision": "CHANGES_REQUESTED", "comment": "Please add the room temperature readings."})
check("manager requests changes with a comment", sql("select status from project_checklist_items where id=%s" % util) == "CHANGES_REQUESTED")
st, h, body = ravi.get("/employee/home")
check("employee sees it under Changes Requested", "Changes Requested (1)" in body)
st, h, body = ravi.get("/checklist/items/" + util)
check("employee reads the reviewer comment", "Please add the room temperature readings." in t(body))
ravi.post("/checklist/items/%s/start" % util, {})
from http_client import upload as _upload  # v4: a new upload is needed before resubmitting
ravi.get("/checklist/items/" + util)
_upload(ravi, "/checklist/items/%s/documents" % util, "readings.pdf", b"%PDF-1.4\n%%EOF\n", {"title": "Temperature readings"})
ravi.post("/checklist/items/%s/submit" % util, {"note": "Readings added: 21-23 C."})
mgr.get("/checklist/items/" + util)
mgr.post("/checklist/items/%s/review" % util, {"decision": "APPROVED", "comment": "Thanks."})
mgr.post("/checklist/items/%s/review" % req, {"decision": "APPROVED", "comment": "Signed and complete."})
check("manager approves both", sql("select count(*) from project_checklist_items where id in (%s,%s) and status='APPROVED'" % (req, util)) == "2")
mgr.post("/checklist/items/%s/complete" % util, {})
check("manager completes an approved item", sql("select status from project_checklist_items where id=%s" % util) == "COMPLETED")
mgr.post("/checklist/items/%s/not-applicable" % train, {"reason": "Users were trained on this model last year."})
check("manager marks an item not applicable with a reason", sql("select status from project_checklist_items where id=%s" % train) == "NOT_APPLICABLE")
doc = sql("select id from checklist_documents where item_id=%s" % req)
mgr.post("/checklist/documents/%s/visibility" % doc, {"visible": "1"})

# Client
st, h, body = cli.get("/client/dashboard")
check("client dashboard shows progress 40% (2 of 5 applicable)", "40%" in body, re.findall(r"\d+%", body))
st, h, body = cli.get("/client/projects/1")
b = t(body)
check("client sees item statuses and approved document", "Approve the user requirements" in b and "Signed URS" in b)
check("client sees no internal comments or employee names", "Please add the room temperature readings." not in b and "Ravi Kumar" not in b and "Signed and complete." not in b)
st, h, body = cli.get("/client/projects/1/documents/%s" % doc, follow=False)
check("client downloads the approved document", st == 200 and body.startswith("%PDF"), st)
other = sql("select id from projects where client_user_id is null or client_user_id<>7 limit 1")
st, h, body = cli.get("/client/projects/%s" % other, follow=False)
check("client cannot open another client's project", st in (403, 404), st)
for path in ["/checklist/items/" + req, "/reviews", "/audit-logs", "/admin/users", "/manager/projects", "/employee/home"]:
    st, h, body = cli.get(path, follow=False)
    check("client blocked from " + path, st in (302, 403), st)
for path in ["/reviews", "/audit-logs", "/admin/users", "/manager/projects/1", "/client/dashboard"]:
    st, h, body = emp.get(path, follow=False)
    check("employee blocked from " + path, st in (302, 403), st)
for path in ["/admin/users", "/admin/templates"]:
    st, h, body = mgr.get(path, follow=False)
    check("manager blocked from " + path, st in (302, 403), st)

# Records
st, h, body = mgr.get("/manager/projects/1")
check("Project Activity section still shown and filled", 'data-tab="activity"' in body and int(sql("select count(*) from activity_logs")) > int(before["activity_logs"]))
st, h, body = admin.get("/audit-logs")
check("audit logs show 10 records per page", t(body).count("<tr") - 1 <= 10 and re.search(r"Showing 1.10 of \d+ records", t(body)) is not None, re.findall(r"Showing[^<]*", t(body)))
for a in ["USER_CREATED", "CHECKLIST_TEMPLATE_APPLIED", "CHECKLIST_ITEM_ASSIGNED", "CHECKLIST_ITEM_CLAIMED", "CHECKLIST_ITEM_SUBMITTED", "LOGIN_FAILED",
          "CHECKLIST_CHANGES_REQUESTED", "CHECKLIST_ITEM_APPROVED", "CHECKLIST_ITEM_COMPLETED", "CHECKLIST_ITEM_NOT_APPLICABLE", "DOCUMENT_UPLOADED", "DOCUMENT_DOWNLOADED"]:
    check("audit has " + a, sql("select count(*) from audit_logs where action='%s'" % a) != "0", sql("select distinct action from audit_logs"))
check("no passwords in audit logs", sql("select count(*) from audit_logs where concat_ws(' ',details,new_value,previous_value) like '%%Ravi@12345%%'") == "0")
check("existing users and projects kept", int(sql("select count(*) from users")) == int(before["users"]) + 1 and sql("select count(*) from projects") == before["projects"])

passed = sum(1 for _, ok in results if ok)
print("\n%d of %d checks passed" % (passed, len(results)))
sys.exit(0 if passed == len(results) else 1)
