"""Phase C + D tests: client links, project teams, templates, project checklists, allocation and workflow.
Run against a TEST database only (it changes data), after tests/reset_test_db.sh."""
import re, sys, subprocess, threading
sys.path.insert(0, __import__("os").path.dirname(__file__))
from http_client import Session, flash

results = []
def check(name, cond, info=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else "  -> " + str(info)[:300]))

def sql(q):
    return subprocess.run(["sudo", "mysql", "-N", "-B", "checklist_mgmt", "-e", q], capture_output=True, text=True).stdout.strip()

admin = Session(); admin.login("admin@checklist.local", "Admin@123")
mgr = Session(); mgr.login("manager@checklist.local", "Manager@123")        # manages projects 1, 2, 4
priya = Session(); priya.login("priya.shah@checklist.local", "Manager@123")  # manages project 3
emp = Session(); emp.login("employee@checklist.local", "Employee@123")       # id 4
maya = Session(); maya.login("maya.lin@checklist.local", "Employee@123")     # id 5
cli = Session(); cli.login("client@checklist.local", "Client@123")           # id 7, linked to project 1

# ---------- second client with the same company name (company-name fallback must not leak) ----------
admin.get("/admin/users/new")
admin.post("/admin/users", dict(fullName="Second Client", email="second.client@checklist.local", phone="", department="Quality",
                                designation="QA Lead", role="CLIENT", status="ACTIVE", password="Client@12345", companyName="Northwind Labs"))
cli2_id = sql("select id from users where email='second.client@checklist.local'")
check("second client created", cli2_id != "", cli2_id)
cli2 = Session(); st, loc = cli2.login("second.client@checklist.local", "Client@12345")
check("second client can sign in", st == 302 and loc.endswith("/client/dashboard"), (st, loc))
st, h, body = cli2.get("/client/projects")
check("same-company client does not see another client's project", "PRJ-2026-0001" not in body, st)
st, h, body = cli2.get("/client/projects/1")
check("same-company client gets 403/404 on project 1", st in (403, 404), st)
st, h, body = cli.get("/client/projects/1")
check("linked client sees project 1", st == 200 and "PRJ-2026-0001" in body, st)
st, h, body = cli.get("/client/projects/2")
check("client cannot open an unlinked project", st in (403, 404), st)

# ---------- client account link on the project form ----------
mgr.get("/manager/projects/2/edit")
st, h, body = mgr.get("/manager/projects/2/edit")
check("project form has client account select", 'name="clientUserId"' in body)

# ---------- project team ----------
st, h, body = emp.get("/employee/projects/1")
check("employee not on team cannot open project", st == 403, st)
mgr.get("/manager/projects/1")
st, loc, body = mgr.post("/manager/projects/1/members", {"userId": "4"})
check("manager adds employee to team", sql("select count(*) from project_members where project_id=1 and user_id=4") == "1", flash(body))
mgr.post("/manager/projects/1/members", {"userId": "5"})
check("second employee added", sql("select count(*) from project_members where project_id=1 and user_id=5") == "1")
st, loc, body = mgr.post("/manager/projects/1/members", {"userId": "6"})
check("inactive employee cannot be added", sql("select count(*) from project_members where project_id=1 and user_id=6") == "0", flash(body))
st, loc, body = mgr.post("/manager/projects/1/members", {"userId": "7"})
check("client cannot be added to team", sql("select count(*) from project_members where project_id=1 and user_id=7") == "0", flash(body))
check("team change audited", sql("select count(*) from audit_logs where action='PROJECT_MEMBER_ADDED' and project_id=1") == "2")
priya.get("/manager/dashboard")
st, loc, body = priya.post("/manager/projects/1/members", {"userId": "4"})
check("other manager cannot change project 1 team", st in (302, 403) and sql("select count(*) from audit_logs where action='PROJECT_MEMBER_ADDED' and actor_user_id=3") == "0", st)
st, h, body = emp.get("/employee/projects/1")
check("team member can open project", st == 200 and "PRJ-2026-0001" in body, st)
st, h, body = emp.get("/employee/projects/2")
check("employee still blocked from other projects", st == 403, st)

