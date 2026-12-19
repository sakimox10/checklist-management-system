"""Phase F and G tests: review queue, client progress, archived link, and email password reset.
Run against a TEST database only, after tests/reset_test_db.sh. This script redeploys Tomcat itself:
first without SMTP settings, then pointed at tests/smtp_sink.py (a local sink that saves mail to files)."""
import os, re, sys, subprocess, time, glob, html, email
sys.path.insert(0, os.path.dirname(__file__))
from http_client import Session, flash

HERE = os.path.dirname(os.path.abspath(__file__))
MAILDIR = "/tmp/cms-mail"
results = []
def check(name, cond, info=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else "  -> " + str(info)[:300]))
def sql(q):
    return subprocess.run(["sudo", "mysql", "-N", "-B", "checklist_mgmt", "-e", q], capture_output=True, text=True).stdout.strip()
def deploy(env):
    e = dict(os.environ); e.update(env)
    out = subprocess.run(["bash", os.path.join(HERE, "deploy.sh")], env=e, capture_output=True, text=True).stdout
    assert "200" in out, out
def mails():
    return sorted(glob.glob(MAILDIR + "/*.eml"))
def body_of(path):
    m = email.message_from_bytes(open(path, "rb").read())
    part = m.get_payload(decode=True)
    return m, (part.decode("utf-8") if part else "")
def text(b): return html.unescape(b)

# ---------------- Review queue, client progress, archived link ----------------
deploy({"SMTP_HOST": "", "SMTP_FROM": ""})
admin = Session(); admin.login("admin@checklist.local", "Admin@123")
mgr = Session(); mgr.login("manager@checklist.local", "Manager@123")
priya = Session(); priya.login("priya.shah@checklist.local", "Manager@123")
emp = Session(); emp.login("employee@checklist.local", "Employee@123")
cli = Session(); cli.login("client@checklist.local", "Client@123")

mgr.get("/manager/projects/1")
mgr.post("/manager/projects/1/members", {"userId": "4"})
mgr.post("/checklist/projects/1/items", {"title": "Risk assessment signed", "section": "Planning", "priority": "HIGH", "clientVisible": "1"})
mgr.post("/checklist/projects/1/items", {"title": "Training records", "section": "People", "priority": "MEDIUM", "clientVisible": "1"})
a = sql("select id from project_checklist_items where title='Risk assessment signed'")
b = sql("select id from project_checklist_items where title='Training records'")
emp.get("/employee/home")
emp.post("/checklist/items/%s/claim" % a, {})
emp.post("/checklist/items/%s/start" % a, {})
emp.post("/checklist/items/%s/submit" % a, {"note": "Done and signed."})
check("item submitted for review", sql("select status from project_checklist_items where id=%s" % a) == "SUBMITTED")

st, h, body = mgr.get("/reviews")
check("manager review queue lists submitted item", st == 200 and "Risk assessment signed" in body and "/checklist/items/%s" % a in body, st)
check("queue leaves out items not submitted", "Training records" not in body)
check("manager sidebar has Review Queue", "Review Queue" in body)
st, h, body = priya.get("/reviews")
check("other project's manager does not see it", st == 200 and "Risk assessment signed" not in body and "Nothing to review" in body)
st, h, body = admin.get("/reviews")
check("admin sees every project's queue", "Risk assessment signed" in body)
check("admin sidebar has Archived Projects and Review Queue", "Archived Projects" in body and "Review Queue" in body)
st, h, body = emp.get("/reviews", follow=False)
check("employee refused review queue", st == 403, st)
st, h, body = cli.get("/reviews", follow=False)
check("client refused review queue", st == 403, st)

