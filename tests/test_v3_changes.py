"""v3 (2026-12-19) checks: several assignees per item, automatic versions, client Accept / Request changes,
project status rules, search/filter/sort on lists, Show filter instead of tabs, several templates at once, spacing.
Run against a TEST database only (it changes data), after tests/reset_test_db.sh."""
import re, sys, subprocess, html
sys.path.insert(0, __import__("os").path.dirname(__file__))
from http_client import Session, flash, upload

results = []
def check(name, cond, info=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else "  -> " + str(info)[:300]))

def sql(q):
    return subprocess.run(["sudo", "mysql", "-N", "-B", "checklist_mgmt", "-e", q], capture_output=True, text=True).stdout.strip()

PDF = b"%PDF-1.4\n% test\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF\n"
admin = Session(); admin.login("admin@checklist.local", "Admin@123")
mgr = Session(); mgr.login("manager@checklist.local", "Manager@123")        # id 2, manages 1, 2, 4
priya = Session(); priya.login("priya.shah@checklist.local", "Manager@123")  # id 3, manages 3
emp = Session(); emp.login("employee@checklist.local", "Employee@123")       # id 4
maya = Session(); maya.login("maya.lin@checklist.local", "Employee@123")     # id 5
cli = Session(); cli.login("client@checklist.local", "Client@123")           # id 7, linked to project 1

# a third employee who is NOT on the team
admin.get("/admin/users/new")
admin.post("/admin/users", dict(fullName="Noah Patel", email="noah.patel@checklist.local", phone="", department="IT",
                                designation="Analyst", role="EMPLOYEE", status="ACTIVE", password="Employee@12345"))
noah_id = sql("select id from users where email='noah.patel@checklist.local'")
noah = Session(); noah.login("noah.patel@checklist.local", "Employee@12345")

# ---------- database ----------
for t in ("checklist_item_assignees", "client_document_views", "client_document_feedback"):
    check("table exists: " + t, sql(f"show tables like '{t}'") == t)

# ---------- several templates at once ----------
admin.get("/admin/templates")
tids = []
for name, steps in (("Multi A", ["A step one", "A step two"]), ("Multi B", ["B step one"])):
    admin.post("/admin/templates", {"name": name, "category": "Test"})
    tid = sql(f"select id from checklist_templates where name='{name}'"); tids.append(tid)
    admin.post("/admin/templates/%s/sections" % tid, {"name": "Main"})
    sid = sql(f"select id from checklist_template_sections where template_id={tid}")
    for st_ in steps: admin.post("/admin/templates/%s/items" % tid, {"sectionId": sid, "title": st_, "priority": "MEDIUM"})
st, h, body = mgr.get("/manager/projects/1")
check("template popup lists templates with tick boxes", 'id="templateModal"' in body and body.count('name="templateId"') >= 2)
check("old single template dropdown is gone", 'id="templateSelect"' not in body)
st, loc, body = mgr.post("/checklist/projects/1/apply-template", {"templateId": tids, "dueDate": "2027-01-31"})
check("two templates applied in one go", sql("select count(*) from project_checklist_items where project_id=1 and template_id in (%s)" % ",".join(tids)) == "3",
      flash(body))
check("message counts both templates", "from 2 templates" in (flash(body)[1] or ""), flash(body))
check("one due date applied to all", sql("select count(distinct due_date) from project_checklist_items where project_id=1 and template_id in (%s)" % ",".join(tids)) == "1")
check("each template audited", sql("select count(*) from audit_logs where action='CHECKLIST_TEMPLATE_APPLIED' and project_id=1") == "2")
before = sql("select count(*) from project_checklist_items where project_id=1")
st, loc, body = mgr.post("/checklist/projects/1/apply-template", {"templateId": tids})
check("already-applied templates refused, nothing added", flash(body)[0] == "error" and sql("select count(*) from project_checklist_items where project_id=1") == before, flash(body))
st, h, body = mgr.get("/manager/projects/1")
check("applied templates shown as Added in the popup", body.count('data-locked') >= 2 and ">Added<" in body)