# ---------- templates (admin only) ----------
st, h, body = mgr.get("/admin/templates")
check("manager blocked from templates", st == 403, st)
admin.get("/admin/templates")
st, loc, body = admin.post("/admin/templates", {"name": "CSV Starter", "category": "Computer System Validation", "description": "Basic validation steps"})
tid = sql("select id from checklist_templates where name='CSV Starter'")
check("admin creates template", tid != "", flash(body))
st, loc, body = admin.post("/admin/templates", {"name": "CSV Starter"})
check("duplicate template name refused", sql("select count(*) from checklist_templates where name='CSV Starter'") == "1", flash(body))
admin.post("/admin/templates/%s/sections" % tid, {"name": "Planning"})
admin.post("/admin/templates/%s/sections" % tid, {"name": "Testing"})
s1 = sql("select id from checklist_template_sections where template_id=%s and name='Planning'" % tid)
s2 = sql("select id from checklist_template_sections where template_id=%s and name='Testing'" % tid)
admin.post("/admin/templates/%s/items" % tid, {"sectionId": s1, "title": "Validation plan approved", "priority": "HIGH", "evidenceRequired": "on"})
admin.post("/admin/templates/%s/items" % tid, {"sectionId": s1, "title": "Risk assessment", "priority": "MEDIUM"})
admin.post("/admin/templates/%s/items" % tid, {"sectionId": s2, "title": "IQ protocol executed", "priority": "MEDIUM"})
admin.post("/admin/templates/%s/items" % tid, {"sectionId": s2, "title": "Retired step", "priority": "LOW"})
check("four steps added", sql("select count(*) from checklist_template_items where template_id=%s" % tid) == "4")
retired = sql("select id from checklist_template_items where title='Retired step'")
admin.post("/admin/templates/%s/items/%s/deactivate" % (tid, retired), {"reason": "This step is no longer used by the team."})
check("step deactivated", sql("select is_active from checklist_template_items where id=%s" % retired) == "0")
risk = sql("select id from checklist_template_items where title='Risk assessment'")
admin.post("/admin/templates/%s/items/%s/move-up" % (tid, risk))
check("step moved up", sql("select title from checklist_template_items where section_id=%s order by sort_order, id limit 1" % s1) == "Risk assessment")
admin.post("/admin/templates/%s/items/%s/move-down" % (tid, risk))
st, loc, body = admin.post("/admin/templates/%s/edit" % tid, {"name": "CSV Starter", "category": "Computer System Validation", "description": "Basic validation steps"})
check("template no-change message", "No changes detected. Nothing to update." in body, flash(body))
check("template changes audited", sql("select count(*) from audit_logs where module='CHECKLIST_TEMPLATES'") != "0")
st, h, body = admin.get("/admin/templates/" + tid)
check("template page lists sections and steps", "Planning" in body and "IQ protocol executed" in body)

# ---------- apply template to project 1 ----------
mgr.get("/manager/projects/1")
st, loc, body = mgr.post("/checklist/projects/1/apply-template", {"templateId": tid, "dueDate": "2027-01-15"})
check("template applied: 3 active steps copied", sql("select count(*) from project_checklist_items where project_id=1") == "3", flash(body))
check("inactive step not copied", sql("select count(*) from project_checklist_items where title='Retired step'") == "0")
st, loc, body = mgr.post("/checklist/projects/1/apply-template", {"templateId": tid})
check("same template cannot be applied twice", sql("select count(*) from project_checklist_items where project_id=1") == "3", flash(body))
st, loc, body = priya.post("/checklist/projects/1/apply-template", {"templateId": tid})
check("other manager cannot apply template to project 1", sql("select count(*) from project_checklist_items where project_id=1") == "3", st)
mgr.post("/checklist/projects/1/items", {"title": "Internal sign-off", "section": "Closeout", "priority": "LOW", "clientVisible": "0"})
check("custom item added", sql("select count(*) from project_checklist_items where project_id=1") == "4")
st, h, body = mgr.get("/manager/projects/1")
check("checklist tab shows items and progress", "Validation plan approved" in body and "0% complete" in body)

