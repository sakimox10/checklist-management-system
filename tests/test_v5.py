"""v5 (2026-12-21) checks: Settings for all 4 roles (password change, email alert switches), alert emails,
and Client calls (upload, local AI transcript + draft, edit, approve, create project with team, add to project,
who can see what). Whisper and Ollama are replaced by tests/fake_whisper.py and tests/fake_ollama.py, and email
goes to tests/smtp_sink.py, so nothing leaves this machine.
Run against a TEST database only (it changes data), after tests/reset_test_db.sh. This script redeploys Tomcat itself."""
import os, re, sys, subprocess, time, glob, html, email, json
sys.path.insert(0, os.path.dirname(__file__))
from http_client import Session, flash, upload

HERE = os.path.dirname(os.path.abspath(__file__))
MAILDIR = "/tmp/cms-mail-v5"
OLLAMA_LOG = "/tmp/fake-ollama.log"
WHISPER_LOG = "/tmp/fake-whisper.log"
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
def fl(body):
    k, m = flash(body)
    return k, html.unescape(m or "")
def text(body):
    b = re.sub(r"<script.*?</script>", " ", body, flags=re.S)
    return html.unescape(re.sub(r"<[^>]+>", " ", b))
def mails():
    out = []
    for p in sorted(glob.glob(MAILDIR + "/*.eml")):
        raw = open(p, "rb").read()
        to = raw.split(b"\r\n", 1)[0].decode().replace("X-Envelope-To: ", "")
        m = email.message_from_bytes(raw.split(b"\r\n", 1)[1])
        body = m.get_payload(decode=True).decode("utf-8")
        subj = str(email.header.make_header(email.header.decode_header(m["Subject"])))
        out.append((to, subj, body))
    return out
def wait_mail(pred, secs=8):
    end = time.time() + secs
    while time.time() < end:
        hit = [x for x in mails() if pred(x)]
        if hit: return hit
        time.sleep(0.3)
    return []
def wait_status(cid, want, secs=25):
    end = time.time() + secs
    s = None
    while time.time() < end:
        s = sql(f"select status from client_calls where id={cid}")
        if s in want: return s
        time.sleep(0.4)
    return s
def login(u, p):
    s = Session(); s.login(u, p); return s

PDF = b"%PDF-1.4\n% test\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF\n"
AUDIO = bytes(range(256)) * 400        # 100 KB of bytes standing in for a recording
os.makedirs(MAILDIR, exist_ok=True)
for f in glob.glob(MAILDIR + "/*.eml"): os.remove(f)
for f in (OLLAMA_LOG, WHISPER_LOG):
    if os.path.exists(f): os.remove(f)

# ======================= database =======================
check("table user_notification_prefs exists", sql("select count(*) from information_schema.tables where table_schema='checklist_mgmt' and table_name='user_notification_prefs'") == "1")
check("table client_calls exists", sql("select count(*) from information_schema.tables where table_schema='checklist_mgmt' and table_name='client_calls'") == "1")
r = subprocess.run("sudo mysql < " + os.path.join(HERE, "..", "database", "migration_v5_settings_emails_calls.sql"), shell=True, capture_output=True, text=True)
check("v5 migration runs a second time without errors", r.returncode == 0 and r.stderr.strip() == "", r.stderr)
schema = open(os.path.join(HERE, "..", "database", "schema.sql")).read()
check("schema.sql creates both new tables", "CREATE TABLE IF NOT EXISTS client_calls" in schema and "CREATE TABLE IF NOT EXISTS user_notification_prefs" in schema)
mig = open(os.path.join(HERE, "..", "database", "migration_v5_settings_emails_calls.sql")).read().upper()
check("v5 migration only adds (no DROP, DELETE or ALTER)", "DROP " not in mig and "DELETE " not in mig and "ALTER " not in mig)

# ======================= no SMTP, no AI =======================
sql("update users set is_active=1 where id=6")  # Jordan starts inactive in the demo data
deploy({"SMTP_HOST": "", "SMTP_FROM": "", "AI_ENABLED": "", "WHISPER_COMMAND": "/nonexistent/whisper", "OLLAMA_URL": "http://127.0.0.1:11499"})
admin = login("admin@checklist.local", "Admin@123")
mgr = login("manager@checklist.local", "Manager@123")
priya = login("priya.shah@checklist.local", "Manager@123")
emp = login("employee@checklist.local", "Employee@123")
maya = login("maya.lin@checklist.local", "Employee@123")
jordan = login("jordan.lee@checklist.local", "Employee@123")
cli = login("client@checklist.local", "Client@123")