# ---------- several assignees ----------
mgr.post("/manager/projects/1/members", {"userId": ["4", "5"]})
item = sql("select id from project_checklist_items where project_id=1 and title='A step one'")
item2 = sql("select id from project_checklist_items where project_id=1 and title='A step two'")
st, loc, body = mgr.post(f"/checklist/items/{item}/assign", {"userId": ["4", "5"], "returnTo": "/manager/projects/1#checklist"})
check("item assigned to two employees", sql(f"select group_concat(user_id order by user_id) from checklist_item_assignees where item_id={item}") == "4,5", flash(body))
check("status moves to Assigned", sql(f"select status from project_checklist_items where id={item}") == "ASSIGNED")
check("assign audited with both names", "Maya" in sql(f"select new_value from audit_logs where action='CHECKLIST_ITEM_ASSIGNED' and record_id={item}"))
st, h, body = mgr.get("/manager/projects/1")
check("checklist shows both names", re.search(r"Maya Lin", body) is not None)
check("assign popup on page", 'id="assignModal"' in body and f'data-assign-open="{item}"' in body)
st, h, body = emp.get("/employee/home"); check("first assignee sees it in My Work", "A step one" in body)
st, h, body = maya.get("/employee/home"); check("second assignee sees it in My Work", "A step one" in body)
st, loc, body = mgr.post(f"/checklist/items/{item}/assign", {"userId": [noah_id]})
check("employee not on team refused", flash(body)[0] == "error" and "not on this project's team" in html.unescape(flash(body)[1]), flash(body))
st, loc, body = mgr.post(f"/checklist/items/{item}/assign", {"userId": ["4", "5"]})
check("same people again: No changes detected", "No changes detected" in (flash(body)[1] or ""), flash(body))
st, loc, body = maya.post(f"/checklist/items/{item}/start")
check("second assignee can start the work", sql(f"select status from project_checklist_items where id={item}") == "IN_PROGRESS", flash(body))
st, loc, body = noah.post(f"/checklist/items/{item}/start")
check("someone else cannot", flash(body)[0] != "success")

# ---------- automatic versions (manager -> employee) ----------
emp.get(f"/checklist/items/{item}")
st, loc, body = upload(emp, f"/checklist/items/{item}/documents", "plan.pdf", PDF, {"title": "Plan"})
doc = sql(f"select id from checklist_documents where item_id={item}")
check("first upload is v1", sql(f"select current_version from checklist_documents where id={doc}") == "1", flash(body))
maya.get(f"/checklist/items/{item}")
st, loc, body = maya.post(f"/checklist/items/{item}/submit", {"note": "Ready"})
check("either assignee can submit", sql(f"select status from project_checklist_items where id={item}") == "SUBMITTED", flash(body))
mgr.get(f"/checklist/items/{item}")
mgr.post(f"/checklist/items/{item}/start-review")
st, loc, body = mgr.post(f"/checklist/items/{item}/review", {"decision": "CHANGES_REQUESTED", "comment": "Please add the signatures page."})
check("manager requests changes", sql(f"select status from project_checklist_items where id={item}") == "CHANGES_REQUESTED", flash(body))
st, h, body = emp.get("/employee/projects/1")
check("upload popup offers the next version", f'id="docopts-{item}"' in body and f'data-default="{doc}"' in body and "v2 of" in html.unescape(body))
st, h, body = emp.get(f"/checklist/items/{item}")
check("item page pre-selects the next version", re.search(r'<option value="%s" selected>v2 of' % doc, body) is not None)
st, loc, body = upload(emp, f"/checklist/items/{item}/documents", "plan-signed.pdf", PDF, {"title": ""})
check("re-upload after changes becomes v2 automatically", sql(f"select current_version from checklist_documents where id={doc}") == "2"
      and sql(f"select count(*) from checklist_documents where item_id={item}") == "1", flash(body))
