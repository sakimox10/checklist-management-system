"""Phase B tests: user edit rules, Employee ID, deactivation with reason, status history, Central Audit Logs.
Run against a TEST database only (it changes data). Usage: python3 tests/test_phase_b_users_audit.py"""
import re, sys, subprocess
sys.path.insert(0, __import__("os").path.dirname(__file__))
from http_client import Session, flash

results = []
def check(name, cond, info=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else "  -> " + str(info)[:300]))

def sql(q):
    return subprocess.run(["sudo", "mysql", "-N", "-B", "checklist_mgmt", "-e", q], capture_output=True, text=True).stdout.strip()

admin = Session()
st, loc = admin.login("admin@checklist.local", "Admin@123")
check("admin login redirects to dashboard", st == 302 and loc.endswith("/admin/dashboard"), (st, loc))
check("login success recorded in audit log", sql("select count(*) from audit_logs where action='LOGIN_SUCCESS' and actor_user_id=1") != "0")

bad = Session()
st, loc = bad.login("admin@checklist.local", "WrongPass1!")
check("wrong password refused", st == 200)
row = sql("select actor_name, result, coalesce(details,'') from audit_logs where action='LOGIN_FAILED' order by id desc limit 1")
check("failed login recorded as FAILED", "FAILED" in row, row)
check("no password text stored in audit logs", sql("select count(*) from audit_logs where concat_ws(' ',previous_value,new_value,reason,details,actor_name) like '%WrongPass%'") == "0")

# --- edit: no-change
st, h, body = admin.get("/admin/users/4/edit")
check("edit page shows locked name/email/role", "(locked)" in body and 'name="fullName"' not in body and 'name="role"' not in body)
check("edit page shows editable Employee ID for employee", 'name="employeeId"' in body and "readonly" not in re.search(r'<input[^>]*name="employeeId"[^>]*>', body).group(0))
before = sql("select updated_at from users where id=4")
audit_before = sql("select count(*) from audit_logs")
form = dict(phone=sql("select coalesce(phone,'') from users where id=4"), department=sql("select department from users where id=4"),
            designation=sql("select designation from users where id=4"), employeeId="EMP001")
st, loc, body = admin.post("/admin/users/4/edit", form)
check("no-change edit shows exact message", "No changes detected. Nothing to update." in body, flash(body))
check("no-change edit leaves updated_at alone", sql("select updated_at from users where id=4") == before)
check("no-change edit writes no audit record", sql("select count(*) from audit_logs") == audit_before)

# --- edit: duplicate Employee ID
admin.get("/admin/users/4/edit")
st, loc, body = admin.post("/admin/users/4/edit", dict(form, employeeId="EMP002"))
check("duplicate Employee ID refused with exact message", "This Employee ID already exists. Please enter a different ID." in body, flash(body))
check("duplicate refused leaves ID unchanged", sql("select employee_id from users where id=4") == "EMP001")
admin.get("/admin/users/4/edit")
st, loc, body = admin.post("/admin/users/4/edit", dict(form, employeeId="EMP02X"))
check("bad Employee ID format refused", "EMP followed by at least 3 digits" in body, flash(body))

# --- edit: real change of Employee ID + phone, and name/email/role posted anyway are ignored
admin.get("/admin/users/4/edit")
st, loc, body = admin.post("/admin/users/4/edit", dict(form, employeeId="emp010", phone="555-0199",
                                                         fullName="Hacked Name", email="x@y.z", role="ADMIN"))
check("real edit shows exact success message", "Changes saved successfully." in body, flash(body))
check("Employee ID changed and upper-cased", sql("select employee_id from users where id=4") == "EMP010")
check("phone changed", sql("select phone from users where id=4") == "555-0199")
check("locked fields ignored", sql("select concat(full_name,'|',email,'|',role) from users where id=4") != "Hacked Name|x@y.z|ADMIN"
      and sql("select role from users where id=4") == "EMPLOYEE")
