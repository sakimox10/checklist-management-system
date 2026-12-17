"""Phase E tests: evidence documents, versions, permissions, storage safety, client document access.
Run against a TEST database only, after tests/reset_test_db.sh and tests/deploy.sh (UPLOAD_DIR=/tmp/cms-uploads)."""
import os, re, sys, subprocess, uuid, hashlib, html
sys.path.insert(0, os.path.dirname(__file__))
from http_client import Session, flash, BASE

UPLOAD_DIR = "/tmp/cms-uploads"
results = []
def check(name, cond, info=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else "  -> " + str(info)[:300]))
def sql(q):
    return subprocess.run(["sudo", "mysql", "-N", "-B", "checklist_mgmt", "-e", q], capture_output=True, text=True).stdout.strip()

def upload(s, path, filename, content, fields=None, with_csrf=True):
    b = "----cms" + uuid.uuid4().hex
    parts = []
    f = dict(fields or {})
    if with_csrf: f["_csrf"] = s.csrf
    for k, v in f.items():
        parts.append(("--%s\r\nContent-Disposition: form-data; name=\"%s\"\r\n\r\n%s\r\n" % (b, k, v)).encode())
    parts.append(("--%s\r\nContent-Disposition: form-data; name=\"file\"; filename=\"%s\"\r\nContent-Type: application/octet-stream\r\n\r\n" % (b, filename)).encode() + content + b"\r\n")
    parts.append(("--%s--\r\n" % b).encode())
    st, loc, body = s.post(path, raw=b"".join(parts), content_type="multipart/form-data; boundary=" + b)
    return st, loc, html.unescape(body)

PDF = b"%PDF-1.4\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF\n"
PDF2 = b"%PDF-1.4\n% version two\n%%EOF\n"
PNG = b"\x89PNG\r\n\x1a\n" + b"\x00" * 40

admin = Session(); admin.login("admin@checklist.local", "Admin@123")
mgr = Session(); mgr.login("manager@checklist.local", "Manager@123")
priya = Session(); priya.login("priya.shah@checklist.local", "Manager@123")
emp = Session(); emp.login("employee@checklist.local", "Employee@123")
maya = Session(); maya.login("maya.lin@checklist.local", "Employee@123")
cli = Session(); cli.login("client@checklist.local", "Client@123")

# setup: team, one evidence item assigned to employee 4, one item with nobody
mgr.get("/manager/projects/1")
mgr.post("/manager/projects/1/members", {"userId": "4"})
mgr.post("/manager/projects/1/members", {"userId": "5"})
mgr.post("/checklist/projects/1/items", {"title": "Signed validation plan", "section": "Planning", "priority": "HIGH", "evidenceRequired": "on", "clientVisible": "1"})
mgr.post("/checklist/projects/1/items", {"title": "Internal memo", "section": "Planning", "priority": "LOW", "clientVisible": "0"})
item = sql("select id from project_checklist_items where title='Signed validation plan'")
memo = sql("select id from project_checklist_items where title='Internal memo'")
mgr.post("/checklist/items/%s/assign" % item, {"userId": "4"})
emp.get("/checklist/items/" + item)
emp.post("/checklist/items/%s/start" % item, {})

# --- upload rules
emp.get("/checklist/items/" + item)
st, loc, body = upload(emp, "/checklist/items/%s/documents" % item, "plan.exe", b"MZ\x90\x00binary")
check("disallowed extension refused", "file type isn't allowed" in body, flash(body))
st, loc, body = upload(emp, "/checklist/items/%s/documents" % item, "fake.pdf", b"<html><script>alert(1)</script></html>")
check("content not matching .pdf refused", "don't match" in body, flash(body))
st, loc, body = upload(emp, "/checklist/items/%s/documents" % item, "page.txt", b"<!DOCTYPE html><html>")
check("HTML disguised as .txt refused", "don't match" in body, flash(body))
st, loc, body = upload(emp, "/checklist/items/%s/documents" % item, "big.pdf", b"%PDF-" + b"0" * (10 * 1024 * 1024 + 10))
check("file over 10 MB refused with message", "10 MB or smaller" in body, flash(body))
st, loc, body = upload(emp, "/checklist/items/%s/documents" % item, "empty.pdf", b"")
check("empty file refused", sql("select count(*) from checklist_documents") == "0", flash(body))
check("rejected uploads audited as FAILED", sql("select count(*) from audit_logs where action='DOCUMENT_UPLOAD_REJECTED' and result='FAILED'") != "0")
check("no files left behind by rejected uploads", not os.path.isdir(UPLOAD_DIR) or [f for f in os.listdir(UPLOAD_DIR) if not f.startswith(".")] == [], os.listdir(UPLOAD_DIR) if os.path.isdir(UPLOAD_DIR) else None)
st, loc, body = upload(emp, "/checklist/items/%s/documents" % item, "plan.pdf", PDF, with_csrf=False)
check("upload without CSRF token refused", st == 403 and sql("select count(*) from checklist_documents") == "0", st)