plan = sql("select id from project_checklist_items where title='Validation plan approved'")
risk_i = sql("select id from project_checklist_items where title='Risk assessment'")
iq = sql("select id from project_checklist_items where title='IQ protocol executed'")
internal = sql("select id from project_checklist_items where title='Internal sign-off'")

# ---------- simultaneous claims ----------
emp.get("/employee/home"); maya.get("/employee/home")
out = {}
def claim(s, key):
    out[key] = s.post("/checklist/items/%s/claim" % risk_i, {})
t1 = threading.Thread(target=claim, args=(emp, "emp")); t2 = threading.Thread(target=claim, args=(maya, "maya"))
t1.start(); t2.start(); t1.join(); t2.join()
holder = sql("select assigned_to from project_checklist_items where id=%s" % risk_i)
check("simultaneous claims: exactly one winner", holder in ("4", "5") and sql("select count(*) from audit_logs where action='CHECKLIST_ITEM_CLAIMED' and record_id=%s" % risk_i) == "1", holder)
loser = maya if holder == "4" else emp
st, loc, body = loser.post("/checklist/items/%s/claim" % risk_i, {})
check("second claim refused with message", "already taken" in body, flash(body))
check("claim stored as self allocation", sql("select concat(status,'|',allocation_mode) from project_checklist_items where id=%s" % risk_i) == "ASSIGNED|SELF")
winner = emp if holder == "4" else maya
st, loc, body = winner.post("/checklist/items/%s/release" % risk_i, {})
check("self-claimed item can be released", sql("select concat(status,'|',coalesce(assigned_to,'none')) from project_checklist_items where id=%s" % risk_i) == "OPEN|none", flash(body))

# race 10 more times for confidence
wins_ok = True
for n in range(10):
    sql("update project_checklist_items set status='OPEN', assigned_to=NULL, assigned_by=NULL, allocation_mode=NULL where id=%s" % risk_i)
    before = int(sql("select count(*) from audit_logs where action='CHECKLIST_ITEM_CLAIMED'"))
    ts = [threading.Thread(target=claim, args=(s, k)) for s, k in ((emp, "a"), (maya, "b"))]
    [t.start() for t in ts]; [t.join() for t in ts]
    if int(sql("select count(*) from audit_logs where action='CHECKLIST_ITEM_CLAIMED'")) - before != 1: wins_ok = False
check("10 more simultaneous-claim races: one winner each time", wins_ok)
sql("update project_checklist_items set status='OPEN', assigned_to=NULL, assigned_by=NULL, allocation_mode=NULL where id=%s" % risk_i)

# ---------- manager assignment ----------
st, loc, body = mgr.post("/checklist/items/%s/assign" % plan, {"userId": "4"})
check("manager assigns item to team member", sql("select concat(status,'|',assigned_to,'|',allocation_mode) from project_checklist_items where id=%s" % plan) == "ASSIGNED|4|MANAGER", flash(body))
st, loc, body = mgr.post("/checklist/items/%s/assign" % iq, {"userId": "1"})
check("cannot assign to a non-employee", sql("select coalesce(assigned_to,'none') from project_checklist_items where id=%s" % iq) == "none", flash(body))
st, loc, body = emp.post("/checklist/items/%s/release" % plan, {})
check("manager-assigned item cannot be released by employee", sql("select assigned_to from project_checklist_items where id=%s" % plan) == "4", flash(body))
st, loc, body = maya.post("/checklist/items/%s/start" % plan, {})
check("non-holder cannot start item", sql("select status from project_checklist_items where id=%s" % plan) == "ASSIGNED", flash(body))
st, loc, body = mgr.post("/manager/projects/1/members/4/remove", {})
check("cannot remove member who holds open items", sql("select count(*) from project_members where project_id=1 and user_id=4") == "1", flash(body))