# ---------- Settings for every role ----------
expect = {
    "admin": (admin, ["My password changed"], ["Work assigned to me", "Work submitted for my review", "New document to check"]),
    "manager": (mgr, ["Work submitted for my review", "Client asked for changes", "Call draft ready", "My password changed"], ["Work assigned to me", "New document to check"]),
    "employee": (emp, ["Work assigned to me", "Changes requested on my work", "My work approved", "My password changed"], ["Work submitted for my review", "Call draft ready"]),
    "client": (cli, ["New document to check", "My password changed"], ["Work assigned to me", "Work submitted for my review", "Call draft ready"]),
}
for role, (s, yes, no) in expect.items():
    st, h, body = s.get("/settings")
    t = text(body)
    check(f"settings: {role} opens Settings", st == 200 and "Change password" in t and "Email alerts" in t, st)
    check(f"settings: {role} has the Settings link in the menu", 'href="/checklist-management-system/settings"' in body)
    check(f"settings: {role} sees its own alerts", all(y in t for y in yes), [y for y in yes if y not in t])
    check(f"settings: {role} doesn't see other roles' alerts", not any(n in t for n in no), [n for n in no if n in t])
    check(f"settings: {role} told email isn't set up", "Email isn't set up on this server yet" in t)
    check(f"settings: {role} placeholder text gone", "not available in this prototype" not in t)
st, h, body = emp.get("/settings")
check("settings: all alerts on by default", body.count('class="switch-input"') == 4 and body.count(" checked>") == 4, body.count(" checked>"))
check("settings: details stay on Profile (no profile fields here)", 'name="phone"' not in body and 'name="fullName"' not in body)

# ---------- change password ----------
st, loc, body = cli.post("/settings/password", {"currentPassword": "Wrong@123", "newPassword": "NewClient@456", "confirmPassword": "NewClient@456"})
check("password: wrong current password refused", fl(body)[0] == "error" and "current password is not correct" in fl(body)[1], fl(body))
check("password: failed try audited", sql("select count(*) from audit_logs where action='PASSWORD_CHANGE_FAILED' and actor_user_id=7") == "1")
st, loc, body = cli.post("/settings/password", {"currentPassword": "Client@123", "newPassword": "NewClient@456", "confirmPassword": "NewClient@457"})
check("password: confirmation must match", fl(body)[0] == "error" and "do not match" in fl(body)[1], fl(body))
st, loc, body = cli.post("/settings/password", {"currentPassword": "Client@123", "newPassword": "weakpass", "confirmPassword": "weakpass"})
check("password: existing strength rule applies", fl(body)[0] == "error" and "at least 8 characters" in fl(body)[1], fl(body))
st, loc, body = cli.post("/settings/password", {"currentPassword": "Client@123", "newPassword": "Client@123", "confirmPassword": "Client@123"})
check("password: must differ from current", fl(body)[0] == "error" and "different" in fl(body)[1], fl(body))
st, loc, body = cli.post("/settings/password", {"currentPassword": "Client@123", "newPassword": "", "confirmPassword": ""})
check("password: empty fields refused", fl(body)[0] == "error", fl(body))
st, loc, body = cli.post("/settings/password", {"currentPassword": "Client@123", "newPassword": "NewClient@456", "confirmPassword": "NewClient@456"}, csrf=False)
check("password: change without the form token refused", st in (302, 400, 403) and sql("select count(*) from audit_logs where action='PASSWORD_CHANGED'") == "0", st)
st, loc, body = cli.post("/settings/password", {"currentPassword": "Client@123", "newPassword": "NewClient@456", "confirmPassword": "NewClient@456"})
check("password: client changes own password", fl(body)[0] == "success", fl(body))
check("password: change audited", sql("select count(*) from audit_logs where action='PASSWORD_CHANGED' and actor_user_id=7") == "1")
check("password: no password text in the audit log", sql("select count(*) from audit_logs where concat_ws(' ',previous_value,new_value,details,reason) like '%NewClient%' or concat_ws(' ',previous_value,new_value,details,reason) like '%Client@123%'") == "0")
s = Session(); st, loc = s.login("client@checklist.local", "Client@123")
check("password: old password no longer works", "login" in (loc or "") or st == 200, (st, loc))
s = Session(); st, loc = s.login("client@checklist.local", "NewClient@456")
check("password: new password works", loc and "/client/dashboard" in loc, (st, loc))
cli = s

# ---------- alert switches ----------
emp.get("/settings")
st, loc, body = emp.post("/settings/alerts", {"alert": ["CHANGES_REQUESTED", "ITEM_APPROVED", "PASSWORD_CHANGED"]})
check("alerts: employee turns one alert off", fl(body)[0] == "success" and sql("select enabled from user_notification_prefs where user_id=4 and alert_key='ITEM_ASSIGNED'") == "0", fl(body))
check("alerts: the page shows it off", re.search(r'value="ITEM_ASSIGNED"\s*>', body) is not None and re.search(r'value="ITEM_APPROVED"\s*checked', body) is not None)
st, loc, body = emp.post("/settings/alerts", {"alert": ["CHANGES_REQUESTED", "ITEM_APPROVED", "PASSWORD_CHANGED"]})
check("alerts: saving the same again says no changes", fl(body)[0] == "info" and "No changes" in fl(body)[1], fl(body))
check("alerts: change audited", sql("select count(*) from audit_logs where action='EMAIL_ALERTS_CHANGED' and actor_user_id=4") == "1")
cli.get("/settings")
st, loc, body = cli.post("/settings/alerts", {"alert": ["DOCUMENT_SHARED", "PASSWORD_CHANGED", "ITEM_SUBMITTED", "BOGUS"]})
check("alerts: keys from other roles are ignored", sql("select count(*) from user_notification_prefs where user_id=7") == "0", sql("select * from user_notification_prefs where user_id=7"))