check("EMPLOYEE_ID_CHANGED audited with old and new", sql("select concat(previous_value,'>',new_value) from audit_logs where action='EMPLOYEE_ID_CHANGED' order by id desc limit 1") == "EMP001>EMP010")
check("EMPLOYEE_UPDATED audited with phone change", "555-0199" in sql("select new_value from audit_logs where action='EMPLOYEE_UPDATED' order by id desc limit 1"))
check("old ID retired, not reusable", sql("select count(*) from employee_id_registry where employee_id='EMP001' and retired_at is not null") == "1")
admin.get("/admin/users/5/edit")
f5 = dict(phone="", department=sql("select department from users where id=5"), designation=sql("select designation from users where id=5"), employeeId="EMP001")
st, loc, body = admin.post("/admin/users/5/edit", f5)
check("retired ID EMP001 cannot be given to someone else", "This Employee ID already exists. Please enter a different ID." in body, flash(body))

# --- new employee gets next free ID, skipping the manual EMP010
admin.get("/admin/users/new")
st, loc, body = admin.post("/admin/users", dict(fullName="Test Hire", email="test.hire@checklist.local", phone="", department="QA",
                                              designation="Analyst", role="EMPLOYEE", status="ACTIVE", password="Hire@12345"))
newid = sql("select employee_id from users where email='test.hire@checklist.local'")
check("new employee gets an ID above manual EMP010", newid == "EMP011", newid)
admin.get("/admin/users/new")
admin.post("/admin/users", dict(fullName="Test Manager", email="test.mgr@checklist.local", phone="", department="QA",
                                designation="Lead", role="MANAGER", status="ACTIVE", password="Mgr@123456"))
check("manager gets no Employee ID", sql("select coalesce(employee_id,'NULL') from users where email='test.mgr@checklist.local'") == "NULL")
st, h, body = admin.get("/admin/users/" + sql("select id from users where email='test.mgr@checklist.local'") + "/edit")
check("non-employee edit has no Employee ID field", 'name="employeeId"' not in body)

# --- deactivation reasons
uid = sql("select id from users where email='test.hire@checklist.local'")
admin.get("/admin/users")
for bad_reason, label in [("", "blank"), ("   ", "spaces"), ("test", "test"), ("ok", "ok"), ("hi", "hi"),
                          ("short reason", "under 15 chars"), ("aaaaaaaaaaaaaaaaaaaa", "repeated letters"), ("abcdefghijklmnopq", "one word")]:
    st, loc, body = admin.post("/admin/users/%s/status" % uid, {"active": "false", "reason": bad_reason, "returnTo": "/admin/users"})
    check("deactivation refused for %s reason" % label, sql("select is_active from users where id=%s" % uid) == "1", flash(body))
good = "Contract ended on 15 December, access no longer needed."
st, loc, body = admin.post("/admin/users/%s/status" % uid, {"active": "false", "reason": good, "returnTo": "/admin/users"})
check("deactivation with a real reason works", sql("select is_active from users where id=%s" % uid) == "0", flash(body))
check("reason, admin and time stored in history", sql("select concat(action,'|',reason,'|',performed_by) from user_status_history where user_id=%s" % uid) == "DEACTIVATED|%s|1" % good)
check("deactivation audited with reason", sql("select reason from audit_logs where action='USER_DEACTIVATED' and record_id=%s" % uid) == good)
hire = Session()
st, loc = hire.login("test.hire@checklist.local", "Hire@12345")
check("deactivated user cannot sign in", st == 200 and loc is None)
st, loc, body = admin.post("/admin/users/%s/status" % uid, {"active": "true", "returnTo": "/admin/users"})
check("reactivation works", sql("select is_active from users where id=%s" % uid) == "1")
check("reactivation recorded, old reason kept", sql("select count(*) from user_status_history where user_id=%s" % uid) == "2"
      and sql("select reason from user_status_history where user_id=%s and action='DEACTIVATED'" % uid) == good)