st, loc, body = upload(emp, "/checklist/items/%s/documents" % item, "../../etc/Plan v1.pdf", PDF, {"title": "Validation plan", "clientVisible": "1"})
check("valid PDF uploaded", sql("select count(*) from checklist_documents where item_id=%s" % item) == "1", flash(body))
doc = sql("select id from checklist_documents where item_id=%s" % item)
row = sql("select concat(original_name,'|',stored_name,'|',size_bytes,'|',sha256) from checklist_document_versions where document_id=%s" % doc).split("|")
check("folder part stripped from original name", row[0] == "Plan v1.pdf", row[0])
check("stored under random name, not original", re.fullmatch(r"[a-f0-9]{32}\.pdf", row[1]) is not None, row[1])
check("file stored outside the web app", os.path.isfile(os.path.join(UPLOAD_DIR, row[1])))
check("size and SHA-256 recorded", row[2] == str(len(PDF)) and row[3] == hashlib.sha256(PDF).hexdigest())
check("employee cannot make a document client-visible", sql("select client_visible from checklist_documents where id=%s" % doc) == "0")
check("upload audited", sql("select count(*) from audit_logs where action='DOCUMENT_UPLOADED' and record_id=%s" % doc) == "1")
check("no web-reachable copy", subprocess.run(["curl", "-s", "-o", "/dev/null", "-w", "%{http_code}", BASE + "/uploads/" + row[1]], capture_output=True, text=True).stdout in ("404", "302", "403"))

# --- download
st, h, body = emp.get("/checklist/documents/%s/download" % doc, follow=False)
check("holder downloads document", st == 200 and body.startswith("%PDF"), st)
check("download is an attachment with nosniff", "attachment" in (h.get("Content-Disposition") or "") and h.get("X-Content-Type-Options") == "nosniff", dict(h))
check("download audited", sql("select count(*) from audit_logs where action='DOCUMENT_DOWNLOADED' and record_id=%s" % doc) == "1")
st, h, body = maya.get("/checklist/documents/%s/download" % doc, follow=False)
check("team member who is not holder or uploader cannot download", st == 403, st)
st, h, body = priya.get("/checklist/documents/%s/download" % doc, follow=False)
check("manager of another project cannot download", st == 403, st)
st, h, body = mgr.get("/checklist/documents/%s/download" % doc, follow=False)
check("project manager downloads", st == 200, st)
st, h, body = admin.get("/checklist/documents/%s/download" % doc, follow=False)
check("admin downloads", st == 200, st)
st, h, body = cli.get("/checklist/documents/%s/download" % doc, follow=False)
check("client blocked from internal download URL", st == 403, st)
st, h, body = emp.get("/checklist/documents/%s/download?v=99" % doc, follow=False)
check("missing version gives 404", st == 404, st)
st, h, body = emp.get("/checklist/documents/%s/download?v=../../x" % doc, follow=False)
check("junk version number refused", st == 404, st)

# --- new version
emp.get("/checklist/items/" + item)
st, loc, body = upload(emp, "/checklist/documents/%s/versions" % doc, "plan-v2.pdf", PDF2)
check("new version uploaded", sql("select current_version from checklist_documents where id=%s" % doc) == "2", flash(body))
check("old version kept", sql("select count(*) from checklist_document_versions where document_id=%s" % doc) == "2")
st, h, body = emp.get("/checklist/documents/%s/download?v=1" % doc, follow=False)
check("version 1 still downloadable", st == 200 and "version two" not in body)
st, h, body = emp.get("/checklist/documents/%s/download" % doc, follow=False)
check("latest is version 2", "version two" in body)
st, h, body = emp.get("/employee/uploads")
check("My Uploads lists both versions", body.count("plan-v2.pdf") == 1 and body.count("Plan v1.pdf") == 1 and "(latest)" in body)
maya.get("/checklist/items/" + item)
st, loc, body = upload(maya, "/checklist/items/%s/documents" % item, "x.pdf", PDF)
check("non-holder employee cannot upload", sql("select count(*) from checklist_documents where item_id=%s" % item) == "1", flash(body))
st, loc, body = upload(maya, "/checklist/documents/%s/versions" % doc, "x.pdf", PDF)
check("non-holder employee cannot add a version", sql("select current_version from checklist_documents where id=%s" % doc) == "2", flash(body))

