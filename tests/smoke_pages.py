"""Opens every list and detail page as each role and fails on any 500 or error page. Sandbox only."""
import sys, os
sys.path.insert(0, os.path.dirname(__file__))
from http_client import Session
pages = {
    ("admin@checklist.local", "Admin@123"): ["/admin/dashboard", "/admin/users", "/admin/users?role=EMPLOYEE&sort=name_desc", "/admin/templates",
        "/admin/templates?status=active&sort=name_asc", "/audit-logs", "/audit-logs?range=7d&sort=oldest", "/manager/projects", "/manager/projects?archived=all&sort=name_asc",
        "/manager/projects/1", "/manager/projects/1/edit", "/reviews", "/settings", "/calls"],
    ("manager@checklist.local", "Manager@123"): ["/manager/dashboard", "/manager/projects", "/manager/projects?archived=archived", "/manager/projects/1",
        "/manager/projects/new", "/reviews", "/audit-logs", "/settings", "/calls"],
    ("employee@checklist.local", "Employee@123"): ["/employee/home", "/employee/projects", "/employee/uploads", "/settings"],
    ("client@checklist.local", "Client@123"): ["/client/dashboard", "/client/projects", "/client/projects?status=IN_PROGRESS&sort=name_desc", "/client/projects/1", "/settings"],
}
bad = 0
for (u, p), paths in pages.items():
    s = Session(); s.login(u, p)
    for path in paths:
        st, h, body = s.get(path)
        ok = st == 200 and "Something went wrong" not in body and "Exception" not in body
        if not ok: bad += 1
        print(("PASS " if ok else "FAIL ") + u.split("@")[0] + " " + path + " -> " + str(st))
print(("all pages render" if bad == 0 else str(bad) + " page(s) failed"))
sys.exit(1 if bad else 0)