# ---------- workflow ----------
emp.post("/checklist/items/%s/start" % plan, {})
check("holder starts work", sql("select status from project_checklist_items where id=%s" % plan) == "IN_PROGRESS")
st, loc, body = emp.post("/checklist/items/%s/submit" % plan, {"note": "Done"})
check("evidence-required item cannot be submitted without a document", sql("select status from project_checklist_items where id=%s" % plan) == "IN_PROGRESS", flash(body))
sql("update project_checklist_items set evidence_required=0 where id=%s" % plan)  # documents arrive in the next phase
st, loc, body = emp.post("/checklist/items/%s/submit" % plan, {"note": "Plan attached in DMS, version 2."})
check("holder submits for review", sql("select status from project_checklist_items where id=%s" % plan) == "SUBMITTED", flash(body))
check("submission note stored as comment", sql("select body from checklist_item_comments where item_id=%s" % plan) == "Plan attached in DMS, version 2.")
st, loc, body = mgr.post("/checklist/items/%s/assign" % plan, {"userId": "5"})
check("reassignment blocked while waiting for review", sql("select assigned_to from project_checklist_items where id=%s" % plan) == "4", flash(body))
st, loc, body = emp.post("/checklist/items/%s/review" % plan, {"decision": "APPROVED"})
check("employee cannot approve", sql("select status from project_checklist_items where id=%s" % plan) == "SUBMITTED", flash(body))
st, loc, body = priya.post("/checklist/items/%s/review" % plan, {"decision": "APPROVED"})
check("manager of another project cannot approve", sql("select status from project_checklist_items where id=%s" % plan) == "SUBMITTED", st)
mgr.post("/checklist/items/%s/start-review" % plan, {})
check("reviewer takes item into review", sql("select status from project_checklist_items where id=%s" % plan) == "UNDER_REVIEW")
st, loc, body = mgr.post("/checklist/items/%s/review" % plan, {"decision": "CHANGES_REQUESTED", "comment": "short"})
check("request changes needs a real comment", sql("select status from project_checklist_items where id=%s" % plan) == "UNDER_REVIEW", flash(body))
mgr.post("/checklist/items/%s/review" % plan, {"decision": "CHANGES_REQUESTED", "comment": "Add the signed approval page to the plan."})
check("changes requested", sql("select status from project_checklist_items where id=%s" % plan) == "CHANGES_REQUESTED")
st, h, body = emp.get("/checklist/items/" + plan)
check("employee sees reviewer comment", "Add the signed approval page to the plan." in body and "Changes requested" in body)
check("employee does not see internal audit trail", "Audit trail" not in body)
st, h, body = emp.get("/employee/home")
check("item shows under Changes Requested", "Changes Requested (1)" in body, re.findall(r"Changes Requested \(\d+\)", body))
st, loc, body = emp.post("/checklist/items/%s/submit" % plan, {})
check("v4: resubmit without a new upload refused", sql("select status from project_checklist_items where id=%s" % plan) == "CHANGES_REQUESTED"
      and "Upload a new version before resubmitting." in body, flash(body))
from http_client import upload as _upload
emp.get("/checklist/items/" + plan)
_upload(emp, "/checklist/items/%s/documents" % plan, "plan-signed.pdf", b"%PDF-1.4\n%%EOF\n", {"title": "Signed plan"})
emp.post("/checklist/items/%s/submit" % plan, {})
mgr.post("/checklist/items/%s/review" % plan, {"decision": "APPROVED", "comment": "Looks good."})
check("approved after resubmission", sql("select status from project_checklist_items where id=%s" % plan) == "APPROVED")
check("two review records kept", sql("select count(*) from checklist_item_reviews where item_id=%s" % plan) == "2")
mgr.post("/checklist/items/%s/complete" % plan, {})
check("manager marks completed", sql("select status from project_checklist_items where id=%s" % plan) == "COMPLETED")
st, loc, body = mgr.post("/checklist/items/%s/edit" % plan, {"title": "Changed"})
check("completed item cannot be edited", sql("select title from project_checklist_items where id=%s" % plan) == "Validation plan approved", flash(body))

# NA and reopen
st, loc, body = mgr.post("/checklist/items/%s/not-applicable" % iq, {"reason": "no"})
check("not applicable needs a reason", sql("select status from project_checklist_items where id=%s" % iq) == "OPEN", flash(body))
mgr.post("/checklist/items/%s/not-applicable" % iq, {"reason": "No installation needed for this SaaS system."})
check("marked not applicable with reason", sql("select concat(status,'|',na_reason) from project_checklist_items where id=%s" % iq) == "NOT_APPLICABLE|No installation needed for this SaaS system.")
st, h, body = mgr.get("/manager/projects/1")
check("progress counts approved over applicable (1 of 3 = 33%)", "33% complete" in body, re.findall(r"\d+% complete", body))
mgr.post("/checklist/items/%s/reopen" % iq, {})
check("reopened item back to Open", sql("select status from project_checklist_items where id=%s" % iq) == "OPEN")