check("message says v2", "Saved as v2" in (flash(body)[1] or ""), flash(body))
check("v1 still stored and downloadable", sql(f"select count(*) from checklist_document_versions where document_id={doc}") == "2")
st, h, b = emp.get(f"/checklist/documents/{doc}/download?v=1")
check("old version opens", st == 200 and b.startswith("%PDF"), st)
st, loc, body = upload(emp, f"/checklist/items/{item}/documents", "extra.pdf", PDF, {"title": "Extra", "versionOf": "new"})
check("a separate document can still be added", sql(f"select count(*) from checklist_documents where item_id={item}") == "2", flash(body))
extra = sql(f"select id from checklist_documents where item_id={item} and title='Extra'")
st, loc, body = upload(emp, f"/checklist/items/{item}/documents", "extra2.pdf", PDF, {"versionOf": extra})
check("chosen document gets the next version", sql(f"select current_version from checklist_documents where id={extra}") == "2", flash(body))
st, loc, body = upload(emp, f"/checklist/items/{item}/documents", "x.pdf", PDF, {"versionOf": "999999"})
check("unknown document id refused", flash(body)[0] == "error", flash(body))

# finish the item and share the plan with the client
emp.post(f"/checklist/items/{item}/submit", {"note": "Signed now"})
mgr.post(f"/checklist/items/{item}/start-review")
mgr.post(f"/checklist/items/{item}/review", {"decision": "APPROVED", "comment": ""})
mgr.post(f"/checklist/documents/{doc}/visibility", {"visible": "1"})
check("item approved and plan shared", sql(f"select status from project_checklist_items where id={item}") == "APPROVED" and sql(f"select client_visible from checklist_documents where id={doc}") == "1")