# ---------- calls: who can open them ----------
for name, s in (("employee", emp), ("client", cli)):
    st, h, body = s.get("/calls")
    check(f"calls: {name} gets 403 on Client calls", st == 403, st)
    check(f"calls: {name} has no Client calls menu item", "Client calls" not in text(s.get("/settings")[2]))
st, h, body = mgr.get("/calls")
check("calls: manager opens Client calls", st == 200 and "Upload call" in body, st)
check("calls: AI not set up shown", "AI not set up" in text(body))
check("calls: manager menu has Client calls", 'href="/checklist-management-system/calls"' in body)
st, h, body = admin.get("/calls")
check("calls: admin opens Client calls (view only, no upload)", st == 200 and "Upload call" not in body, st)
st, h, body = mgr.get("/manager/dashboard")
check("dashboard: calls waiting count shown (0)", re.search(r"<strong>0</strong> calls waiting for review", body) is not None)

# ---------- upload validation ----------
mgr.get("/calls")
TODAY = time.strftime("%Y-%m-%d")
st, loc, body = upload(mgr, "/calls", "notes.pdf", PDF, {"clientName": "Bharat Steels", "callDate": TODAY})
check("upload: non-audio file refused", fl(body)[0] == "error" and "isn't supported" in fl(body)[1], fl(body))
st, loc, body = upload(mgr, "/calls", "call.m4a", AUDIO, {"clientName": "", "callDate": TODAY})
check("upload: client name needed without an account", fl(body)[0] == "error" and "client" in fl(body)[1].lower(), fl(body))
st, loc, body = upload(mgr, "/calls", "call.m4a", AUDIO, {"clientName": "Bharat Steels", "callDate": "2099-01-01"})
check("upload: future date refused", fl(body)[0] == "error" and "future" in fl(body)[1], fl(body))
st, loc, body = upload(mgr, "/calls", "call.m4a", AUDIO, {"clientName": "Bharat Steels", "callDate": TODAY, "projectId": "3"})
check("upload: another manager's project refused", fl(body)[0] == "error", fl(body))
check("upload: nothing saved after refusals", sql("select count(*) from client_calls") == "0")
admin.get("/calls")
st, loc, body = upload(admin, "/calls", "call.m4a", AUDIO, {"clientName": "Bharat Steels", "callDate": TODAY})
check("upload: admin can't upload", fl(body)[0] == "error" and sql("select count(*) from client_calls") == "0", fl(body))

# ---------- upload with no AI, write the draft by hand ----------
mgr.get("/calls")
st, loc, body = upload(mgr, "/calls", "bharat call.m4a", AUDIO, {"clientName": "Bharat Steels", "callDate": TODAY, "title": ""})
c1 = sql("select id from client_calls order by id desc limit 1")
check("manual: call saved as Waiting for AI", sql(f"select status from client_calls where id={c1}") == "WAITING", fl(body))
check("manual: message says AI isn't set up", "isn't set up" in fl(body)[1], fl(body))
check("manual: default title made", sql(f"select title from client_calls where id={c1}").startswith("Call with Bharat Steels on"))
stored = sql(f"select stored_file_name from client_calls where id={c1}")
check("manual: recording kept in uploads/calls", os.path.isfile("/tmp/cms-uploads/calls/" + stored) and open("/tmp/cms-uploads/calls/" + stored, "rb").read() == AUDIO)
check("manual: upload audited", sql(f"select count(*) from audit_logs where action='CALL_UPLOADED' and record_id={c1}") == "1")
st, h, body = mgr.get(f"/calls/{c1}")
check("manual: call page shows AI not set up and an editable draft", "AI not set up" in text(body) and 'name="requirements"' in body)
check("manual: no Start AI button while AI is missing", "Start AI" not in body)
st, loc, body = mgr.post(f"/calls/{c1}/draft", {"summary": "", "requirements": "", "documents": "", "dates": "", "questions": ""})
check("manual: empty draft refused", fl(body)[0] == "error", fl(body))
st, loc, body = mgr.post(f"/calls/{c1}/draft", {"summary": "Bharat Steels wants an ISO 9001 gap check.", "requirements": "- ISO 9001 gap check [01:10]\n\n  Internal audit plan  ",
                                               "documents": "Quality manual", "dates": "", "questions": ""})