# item edit no-change + change
st, h, body = mgr.get("/checklist/items/" + iq)
form = {"title": "IQ protocol executed", "section": "Testing", "description": "", "priority": "MEDIUM", "dueDate": "2027-01-15", "evidenceNotes": "", "clientVisible": "1"}
st, loc, body = mgr.post("/checklist/items/%s/edit" % iq, form)
check("item edit with no change shows message", "No changes detected. Nothing to update." in body, flash(body))
st, loc, body = mgr.post("/checklist/items/%s/edit" % iq, dict(form, priority="HIGH"))
check("item edit saves and audits", sql("select priority from project_checklist_items where id=%s" % iq) == "HIGH"
      and sql("select count(*) from audit_logs where action='CHECKLIST_ITEM_UPDATED' and record_id=%s" % iq) == "1", flash(body))

# ---------- access ----------
st, h, body = cli.get("/checklist/items/" + plan)
check("client blocked from internal item page", st == 403, st)
st, loc, body = cli.post("/checklist/items/%s/comment" % plan, {"body": "hello"})
check("client cannot post to checklist", st == 403, st)
st, h, body = priya.get("/checklist/items/" + plan)
check("manager of another project cannot open item", st == 403, st)
outsider = Session(); outsider.login("employee@checklist.local", "Employee@123")
st, h, body = maya.get("/checklist/items/" + plan)
check("team member can read item", st == 200)
st, loc, body = mgr.post("/checklist/items/%s/claim" % iq, {})
check("manager cannot self-claim", sql("select coalesce(assigned_to,'none') from project_checklist_items where id=%s" % iq) == "none", flash(body))
st, loc, body = emp.post("/checklist/items/%s/claim" % iq, {}, csrf=False, follow=False)
check("claim without CSRF token refused", st == 403 and sql("select coalesce(assigned_to,'none') from project_checklist_items where id=%s" % iq) == "none", st)
st, loc, body = emp.post("/checklist/items/%s/comment" % plan, {"body": "<script>alert(1)</script>"})
st, h, body = emp.get("/checklist/items/" + plan)
check("comment text is escaped", "<script>alert(1)</script>" not in body and "&lt;script&gt;" in body)
st, loc, body = emp.post("/checklist/items/%s/claim" % iq, {"returnTo": "//evil.example.com/x"}, follow=False)
check("open redirect through returnTo refused", loc is not None and "evil.example.com" not in loc, loc)

# archived project is read-only
sql("update project_checklist_items set status='OPEN', assigned_to=NULL, allocation_mode=NULL where id=%s" % iq)
mgr.get("/manager/projects/1")
mgr.post("/manager/projects/1/archive", {"archiveReason": "COMPLETED"})
st, loc, body = emp.post("/checklist/items/%s/claim" % iq, {})
check("archived project: claims refused", sql("select coalesce(assigned_to,'none') from project_checklist_items where id=%s" % iq) == "none", flash(body))
st, h, body = emp.get("/employee/projects/1")
check("archived project hidden from employee", st == 403, st)
st, h, body = cli.get("/client/projects/1")
check("archived project hidden from client", st in (403, 404), st)
mgr.post("/manager/projects/1/restore", {})
check("restore keeps checklist", sql("select count(*) from project_checklist_items where project_id=1") == "4")

# pages render
for s, path in ((emp, "/employee/home"), (emp, "/employee/projects"), (admin, "/admin/templates"), (admin, "/manager/projects/1"), (mgr, "/checklist/items/" + internal)):
    st, h, body = s.get(path)
    check("page renders: " + path, st == 200 and "Exception" not in body, st)

passed = sum(1 for _, ok in results if ok)
print("\n%d of %d checks passed" % (passed, len(results)))
sys.exit(0 if passed == len(results) else 1)