mgr.get("/checklist/items/" + a)
mgr.post("/checklist/items/%s/review" % a, {"decision": "APPROVED", "comment": "Looks complete."})
st, h, body = mgr.get("/reviews")
check("approved item leaves the queue", "Risk assessment signed" not in body)
st, h, body = cli.get("/client/dashboard")
check("client dashboard shows checklist progress (1 of 2 = 50%)", "Checklist progress" in body and "50%" in body, re.findall(r"\d+%", body))
admin.get("/manager/projects")
admin.post("/manager/projects/4/archive", {"archiveReason": "COMPLETED"})
st, h, body = admin.get("/manager/projects?archived=archived")
check("archived projects page lists archived project with required columns", st == 200 and "Previous Status" in body and "Archived By" in body
      and sql("select project_code from projects where id=4") in body, st)
admin.post("/manager/projects/4/restore", {})
check("restore brings the project back", sql("select is_archived from projects where id=4") == "0")

# ---------------- Email password reset: SMTP not configured ----------------
st, h, body = Session().get("/forgot-password")
check("forgot page warns email is not set up", "isn't set up on this server" in text(body))
s = Session(); s.get("/forgot-password")
st, loc, body = s.post("/forgot-password", {"email": "employee@checklist.local"})
check("no SMTP: honest message, no claim of sending", "isn't set up" in text(body) and "we've sent" not in text(body), flash(body))
check("no SMTP: no token created", sql("select count(*) from password_reset_tokens") == "0")
check("no SMTP: failure recorded in audit", sql("select count(*) from audit_logs where action='PASSWORD_RESET_REQUESTED' and result='FAILED'") == "1")