check("manual: draft saved, now Draft ready", fl(body)[0] == "success" and sql(f"select status from client_calls where id={c1}") == "DRAFT_READY", fl(body))
check("manual: bullets and blank lines tidied", sql(f"select draft_requirements from client_calls where id={c1}") == "ISO 9001 gap check [01:10]\\nInternal audit plan")
st, h, body = mgr.get("/manager/dashboard")
check("dashboard: count shows 1 call waiting", re.search(r"<strong>1</strong> call waiting for review", body) is not None)
st, h, body = priya.get("/manager/dashboard")
check("dashboard: other manager's count stays 0", re.search(r"<strong>0</strong> calls waiting", body) is not None)
st, h, body = priya.get(f"/calls/{c1}")
check("access: other manager can't open the call", st == 403, st)
st, h, body = priya.get(f"/calls/{c1}/recording")
check("access: other manager can't play the recording", st == 403, st)
st, h, body = emp.get(f"/calls/{c1}/recording")
check("access: employee can't play the recording", st == 403, st)
st, h, body = cli.get(f"/calls/{c1}/recording")
check("access: client can't play the recording", st == 403, st)
st, h, body = admin.get(f"/calls/{c1}")
check("access: admin can open the call, read only", st == 200 and 'name="requirements"' not in body and "ISO 9001 gap check" in text(body), st)
admin.get(f"/calls/{c1}")
st, loc, body = admin.post(f"/calls/{c1}/draft", {"summary": "Admin edit"})
check("access: admin can't edit the draft", fl(body)[0] == "error" and "Admin edit" not in sql(f"select draft_summary from client_calls where id={c1}"), fl(body))

# recording with byte ranges (Safari needs them to jump to a time)
st, h, b = mgr.get(f"/calls/{c1}/recording")
check("recording: manager can play it", st == 200 and h.get("Accept-Ranges") == "bytes", st)
import urllib.request
req = urllib.request.Request("http://localhost:8080/checklist-management-system" + f"/calls/{c1}/recording", headers={"Range": "bytes=100-199"})
r = mgr.opener.open(req)
data = r.read()
check("recording: range request returns those bytes", r.status == 206 and data == AUDIO[100:200] and r.headers.get("Content-Range") == f"bytes 100-199/{len(AUDIO)}", (r.status, len(data)))

mgr.get(f"/calls/{c1}")
st, loc, body = mgr.post(f"/calls/{c1}/approve", {"summary": "Bharat Steels wants an ISO 9001 gap check.", "requirements": "ISO 9001 gap check [01:10]\nInternal audit plan",
                                                 "documents": "Quality manual", "dates": "", "questions": ""})
check("approve: manager approves", fl(body)[0] == "success" and sql(f"select status from client_calls where id={c1}") == "APPROVED", fl(body))
check("approve: audited", sql(f"select count(*) from audit_logs where action='CALL_DRAFT_APPROVED' and record_id={c1}") == "1")
st, h, body = mgr.get(f"/calls/{c1}")
check("approve: page offers Create project and Add to existing project", "Create project from this call" in body and "Add to existing project" in body)
check("approve: draft is read only now", 'name="requirements"' not in body)
st, loc, body = mgr.post(f"/calls/{c1}/draft", {"summary": "Changed after approval", "requirements": "x"})
check("approve: approved draft can't be changed", fl(body)[0] == "error" and sql(f"select draft_summary from client_calls where id={c1}").startswith("Bharat"), fl(body))
check("dashboard: count back to 0 after approval", re.search(r"<strong>0</strong> calls waiting", mgr.get("/manager/dashboard")[2]) is not None)

# ---------- add to an existing project ----------
st, loc, body = mgr.post(f"/calls/{c1}/attach", {"projectId": "3"})
check("attach: another manager's project refused", fl(body)[0] == "error" and sql(f"select project_id from client_calls where id={c1}") == "NULL", fl(body))
st, loc, body = mgr.post(f"/calls/{c1}/attach", {"projectId": "2"})
check("attach: added to project 2", fl(body)[0] == "success" and sql(f"select project_id from client_calls where id={c1}") == "2", fl(body))
st, h, body = mgr.get("/manager/projects/2")
check("attach: project shows a Client calls tab with the call", "Client calls (1)" in body and "Call with Bharat Steels" in text(body))
check("attach: project activity mentions it", "Added the requirements from" in text(body))

