"""Add-to-team popup tests: the Team tab shows only the "Add to team" button, the popup lists every active
employee (team members locked), and several employees can be added in one submit.
Run against a TEST database only (it changes data), after tests/reset_test_db.sh."""
import re, sys, subprocess
sys.path.insert(0, __import__("os").path.dirname(__file__))
from http_client import Session, flash

results = []
def check(name, cond, info=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else "  -> " + str(info)[:300]))

def sql(q):
    return subprocess.run(["sudo", "mysql", "-N", "-B", "checklist_mgmt", "-e", q], capture_output=True, text=True).stdout.strip()

def members(pid):
    return sql(f"select group_concat(user_id order by user_id) from project_members where project_id={pid}")

admin = Session(); admin.login("admin@checklist.local", "Admin@123")
mgr = Session(); mgr.login("manager@checklist.local", "Manager@123")        # manages projects 1, 2, 4
priya = Session(); priya.login("priya.shah@checklist.local", "Manager@123")  # manages project 3
emp = Session(); emp.login("employee@checklist.local", "Employee@123")       # id 4

# a third active employee
admin.get("/admin/users/new")
admin.post("/admin/users", dict(fullName="Noah Patel", email="noah.patel@checklist.local", phone="", department="IT",
                                designation="Analyst", role="EMPLOYEE", status="ACTIVE", password="Employee@12345"))
noah = sql("select id from users where email='noah.patel@checklist.local'")
check("third employee created", noah != "", noah)

# ---------- page layout ----------
st, h, body = mgr.get("/manager/projects/1")
check("project page loads", st == 200, st)
check("old Add employee dropdown is gone", 'id="memberSelect"' not in body and ">Add employee<" not in body)
check("only one Add to team button opens the popup", body.count("data-team-picker-open") == 1)
check("popup is on the page", 'id="teamPickerModal"' in body and 'id="teamPickerForm"' in body)
rows = re.findall(r'<input type="checkbox" class="picker-check" name="userId" value="(\d+)"([^>]*)>', body)
ids = [r[0] for r in rows]
check("popup lists every active employee", set(ids) == {"4", "5", noah}, ids)
check("inactive employee not listed", "6" not in ids, ids)
check("clients and managers not listed", not ({"1", "2", "3", "7"} & set(ids)), ids)
check("nobody locked before anyone is on the team", all("disabled" not in r[1] for r in rows), rows)
check("Add button starts disabled", re.search(r'id="teamPickerSubmit" disabled', body) is not None)

# ---------- add several at once ----------
st, loc, body = mgr.post("/manager/projects/1/members", {"userId": ["4", "5"]})
check("two employees added in one submit", members(1) == "4,5", members(1))
check("success message names both", flash(body)[0] == "success" and "2 employees were added" in (flash(body)[1] or ""), flash(body))
check("each add logged in Activity", sql("select count(*) from activity_logs where action='PROJECT_MEMBER_ADDED' and entity_id=1") == "2")
check("each add in audit log", sql("select count(*) from audit_logs where action='PROJECT_MEMBER_ADDED' and project_id=1") == "2")

# ---------- team members show locked ----------
st, h, body = mgr.get("/manager/projects/1")
rows = dict(re.findall(r'<input type="checkbox" class="picker-check" name="userId" value="(\d+)"([^>]*)>', body))
check("team members still listed but locked", "disabled" in rows.get("4", "") and "disabled" in rows.get("5", ""), rows)
check("others selectable", "disabled" not in rows.get(noah, "disabled"), rows)
check("On team badge shown", body.count(">On team<") == 2, body.count(">On team<"))

# ---------- already on team is skipped, new one still added ----------
st, loc, body = mgr.post("/manager/projects/1/members", {"userId": ["4", noah]})
check("new employee added alongside one already on team", members(1) == ",".join(sorted(["4", "5", noah], key=int)), members(1))
check("message says who was already on the team", "Already on the team: Ethan Brooks" in (flash(body)[1] or ""), flash(body))
check("no duplicate audit for the skipped one", sql("select count(*) from audit_logs where action='PROJECT_MEMBER_ADDED' and project_id=1") == "3")
st, loc, body = mgr.post("/manager/projects/1/members", {"userId": ["4", "5"]})
check("all already on team gives an error", flash(body)[0] == "error", flash(body))

# ---------- employee can be on several projects ----------
st, h, body = mgr.get("/manager/projects/2")
rows = dict(re.findall(r'<input type="checkbox" class="picker-check" name="userId" value="(\d+)"([^>]*)>', body))
check("employee on another project is selectable here", "4" in rows and "disabled" not in rows["4"], rows)
mgr.post("/manager/projects/2/members", {"userId": ["4", "5", noah]})
check("same employees added to a second project", members(2) == ",".join(sorted(["4", "5", noah], key=int)), members(2))

# ---------- validation ----------
before = members(4)
st, loc, body = mgr.post("/manager/projects/4/members", {})
check("nothing selected is rejected", flash(body)[0] == "error" and members(4) == before, flash(body))
st, loc, body = mgr.post("/manager/projects/4/members", {"userId": ["5", "6"]})
check("inactive in the list rejects the whole submit", members(4) == before, members(4))
st, loc, body = mgr.post("/manager/projects/4/members", {"userId": ["5", "7"]})
check("client in the list rejects the whole submit", members(4) == before, members(4))
st, loc, body = mgr.post("/manager/projects/4/members", {"userId": ["5", "abc"]})
check("junk ids ignored, valid one added", members(4) == "5", members(4))

# ---------- permissions ----------
priya.get("/manager/dashboard")
st, loc, body = priya.post("/manager/projects/1/members", {"userId": ["4", "5"]})
check("other manager cannot add to project 1", sql("select count(*) from audit_logs where action='PROJECT_MEMBER_ADDED' and actor_user_id=3") == "0", st)
st, h, body = priya.get("/manager/projects/1")
check("other manager sees no popup", 'id="teamPickerModal"' not in body, st)
emp.get("/employee/home")
st, loc, body = emp.post("/manager/projects/3/members", {"userId": ["4"]})
check("employee cannot add members", members(3) in ("", "NULL"), (st, members(3)))
st, loc, body = mgr.post("/manager/projects/3/members", {"userId": ["4"]}, csrf=False)
check("missing CSRF token rejected", members(3) in ("", "NULL"), (st, members(3)))
admin.get("/manager/projects/3")
st, loc, body = admin.post("/manager/projects/3/members", {"userId": ["4", "5"]})
check("admin can add several to any project", members(3) == "4,5", members(3))

# ---------- archived project ----------
mgr.get("/manager/projects/2")
mgr.post("/manager/projects/2/archive", {"archiveReason": "COMPLETED"})
check("project 2 archived", sql("select is_archived from projects where id=2") == "1")
st, h, body = mgr.get("/manager/projects/2")
check("archived project has no Add to team", "data-team-picker-open" not in body)
st, loc, body = mgr.post("/manager/projects/2/members", {"userId": ["4"]})
check("cannot add to archived project", flash(body)[0] == "error", flash(body))

passed = sum(1 for _, ok in results if ok)
print(f"\n{passed}/{len(results)} checks passed")
sys.exit(0 if passed == len(results) else 1)