# ---------------- Email password reset with a local SMTP sink ----------------
subprocess.run("rm -rf %s; mkdir -p %s" % (MAILDIR, MAILDIR), shell=True)
sink = subprocess.Popen([sys.executable, os.path.join(HERE, "smtp_sink.py"), "2525", MAILDIR], stdout=subprocess.PIPE)
time.sleep(1.5)
try:
    deploy({"SMTP_HOST": "127.0.0.1", "SMTP_PORT": "2525", "SMTP_FROM": "no-reply@checklist.local", "SMTP_STARTTLS": "false",
            "APP_BASE_URL": "http://localhost:8080/checklist-management-system"})
    s = Session(); s.get("/forgot-password")
    st, loc, body = s.post("/forgot-password", {"email": "Employee@Checklist.local "})
    generic = text(flash(body)[1] or "")
    check("known email: generic confirmation", "If an account exists" in generic, generic)
    time.sleep(1)
    check("known email: one email sent to the account", len(mails()) == 1)
    m, mb = body_of(mails()[0])
    check("email addressed to the account's address", "employee@checklist.local" in m["X-Envelope-To"])
    links = re.findall(r"http://localhost:8080/checklist-management-system/reset-password\?token=([A-Za-z0-9_-]{43})", mb)
    check("email has a reset link with a long random token", len(links) == 1, mb[:300])
    token = links[0]
    stored = sql("select token_hash from password_reset_tokens where user_id=4 and used_at is null")
    check("only a SHA-256 hash is stored", re.fullmatch(r"[a-f0-9]{64}", stored or "") is not None and token not in stored)
    check("token never written to audit or activity logs",
          sql("select count(*) from audit_logs where concat_ws(' ',details,new_value,previous_value,reason) like '%%%s%%'" % token) == "0"
          and sql("select count(*) from activity_logs where description like '%%%s%%'" % token) == "0")
    check("expiry set to about 15 minutes", sql("select timestampdiff(MINUTE, created_at, expires_at) from password_reset_tokens where user_id=4 and used_at is null") in ("14", "15"))

    s2 = Session(); s2.get("/forgot-password")
    st, loc, body = s2.post("/forgot-password", {"email": "nobody@checklist.local"})
    check("unknown email: same message", text(flash(body)[1] or "") == generic)
    st, loc, body = s2.post("/forgot-password", {"email": "jordan.lee@checklist.local"})
    check("inactive account: same message", text(flash(body)[1] or "") == generic)
    time.sleep(1)
    check("unknown and inactive: no email sent", len(mails()) == 1)
    st, loc, body = s2.post("/forgot-password", {"email": "employee@checklist.local"}, csrf=False)
    check("request without CSRF token refused", st == 403, st)

    # new request cancels older link
    s.get("/forgot-password"); s.post("/forgot-password", {"email": "employee@checklist.local"})
    time.sleep(1)
    check("second request sends a second email", len(mails()) == 2)
    token2 = re.findall(r"token=([A-Za-z0-9_-]{43})", body_of(mails()[1])[1])[0]
    r = Session()
    st, h, body = r.get("/reset-password?token=" + token)
    check("older link stops working after a new request", "invalid, already used or expired" in text(body))
    st, h, body = r.get("/reset-password?token=" + token2)
    check("new link opens the form", "Save new password" in body)
    check("reset page sends no-referrer and no-store", h.get("Referrer-Policy") == "no-referrer" and "no-store" in (h.get("Cache-Control") or ""), dict(h))
    st, loc, body = r.post("/reset-password", {"token": token2, "newPassword": "weak", "confirmPassword": "weak"})
    check("weak password refused", "at least 8 characters" in text(body))
    st, loc, body = r.post("/reset-password", {"token": token2, "newPassword": "NewPass@2026", "confirmPassword": "NewPass@2027"})
    check("mismatched passwords refused", "do not match" in text(body))
    st, loc, body = r.post("/reset-password", {"token": token2, "newPassword": "NewPass@2026", "confirmPassword": "NewPass@2026"}, follow=False)
    check("valid reset redirects to sign-in", st in (302, 303) and loc and loc.endswith("/login"), (st, loc))
    old = Session(); old.get("/login"); st, loc = old.login("employee@checklist.local", "Employee@123")
    check("old password no longer works", not (loc or "").endswith("/employee/home"), loc)
    new = Session(); st, loc = new.login("employee@checklist.local", "NewPass@2026")
    check("new password signs in", (loc or "").endswith("/employee/home"), loc)
    r2 = Session(); r2.get("/forgot-password")
    st, loc, body = r2.post("/reset-password", {"token": token2, "newPassword": "Again@20266", "confirmPassword": "Again@20266"})
    check("link cannot be used twice", "invalid, already used or expired" in text(body))
    check("reset recorded in audit", sql("select count(*) from audit_logs where action='PASSWORD_RESET_COMPLETED' and record_id=4") == "1")

    # expiry
    s3 = Session(); s3.get("/forgot-password"); s3.post("/forgot-password", {"email": "maya.lin@checklist.local"})
    time.sleep(1)
    token3 = re.findall(r"token=([A-Za-z0-9_-]{43})", body_of(mails()[-1])[1])[0]
    sql("update password_reset_tokens set expires_at = NOW() - INTERVAL 1 MINUTE where user_id=5 and used_at is null")
    st, h, body = Session().get("/reset-password?token=" + token3)
    check("expired link refused", "invalid, already used or expired" in text(body))
    st, h, body = Session().get("/reset-password?token=" + "A" * 43)
    check("made-up token refused", "invalid, already used or expired" in text(body))
    st, h, body = Session().get("/reset-password?token=%3Cscript%3E")
    check("junk token refused without echo", "<script>" not in body and "invalid" in text(body))

    # works for every role
    for addr in ["admin@checklist.local", "manager@checklist.local", "client@checklist.local"]:
        n = len(mails())
        x = Session(); x.get("/forgot-password"); x.post("/forgot-password", {"email": addr})
        time.sleep(1)
        check("reset email sent for " + addr.split("@")[0], len(mails()) == n + 1)

    # simple abuse limit: at most 3 links per 15 minutes per account
    n = len(mails())
    for i in range(4):
        x = Session(); x.get("/forgot-password"); x.post("/forgot-password", {"email": "priya.shah@checklist.local"})
    time.sleep(1)
    check("no more than 3 reset emails in 15 minutes", len(mails()) - n == 3, len(mails()) - n)
finally:
    sink.terminate()
    deploy({"SMTP_HOST": "", "SMTP_FROM": ""})

passed = sum(1 for _, ok in results if ok)
print("\n%d of %d checks passed" % (passed, len(results)))
sys.exit(0 if passed == len(results) else 1)