# ======================= with fake AI and a local SMTP sink =======================
sink = subprocess.Popen([sys.executable, os.path.join(HERE, "smtp_sink.py"), "2526", MAILDIR], stdout=subprocess.PIPE)
oll = subprocess.Popen([sys.executable, os.path.join(HERE, "fake_ollama.py"), "11435", OLLAMA_LOG])
time.sleep(1.5)
try:
    sql("update client_calls set status='TRANSCRIBING' where id=" + c1)  # pretend the app stopped mid-way on some call
    sql("insert into client_calls (title, client_name, call_date, manager_id, uploaded_by, original_file_name, stored_file_name, status) "
        "values ('Interrupted call','Old Co',CURDATE(),2,2,'x.m4a','missing.m4a','TRANSCRIBING')")
    stuck = sql("select id from client_calls where title='Interrupted call'")
    sql("update client_calls set status='APPROVED' where id=" + c1)
    deploy({"SMTP_HOST": "127.0.0.1", "SMTP_PORT": "2526", "SMTP_FROM": "no-reply@checklist.local", "SMTP_STARTTLS": "false", "SMTP_AUTH": "false",
            "APP_BASE_URL": "http://localhost:8080/checklist-management-system",
            "WHISPER_COMMAND": os.path.join(HERE, "fake_whisper.py"), "OLLAMA_URL": "http://127.0.0.1:11435", "OLLAMA_MODEL": "llama3.1:8b"})
    st2 = wait_status(stuck, ("FAILED", "WAITING"), 15)
    check("restart: call cut off mid-way is picked up again (missing file -> clear failure)", st2 == "FAILED" and "missing" in sql(f"select error_message from client_calls where id={stuck}"), st2)
    mgr = login("manager@checklist.local", "Manager@123")
    emp = login("employee@checklist.local", "Employee@123")
    maya = login("maya.lin@checklist.local", "Employee@123")
    jordan = login("jordan.lee@checklist.local", "Employee@123")
    cli = login("client@checklist.local", "NewClient@456")
    admin = login("admin@checklist.local", "Admin@123")

    st, h, body = mgr.get("/calls")
    check("ai: AI not set up banner gone when Whisper and Ollama are there", "AI not set up" not in text(body))
    st, h, body = mgr.get("/settings")
    check("settings: email set up, no warning", "Email isn't set up" not in text(body))

    # ---------- upload -> transcript -> draft ----------
    st, loc, body = upload(mgr, "/calls", "pune-gst.mp3", AUDIO, {"clientUserId": "7", "clientName": "", "callDate": TODAY, "title": "GST onboarding call"})
    c2 = sql("select id from client_calls where title='GST onboarding call'")
    check("ai: upload starts the AI", fl(body)[0] == "success" and "being written now" in fl(body)[1], fl(body))
    check("ai: client name taken from the client account", sql(f"select client_name from client_calls where id={c2}") == "Northwind Labs")
    s1 = sql(f"select status from client_calls where id={c2}")
    check("ai: page doesn't wait for the AI (status is still working)", s1 in ("WAITING", "TRANSCRIBING", "DRAFTING"), s1)
    st, h, body = mgr.get(f"/calls/{c2}")
    check("ai: call page shows progress and polls", ('data-call-poll="%s"' % c2) in body or "Draft ready" in text(body))
    check("ai: draft ready", wait_status(c2, ("DRAFT_READY", "FAILED")) == "DRAFT_READY", sql(f"select error_message from client_calls where id={c2}"))
    wl = open(WHISPER_LOG).read()
    check("ai: Whisper run with the small model and JSON output", "--model\", \"small\"" in wl and "--output_format\", \"json\"" in wl, wl[-300:])
    reqs = [json.loads(l) for l in open(OLLAMA_LOG)]
    chat = [q for q in reqs if "messages" in q]
    check("ai: Ollama asked once with the Llama model", len(chat) == 1 and chat[0]["model"] == "llama3.1:8b", len(chat))
    check("ai: Ollama asked for the JSON shape", chat and chat[0].get("format", {}).get("type") == "object" and "requirements" in chat[0]["format"]["properties"])
    check("ai: transcript sent with times", chat and "[00:06] We also want monthly GST returns" in chat[0]["messages"][1]["content"])
    check("ai: model settings sent (local only, no streaming)", chat and chat[0]["stream"] is False and chat[0]["options"]["num_ctx"] == 16384)
    tj = json.loads(sql(f"select transcript_json from client_calls where id={c2}"))
    check("ai: transcript saved with 6 timed parts", len(tj["segments"]) == 6 and tj["segments"][1]["start"] == 6.5)
    check("ai: call length saved", sql(f"select duration_seconds from client_calls where id={c2}") == "70")
    reqtext = sql(f"select draft_requirements from client_calls where id={c2}")
    check("ai: requirements have their call times", reqtext == "Register the Pune office for GST [00:00]\\nFile monthly GST returns from next month [00:06]\\nCheck the TDS filings [01:01]", reqtext)
    check("ai: seconds like 14.2 become 00:14", sql(f"select draft_documents from client_calls where id={c2}") == "PAN card [00:14]\\nRent agreement for the Pune office [00:14]")
    check("ai: a time that isn't a time is left off", sql(f"select draft_questions from client_calls where id={c2}") == "Does the Bangalore office need its own registration?")
    check("ai: model recorded", "llama3.1:8b" in sql(f"select ai_model from client_calls where id={c2}"))
    check("ai: draft written is audited", sql(f"select count(*) from audit_logs where action='CALL_DRAFT_WRITTEN' and record_id={c2}") == "1")
    m = wait_mail(lambda x: "Call draft ready" in x[1])
    check("email: manager told the call draft is ready", m and m[0][0] == "manager@checklist.local" and f"/calls/{c2}" in m[0][2], [x[1] for x in mails()])
    st, h, body = mgr.get(f"/calls/{c2}")
    t = text(body)
    check("view: transcript shown with clickable times", 'data-seek="6"' in body and "We also want monthly GST returns" in t)
    check("view: transcript text is escaped", "<script>alert(1)</script>" not in body and "&lt;script&gt;alert(1)&lt;/script&gt;" in body)
    check("view: draft is editable with times in the lines", "Register the Pune office for GST [00:00]" in html.unescape(body) and 'name="documents"' in body)
    check("view: recording player present", f'src="/checklist-management-system/calls/{c2}/recording"' in body)
    check("view: Write draft again offered", "Write draft again" in body)
    st, h, body = mgr.get(f"/calls/{c2}/status")
    check("status: small JSON for the page to poll", st == 200 and json.loads(body)["status"] == "DRAFT_READY", body)

    # ---------- AI failure and Try again ----------
    st, loc, body = upload(mgr, "/calls", "bad.wav", b"FAILME" + AUDIO, {"clientName": "Crash Co", "callDate": TODAY})
    c3 = sql("select id from client_calls where client_name='Crash Co'")
    check("fail: a Whisper error marks the call Failed", wait_status(c3, ("FAILED", "DRAFT_READY")) == "FAILED")
    err = sql(f"select error_message from client_calls where id={c3}")
    check("fail: the reason is shown in plain words", "Whisper stopped with an error" in err and "ffmpeg" in err, err)
    st, h, body = mgr.get(f"/calls/{c3}")
    check("fail: page offers Try again and writing it by hand", "Try again" in body and 'name="summary"' in body)
    check("fail: audited", sql(f"select count(*) from audit_logs where action='CALL_AI_FAILED' and record_id={c3}") == "1")
    stored3 = sql(f"select stored_file_name from client_calls where id={c3}")
    open("/tmp/cms-uploads/calls/" + stored3, "wb").write(AUDIO)   # "fix" the file
    st, loc, body = mgr.post(f"/calls/{c3}/ai")
    check("fail: Try again works", fl(body)[0] == "success" and wait_status(c3, ("DRAFT_READY", "FAILED")) == "DRAFT_READY", fl(body))

    # ---------- edit and approve ----------
    mgr.get(f"/calls/{c2}")
    form = {"summary": "Northwind Labs needs GST registration for its new Pune office and monthly returns.",
            "requirements": "Register the Pune office for GST [00:00]\nFile monthly GST returns from next month [00:06]",
            "documents": "PAN card [00:14]\nRent agreement for the Pune office [00:14]",
            "dates": "GST registration done before 31 January [00:22]",
            "questions": "Does the Bangalore office need its own registration? [00:30]"}
    st, loc, body = mgr.post(f"/calls/{c2}/draft", form)
    check("edit: manager saves changes", fl(body)[0] == "success" and "TDS" not in sql(f"select draft_requirements from client_calls where id={c2}"), fl(body))
    check("edit: edit audited", sql(f"select count(*) from audit_logs where action='CALL_DRAFT_EDITED' and record_id={c2}") == "1")
    st, loc, body = mgr.post(f"/calls/{c2}/draft", form)
    check("edit: saving the same says no changes", fl(body)[0] == "info", fl(body))
    st, loc, body = mgr.post(f"/calls/{c2}/approve", dict(form, summary="asdfghjkl"))
    check("approve: junk summary refused", fl(body)[0] == "error" and sql(f"select status from client_calls where id={c2}") == "DRAFT_READY", fl(body))
    st, loc, body = mgr.post(f"/calls/{c2}/approve", form)
    check("approve: approved", fl(body)[0] == "success" and sql(f"select status from client_calls where id={c2}") == "APPROVED", fl(body))
    st, h, body = mgr.get(f"/calls/{c2}")
    check("approve: read view lists the parts with time buttons", "Documents the client must provide" in body and 'data-seek="22"' in body and "Open questions" in body)
    st, loc, body = mgr.post(f"/calls/{c2}/ai")
    check("approve: AI can't rewrite an approved draft", fl(body)[0] == "error", fl(body))

    # ---------- create a project from the call, with a team ----------
    sql("insert into project_members (project_id, user_id, added_by) values (1,5,2) on duplicate key update added_by=added_by")
    st, h, body = mgr.get(f"/manager/projects/new?fromCall={c2}")
    t = html.unescape(body)
    check("create: form filled from the call", 'value="Northwind Labs compliance project"' in t and "Register the Pune office for GST" in t and "[00:00]" not in t.split('name="description"')[1][:800])
    check("create: client account and contact filled", re.search(r'<option value="7"[^>]*selected', body) is not None and 'value="client@checklist.local"' in body)
    check("create: team section lists every active employee", all(n in t for n in ("Ethan Brooks", "Maya Lin", "Jordan Lee")) and 'name="teamUserId"' in body)
    check("create: workload shown next to names", "open item" in t and ("other project" in t or "Not on any other active project" in t))
    check("create: Maya's other project named", re.search(r"On \d other projects?: [^<]*Supplier", t) is not None or "Supplier" in t)
    st, h, body = mgr.get("/manager/projects/new?fromCall=999999")
    check("create: unknown call ignored (plain form)", st == 200 and "Filled in from the approved call" not in body)
    st, h, body = priya.get(f"/manager/projects/new?fromCall={c2}")
    check("create: other manager can't prefill from this call", st == 200 and "Filled in from the approved call" not in body)
    mgr.get(f"/manager/projects/new?fromCall={c2}")
    data = {"projectName": "Northwind GST onboarding", "description": "GST registration and monthly returns for Pune.", "projectCategory": "Tax",
            "clientName": "Northwind Labs", "clientContactPerson": "Olivia Bennett", "clientEmail": "client@checklist.local", "clientPhone": "",
            "clientUserId": "7", "startDate": TODAY, "expectedCompletionDate": "2027-03-31", "deadline": "2027-03-31", "managerId": "2",
            "department": "Tax", "priority": "HIGH", "status": "NOT_STARTED", "teamUserId": ["4", "5"], "fromCall": c2}
    bad = dict(data, projectName="")
    st, loc, body = mgr.post("/manager/projects", bad)
    check("create: a form error keeps the team ticks and the call", 'value="4" checked' in body and 'value="5" checked' in body and f'name="fromCall" value="{c2}"' in body)
    st, loc, body = mgr.post("/manager/projects", data)
    pid = sql("select id from projects where project_name='Northwind GST onboarding'")
    check("create: project created", pid != "", fl(body))
    check("create: chosen team added", sql(f"select group_concat(user_id order by user_id) from project_members where project_id={pid}") == "4,5", fl(body))
    check("create: call now belongs to the project", sql(f"select project_id from client_calls where id={c2}") == pid)
    check("create: message says so", "requirements" in fl(body)[1] and "2 employees were added" in fl(body)[1], fl(body))

    # ---------- what the team, other employees and the client see ----------
    st, h, body = emp.get(f"/employee/projects/{pid}")
    t = text(body)
    check("team: employee on the team sees Client requirements", "Client requirements" in t and "Register the Pune office for GST" in t and "PAN card" in t)
    check("team: no recording or transcript for employees", "/recording" not in body and "We also want monthly GST returns" not in t and "<audio" not in body)
    check("team: times shown as text, not links", 'data-seek' not in body and "(00:14)" in t)
    st, h, body = jordan.get(f"/employee/projects/{pid}")
    check("team: employee not on the team can't open it", st in (403, 302) or "Client requirements" not in body, st)
    st, h, body = cli.get(f"/client/projects/{pid}")
    t = text(body)
    check("client: no requirements draft, transcript or recording on the client page", "Register the Pune office for GST" not in t and "Client calls" not in t and "/calls/" not in body)
    st, h, body = mgr.get(f"/manager/projects/{pid}")
    check("project: Client calls tab lists the call", "Client calls (1)" in body and "GST onboarding call" in text(body))
    check("project: Upload call button on the tab", 'data-modal-open="callUploadModal"' in body and f'name="projectId" value="{pid}"' in body)
    check("project: team popup shows workload", "open item" in text(body))

    # ---------- upload inside a project ----------
    st, loc, body = upload(mgr, "/calls", "follow-up.m4a", AUDIO, {"projectId": pid, "callDate": TODAY, "returnTo": f"/manager/projects/{pid}"})
    c4 = sql(f"select id from client_calls where project_id={pid} and id<>{c2}")
    check("project upload: call belongs to the project, client from the project", c4 != "" and sql(f"select client_name from client_calls where id={c4}") == "Northwind Labs", fl(body))
    wait_status(c4, ("DRAFT_READY", "FAILED"))
    st, h, body = emp.get(f"/employee/projects/{pid}")
    check("project upload: unapproved follow-up not shown to the team", "GST onboarding call" in text(body) and sql(f"select title from client_calls where id={c4}") not in text(body))
    st, h, body = admin.get("/calls")
    check("admin: sees every call with the manager's name", "GST onboarding call" in text(body) and "Manager: Daniel Carter" in text(body))

    # ---------- alert emails ----------
    for f in glob.glob(MAILDIR + "/*.eml"): os.remove(f)
    mgr.get(f"/manager/projects/{pid}")
    mgr.post(f"/checklist/projects/{pid}/items", {"title": "GST certificate", "section": "Registration", "priority": "HIGH", "clientVisible": "1"})
    item = sql(f"select id from project_checklist_items where project_id={pid} and title='GST certificate'")
    st, loc, body = mgr.post(f"/checklist/items/{item}/assign", {"userId": ["4", "5"]})
    m = wait_mail(lambda x: x[1].startswith("[Checklist] Assigned to you"))
    time.sleep(1)
    to = sorted(x[0] for x in mails() if "Assigned to you" in x[1])
    check("email: assigned goes to Maya (alert on)", to == ["maya.lin@checklist.local"], to)
    check("email: not to Ethan, who turned it off", "employee@checklist.local" not in to)
    body_ = [x[2] for x in mails() if "Assigned to you" in x[1]]
    check("email: says who, which project and item, with a link and the off switch",
          body_ and "Daniel Carter assigned" in body_[0] and "Northwind GST onboarding" in body_[0] and f"/checklist/items/{item}" in body_[0] and "/settings" in body_[0], body_)
    maya.get(f"/checklist/items/{item}")
    upload(maya, f"/checklist/items/{item}/documents", "gst.pdf", PDF, {"title": "GST certificate"})
    doc = sql(f"select id from checklist_documents where item_id={item}")
    st, loc, body = maya.post(f"/checklist/items/{item}/submit", {"note": "Done"})
    m = wait_mail(lambda x: "Ready for review" in x[1])
    check("email: submitted goes to the project manager", m and m[0][0] == "manager@checklist.local" and "Maya Lin submitted" in m[0][2], [x[1] for x in mails()])
    mgr.get(f"/checklist/items/{item}")
    mgr.post(f"/checklist/items/{item}/start-review")
    mgr.post(f"/checklist/items/{item}/review", {"decision": "CHANGES_REQUESTED", "comment": "Please upload the signed copy."})
    m = wait_mail(lambda x: "Changes requested" in x[1])
    time.sleep(1)
    to = sorted(x[0] for x in mails() if "Changes requested" in x[1])
    check("email: changes requested goes to both assignees, with the comment", to == ["employee@checklist.local", "maya.lin@checklist.local"] and "Please upload the signed copy." in m[0][2], to)
    upload(maya, f"/checklist/items/{item}/documents", "gst-signed.pdf", PDF, {"title": ""})
    mgr.post(f"/checklist/documents/{doc}/visibility", {"visible": "1"})
    maya.post(f"/checklist/items/{item}/submit", {"note": "Signed"})
    mgr.post(f"/checklist/items/{item}/start-review")
    mgr.post(f"/checklist/items/{item}/review", {"decision": "APPROVED", "comment": ""})
    m = wait_mail(lambda x: x[1].startswith("[Checklist] Approved"))
    time.sleep(1)
    to = sorted(x[0] for x in mails() if x[1].startswith("[Checklist] Approved"))
    check("email: approved goes to the assignees", to == ["employee@checklist.local", "maya.lin@checklist.local"], to)
    m = wait_mail(lambda x: "New document to check" in x[1])
    check("email: client told a document is ready", m and m[0][0] == "client@checklist.local" and f"/client/projects/{pid}" in m[0][2], [x[1] for x in mails()])
    check("email: manager gets no email about own actions", not any(x[0] == "manager@checklist.local" and ("Approved" in x[1] or "Changes requested" in x[1]) for x in mails()))
    # client asks for changes -> manager
    cli.get(f"/client/projects/{pid}")
    cli.get(f"/client/projects/{pid}/documents/{doc}")
    st, loc, body = cli.post(f"/client/projects/{pid}/documents/{doc}/decision", {"decision": "CHANGES_REQUESTED", "comment": "Please add the GSTIN on page one."})
    m = wait_mail(lambda x: "Client asked for changes" in x[1])
    check("email: client changes go to the manager with the comment", m and m[0][0] == "manager@checklist.local" and "Please add the GSTIN" in m[0][2], fl(body))
    # turning an alert off stops it
    mgr.get("/settings")
    mgr.post("/settings/alerts", {"alert": ["CLIENT_CHANGES", "CALL_DRAFT_READY", "PASSWORD_CHANGED"]})
    n_before = len([x for x in mails() if "Ready for review" in x[1]])
    upload(maya, f"/checklist/items/{item}/documents", "gst-v3.pdf", PDF, {"title": ""})
    mgr.post(f"/checklist/items/{item}/reopen")
    sql(f"update project_checklist_items set status='IN_PROGRESS', needs_new_version=0 where id={item}")
    maya.get(f"/checklist/items/{item}")
    maya.post(f"/checklist/items/{item}/submit", {"note": "again"})
    time.sleep(2.5)
    check("email: switched-off alert isn't sent", len([x for x in mails() if "Ready for review" in x[1]]) == n_before, sql(f"select status from project_checklist_items where id={item}"))
    # password changed email
    jordan.get("/settings")
    jordan.post("/settings/password", {"currentPassword": "Employee@123", "newPassword": "Jordan@2027x", "confirmPassword": "Jordan@2027x"})
    m = wait_mail(lambda x: "password was changed" in x[1])
    check("email: password change safety email", m and m[0][0] == "jordan.lee@checklist.local" and "Jordan@2027x" not in m[0][2], [x[1] for x in mails()])
finally:
    sink.terminate(); oll.terminate()

# leave Tomcat as the other suites expect
deploy({"SMTP_HOST": "", "SMTP_FROM": "", "WHISPER_COMMAND": "", "OLLAMA_URL": ""})
passed = sum(1 for _, ok in results if ok)
print(f"\n{passed} of {len(results)} checks passed")
sys.exit(0 if passed == len(results) else 1)