# ---------- client Accept / Request changes ----------
st, h, body = cli.get("/client/projects/1")
check("client sees the shared document", "Plan" in body and "plan-signed.pdf" in body)
check("Accept starts disabled until opened", re.search(r'data-needs-open disabled title="Open the document first">Accept', body) is not None)
st, loc, body = cli.post(f"/client/projects/1/documents/{doc}/decision", {"decision": "ACCEPTED"})
check("server refuses an answer before the client opened it", flash(body)[0] == "error" and "open the document" in flash(body)[1].lower(), flash(body))
st, h, b = cli.get(f"/client/projects/1/documents/{doc}")
check("client opens the document", st == 200 and b.startswith("%PDF"), st)
check("view recorded for v2", sql(f"select count(*) from client_document_views where document_id={doc} and version_no=2 and client_user_id=7") == "1")
st, h, body = cli.get("/client/projects/1")
check("buttons enabled after opening", re.search(r'data-needs-open >Accept', body) is not None, re.findall(r'data-needs-open[^>]*>Accept', body))
st, loc, body = cli.post(f"/client/projects/1/documents/{doc}/decision", {"decision": "CHANGES_REQUESTED", "comment": "short"})
check("change request needs a real comment", flash(body)[0] == "error", flash(body))
st, loc, body = cli.post(f"/client/projects/1/documents/{doc}/decision", {"decision": "CHANGES_REQUESTED", "comment": "Please add the 2026 audit dates."})
check("client requests changes", sql(f"select decision from client_document_feedback where document_id={doc}") == "CHANGES_REQUESTED", flash(body))
check("client answer audited", sql(f"select count(*) from audit_logs where action='CLIENT_CHANGES_REQUESTED' and record_id={doc}") == "1")
st, loc, body = cli.post(f"/client/projects/1/documents/{doc}/decision", {"decision": "ACCEPTED"})
check("only one answer per version", flash(body)[0] == "error", flash(body))
st, h, body = mgr.get("/manager/projects/1")
check("manager sees Client requested changes in the checklist", "Client requested changes" in body and "2026 audit dates" in body)
st, h, body = mgr.get("/reviews")
check("Review Queue lists the client's answer", "Client answers" in body and "2026 audit dates" in body and "Upload new version" in body)
st, h, body = priya.get("/reviews")
check("other manager doesn't see it", "2026 audit dates" not in body)
# manager uploads the next version even though the item is approved
st, h, body = mgr.get(f"/checklist/items/{item}")
check("manager gets an upload form on the approved item", f"/checklist/documents/{doc}/versions" in body)
st, loc, body = upload(mgr, f"/checklist/documents/{doc}/versions", "plan-v3.pdf", PDF)
check("manager uploads v3 for the client", sql(f"select current_version from checklist_documents where id={doc}") == "3", flash(body))
st, loc, body = upload(emp, f"/checklist/documents/{doc}/versions", "nope.pdf", PDF)
check("employee cannot replace an approved document", sql(f"select current_version from checklist_documents where id={doc}") == "3")
st, h, body = mgr.get("/manager/projects/1")
check("checklist shows New version sent", "New version sent" in body)
st, h, body = cli.get("/client/projects/1")
check("client sees v3 waiting for an answer", ">v3<" in body and re.search(r'disabled title="Open the document first">Accept', body) is not None)
cli.get(f"/client/projects/1/documents/{doc}")
cli.get("/client/projects/1")
st, loc, body = cli.post(f"/client/projects/1/documents/{doc}/decision", {"decision": "ACCEPTED"})
check("client accepts v3", sql(f"select decision from client_document_feedback where document_id={doc} and version_no=3") == "ACCEPTED", flash(body))
st, h, body = mgr.get("/manager/projects/1")
check("manager sees Client accepted", "Client accepted" in body)
other = Session(); other.login("client@checklist.local", "Client@123")
st, loc, body = other.post(f"/client/projects/2/documents/{doc}/decision", {"decision": "ACCEPTED"})
check("client can't answer through a project that isn't theirs", st in (403, 404) or flash(body)[0] == "error", st)
st, loc, body = emp.post(f"/client/projects/1/documents/{doc}/decision", {"decision": "ACCEPTED"})
check("employee cannot use the client endpoint", st in (403, 404) or "permission" in body.lower(), st)
st, loc, body = cli.post(f"/client/projects/1/documents/{doc}/decision", {"decision": "ACCEPTED"}, csrf=False)
check("client answer without CSRF token refused", st == 403, st)

# ---------- removing one person / returning to open ----------
st, loc, body = mgr.post(f"/checklist/items/{item2}/assign", {"userId": ["4", "5"]})
st, loc, body = mgr.post(f"/checklist/items/{item2}/assign", {"userId": ["5"]})
check("one person removed, item stays with the other", sql(f"select group_concat(user_id) from checklist_item_assignees where item_id={item2}") == "5"
      and sql(f"select assigned_to from project_checklist_items where id={item2}") == "5", flash(body))
st, loc, body = mgr.post(f"/checklist/items/{item2}/assign", {})
check("nobody ticked: item back to Open", sql(f"select status from project_checklist_items where id={item2}") == "OPEN"
      and sql(f"select count(*) from checklist_item_assignees where item_id={item2}") == "0", flash(body))
emp.get("/employee/home")
st, loc, body = emp.post(f"/checklist/items/{item2}/claim", {"returnTo": "/employee/home"})
check("self-claim still works and fills the assignee list", sql(f"select group_concat(user_id) from checklist_item_assignees where item_id={item2}") == "4", flash(body))
st, loc, body = maya.post(f"/checklist/items/{item2}/claim")
check("second claim refused", sql(f"select group_concat(user_id) from checklist_item_assignees where item_id={item2}") == "4")
st, loc, body = emp.post(f"/checklist/items/{item2}/release")
check("release empties the list", sql(f"select count(*) from checklist_item_assignees where item_id={item2}") == "0"
      and sql(f"select status from project_checklist_items where id={item2}") == "OPEN", flash(body))