st, h, body = admin.get("/admin/users/" + uid)
check("history shown on View page", "Status history" in body and good in body)
check("recovery-code card removed", "Generate recovery code" not in body)
st, h, body = admin.get("/admin/users")
check("users list uses three-dot menu", "data-action-menu-toggle" in body and "Confirm Deactivation" in body)
st, loc, body = admin.post("/admin/users/1/status", {"active": "false", "reason": "Testing self deactivation is blocked."})
check("admin cannot deactivate own account", sql("select is_active from users where id=1") == "1")
st, loc, body = admin.post("/admin/users/%s/recovery-code" % uid, {})
check("old recovery-code endpoint gone", st == 404)

# --- CSRF
st, loc, body = admin.post("/admin/users/%s/status" % uid, {"active": "false", "reason": good}, csrf=False, follow=False)
check("status change without CSRF token refused", st in (400, 403) and sql("select is_active from users where id=%s" % uid) == "1", st)

# --- Employee/Client blocked from deactivating and from audit logs
emp = Session(); emp.login("maya.lin@checklist.local", "Employee@123")
st, h, body = emp.get("/audit-logs")
check("employee gets 403 on audit logs", st == 403, st)
st, loc, body = emp.post("/admin/users/%s/status" % uid, {"active": "false", "reason": good}, follow=False)
check("employee cannot call admin status endpoint", st == 403 and sql("select is_active from users where id=%s" % uid) == "1", st)
cli = Session(); cli.login("client@checklist.local", "Client@123")
st, h, body = cli.get("/audit-logs")
check("client gets 403 on audit logs", st == 403, st)
check("audit link hidden for employee", "/audit-logs" not in emp.get("/employee/home")[2])

# --- Audit log page: paging and filters
sql("insert into audit_logs (actor_user_id, actor_name, actor_role, action, module, result, details) "
    "select 1,'System Administrator','ADMIN','PAGING_TEST','USER_MANAGEMENT','SUCCESS', concat('row ',n) from "
    "(select a.n*10+b.n n from (select 0 n union select 1 union select 2) a, (select 0 n union select 1 union select 2 union select 3 union select 4 union select 5 union select 6 union select 7 union select 8 union select 9) b) t")
total = int(sql("select count(*) from audit_logs"))
st, h, body = admin.get("/audit-logs")
rows = body.count("<tr>") - 1
check("audit page shows exactly 10 rows", rows == 10, rows)
check("audit page shows 'Showing 1–10 of N records'", "Showing 1–10 of %d records" % total in body)
check("audit page has Previous/Next and page numbers", "Next" in body and 'aria-current="page">1<' in body)
st, h, body = admin.get("/audit-logs?page=2")
check("page 2 shows 11–20", "Showing 11–20 of %d records" % total in body)
st, h, body = admin.get("/audit-logs?action=USER_DEACTIVATED")
check("filter by action", "Showing 1–1 of 1 records" in body, re.search(r"Showing[^<]*", body).group(0))
st, h, body = admin.get("/audit-logs?module=AUTHENTICATION&role=ADMIN")
check("filter by module + role", "Login success" in body and "Paging test" not in body and "Showing 1–" in body)
st, h, body = admin.get("/audit-logs?q=Test+Hire")
check("search by affected user name text", "Showing 0" not in body)
st, h, body = admin.get("/audit-logs?from=2000-01-01&to=2000-01-02")
check("date range filter", "Showing 0–0 of 0 records" in body)
st, loc, body = admin.post("/audit-logs", {})
check("audit logs are read-only (POST refused)", st == 405, st)
newest = sql("select action from audit_logs order by created_at desc, id desc limit 1")
mgr = Session(); mgr.login("manager@checklist.local", "Manager@123")
st, h, body = mgr.get("/audit-logs")
check("manager can open audit logs", st == 200 and "Audit records" in body)
check("manager does not see admin's user-management records", "Contract ended" not in body and "Paging test" not in body)
sql("delete from audit_logs where action='PAGING_TEST'")

passed = sum(1 for _, ok in results if ok)
print("\n%d of %d checks passed" % (passed, len(results)))
sys.exit(0 if passed == len(results) else 1)