# --- evidence rule now satisfied; submit and approve
emp.get("/checklist/items/" + item)
emp.post("/checklist/items/%s/submit" % item, {"note": "Signed plan attached."})
check("evidence item submits once a document exists", sql("select status from project_checklist_items where id=%s" % item) == "SUBMITTED")
st, loc, body = upload(emp, "/checklist/documents/%s/versions" % doc, "late.pdf", PDF)
check("employee cannot change evidence while in review", sql("select current_version from checklist_documents where id=%s" % doc) == "2", flash(body))

# --- client visibility
mgr.get("/checklist/items/" + item)
mgr.post("/checklist/documents/%s/visibility" % doc, {"visible": "1"})
check("manager marks document shareable", sql("select client_visible from checklist_documents where id=%s" % doc) == "1")
st, h, body = cli.get("/client/projects/1")
check("client does not see document before approval", "Validation plan" not in body.split("Approved documents")[-1], "")
st, h, body = cli.get("/client/projects/1/documents/%s" % doc, follow=False)
check("client download refused before approval", st == 403, st)
mgr.post("/checklist/items/%s/review" % item, {"decision": "APPROVED", "comment": "Signed and complete."})
st, h, body = cli.get("/client/projects/1")
check("client sees approved document", "Validation plan" in body and "/client/projects/1/documents/%s" % doc in body)
check("client page shows progress and item status", "Checklist progress" in body and "Signed validation plan" in body and "Approved" in body)
check("client page hides internal-only item", "Internal memo" not in body)
check("client page shows no employee names or comments", "John" not in body and "Signed plan attached." not in body and "Signed and complete." not in body
      and sql("select full_name from users where id=4") not in body)
st, h, body = cli.get("/client/projects/1/documents/%s" % doc, follow=False)
check("client downloads approved document", st == 200 and "version two" in body, st)
cli2 = Session()
admin.get("/admin/users/new")
admin.post("/admin/users", dict(fullName="Other Client", email="other.client@checklist.local", phone="", department="Quality",
                                designation="Lead", role="CLIENT", status="ACTIVE", password="Client@12345", companyName="Northwind Labs"))
cli2.login("other.client@checklist.local", "Client@12345")
st, h, body = cli2.get("/client/projects/1/documents/%s" % doc, follow=False)
check("other client (same company) cannot download", st == 403, st)
st, h, body = cli.get("/client/projects/2/documents/%s" % doc, follow=False)
check("document id under the wrong project refused", st == 403, st)
mgr.post("/checklist/documents/%s/visibility" % doc, {"visible": "0"})
st, h, body = cli.get("/client/projects/1/documents/%s" % doc, follow=False)
check("client loses access when made internal again", st == 403, st)
check("visibility changes audited", sql("select count(*) from audit_logs where action='DOCUMENT_VISIBILITY_CHANGED' and record_id=%s" % doc) == "2")
st, loc, body = upload(emp, "/checklist/documents/%s/versions" % doc, "after.pdf", PDF)
check("approved evidence is locked", sql("select current_version from checklist_documents where id=%s" % doc) == "2", flash(body))

# --- PNG and manager upload on memo
mgr.get("/checklist/items/" + memo)
st, loc, body = upload(mgr, "/checklist/items/%s/documents" % memo, "screen.png", PNG, {"title": "Screenshot"})
check("manager uploads PNG to an item", sql("select count(*) from checklist_documents where item_id=%s" % memo) == "1", flash(body))
st, h, body = mgr.get("/checklist/items/" + memo)
check("item page lists document with versions", "Screenshot" in body and "Versions (1)" in body)

# stored-file tamper check: a stored name with a path is never served
sql("update checklist_document_versions set stored_name='../../../../etc/passwd' where document_id=(select id from checklist_documents where item_id=%s)" % memo)
d2 = sql("select id from checklist_documents where item_id=%s" % memo)
st, h, body = mgr.get("/checklist/documents/%s/download" % d2, follow=False)
check("tampered stored name is not served", st == 404 and "root:" not in body, st)

passed = sum(1 for _, ok in results if ok)
print("\n%d of %d checks passed" % (passed, len(results)))
sys.exit(0 if passed == len(results) else 1)