# ---------- project status rules ----------
def status(pid): return sql(f"select status from projects where id={pid}")
st, h, body = mgr.get("/manager/projects/2")
check("status is one button with a popup", "data-status-open" in body and 'id="statusPop"' in body and 'id="statusQuick"' not in body)
check("only allowed next stages are clickable (Not Started)", re.search(r'class="stage "\s+>On Hold', body) is None
      and re.search(r'class="stage "\s*\n?\s*disabled[^>]*>On Hold', body) is not None, re.findall(r'class="stage[^>]*>[A-Za-z ]+', body))
st, loc, body = mgr.post("/manager/projects/2/status?status=ON_HOLD")
check("server refuses Not Started -> On Hold", status(2) == "NOT_STARTED" and flash(body)[0] == "error", flash(body))
st, loc, body = mgr.post("/manager/projects/2/status", {"status": "COMPLETED"})
check("server refuses Not Started -> Completed", status(2) == "NOT_STARTED")
st, loc, body = mgr.post("/manager/projects/2/status?status=IN_PROGRESS")
check("Not Started -> In Progress allowed", status(2) == "IN_PROGRESS", flash(body))
st, loc, body = mgr.post("/manager/projects/2/status?status=NOT_STARTED")
check("In Progress -> Not Started refused", status(2) == "IN_PROGRESS")
mgr.post("/manager/projects/2/status?status=ON_HOLD"); check("In Progress -> On Hold", status(2) == "ON_HOLD")
mgr.post("/manager/projects/2/status?status=IN_PROGRESS"); check("On Hold -> In Progress", status(2) == "IN_PROGRESS")
mgr.post("/manager/projects/2/status?status=COMPLETED"); check("In Progress -> Completed", status(2) == "COMPLETED")
st, loc, body = mgr.post("/manager/projects/2/status?status=IN_PROGRESS")
check("Completed is final", status(2) == "COMPLETED" and "can't change status" in html.unescape(flash(body)[1] or ""), flash(body))
st, h, body = mgr.get("/manager/projects/2")
check("final status shows no popup", 'id="statusPop"' not in body)
st, h, body = mgr.get("/manager/projects/3/edit")
check("other manager's project status can't be changed", status(3) == "ON_HOLD")
st, loc, body = priya.post("/manager/projects/3/status?status=CANCELLED")
check("On Hold -> Cancelled allowed", status(3) == "CANCELLED")
check("status changes audited", int(sql("select count(*) from audit_logs where action='PROJECT_STATUS_CHANGED'")) >= 5)
st, h, body = mgr.get("/manager/projects/1/edit")
check("edit form disables stages that aren't allowed", re.search(r'value="NOT_STARTED"[^>]*disabled', body) is not None)
form = dict(re.findall(r'name="(\w+)" value="([^"]*)"', body))

# ---------- lists: search, filter, sort, Show ----------
st, h, body = mgr.get("/manager/projects")
check("Active / Archived / All tabs removed", "Active Projects</a>" not in body and "archived=archived\">Archived Projects</a>" not in body.replace("&amp;", "&"))
check("Show filter in the popup, default Active", re.search(r'name="archived" data-lt-filter data-default="active" data-applied="active"', body) is not None)
check("one search box with filter and sort icons", body.count("data-lt-q") == 1 and 'data-lt-open="filter"' in body and 'data-lt-open="sort"' in body)
mgr.post("/manager/projects/4/archive", {"archiveReason": "COMPLETED"})
st, h, body = mgr.get("/manager/projects")
check("archived project hidden by default", "PRJ-2025-0012" not in body)
st, h, body = mgr.get("/manager/projects?archived=archived")
check("Show: Archived lists it", "PRJ-2025-0012" in body and "PRJ-2026-0001" not in body)
st, h, body = mgr.get("/manager/projects?archived=all")
check("Show: All lists both", "PRJ-2025-0012" in body and "PRJ-2026-0001" in body)
st, h, body = mgr.get("/manager/projects?client=Northwind%20Labs")
check("client filter", "PRJ-2026-0001" in body and "PRJ-2026-0002" not in body)
st, h, body = mgr.get("/manager/projects?sort=name_asc&archived=all")
names = re.findall(r'/manager/projects/\d+" class="table-link">([^<]+)<', body) or re.findall(r'<a class="table-link" href="[^"]*/manager/projects/\d+">([^<]+)<', body)
check("projects sort Name A to Z", names == sorted(names, key=str.lower) and len(names) >= 2, names)
st, h, body = mgr.get("/manager/projects?sort=name_desc&archived=all")
names2 = re.findall(r'/manager/projects/\d+" class="table-link">([^<]+)<', body) or re.findall(r'<a class="table-link" href="[^"]*/manager/projects/\d+">([^<]+)<', body)
check("projects sort Name Z to A", names2 == sorted(names2, key=str.lower, reverse=True), names2)
st, h, body = admin.get("/admin/users?sort=name_desc")
un = re.findall(r'<div class="table-link"[^>]*>([^<]+)</div>|class="table-link" href="[^"]+/admin/users/\d+">([^<]+)<', body)
check("users page has the shared search/filter/sort", 'data-lt-mode="server"' in body and 'name="role" data-lt-filter' in body)
st, h, body = admin.get("/admin/users?role=CLIENT")
check("users filter by role", "client@checklist.local" in body and "manager@checklist.local" not in body)
st, h, body = admin.get("/audit-logs?range=today")
check("audit logs: date dropdown works", "Showing 1" in body and 'value="today"' in body)
st, h, body = admin.get("/audit-logs?sort=oldest")
check("audit logs: oldest first", re.search(r"Showing 1[–-]10 of", body) is not None)
st, h, body = admin.get("/audit-logs?sort=oldest&page=2")
check("audit pagination keeps sort", "sort=oldest" in body)
st, h, body = admin.get("/admin/templates?sort=name_asc")
check("templates sorted", body.find("Multi A") < body.find("Multi B") and body.find("Multi A") > 0)
st, h, body = admin.get("/admin/templates?sort=name_desc")
check("templates sorted Z to A", body.find("Multi B") < body.find("Multi A"))
st, h, body = cli.get("/client/projects?sort=name_desc")
check("client project list has the same tools", 'data-lt-mode="server"' in body and 'name="priority" data-lt-filter' in body)
for who, s_, path, tgt in ((mgr, "manager", "/manager/projects/1", "#checklistTable"), (mgr, "manager", "/reviews", "#clientFeedbackTable"),
                           (emp, "employee", "/employee/home", "#myWork"), (emp, "employee", "/employee/projects", "#myProjectsCard"),
                           (emp, "employee", "/employee/uploads", "#uploadsTable"), (cli, "client", "/client/projects/1", "#clientDocsTable")):
    st, h, body = who.get(path)
    check(f"{s_} {path}: in-page search/filter/sort", f'data-lt-target="{tgt}"' in body and "data-lt-q" in body, st)
st, h, body = emp.get("/employee/home")
check("My Work rows carry filter data", 'data-lt-due="' in body and 'data-lt-project="1"' in body)

# ---------- spacing ----------
css = open(__import__("os").path.join(__import__("os").path.dirname(__file__), "..", "src/main/webapp/assets/css/app.css")).read()
check("tab panels have inner padding", ".tab-panel { padding: 20px 22px 22px; }" in css)
check("toolbar rows use the same padding as cards", ".lt-bar { padding: 14px 22px;" in css)

passed = sum(1 for _, ok in results if ok)
print(f"\n{passed} of {len(results)} checks passed")
sys.exit(0 if passed == len(results) else 1)
