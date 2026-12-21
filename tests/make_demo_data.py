#!/usr/bin/env python3
"""
Builds database/demo_data.sql and the small sample PDFs in database/demo_files/ (v5.2).

Demo data for showing the app: plain Indian names, 2 clients, 4 projects, templates, checklist items
in every status, documents with versions, reviews, client answers, comments, Project Activity and
Audit Logs. Every value is made up: emails use the reserved ".test" domain (no mail can reach anyone),
and no real PAN, GSTIN, Aadhaar or bank number appears anywhere.

Run:  python3 tests/make_demo_data.py      (writes the SQL and the PDFs; safe to run again)
"""
import base64
import hashlib
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(HERE)
OUT_SQL = os.path.join(ROOT, "database", "demo_data.sql")
OUT_FILES = os.path.join(ROOT, "database", "demo_files")

DEMO_PASSWORD = "Demo@2026"
STAFF = "compliancegroup.test"


def pw_hash(password, key):
    # Same format as PasswordUtil: pbkdf2$65536$<salt b64>$<key b64>, PBKDF2-HMAC-SHA256, 256-bit key.
    # Salt is fixed per account so the file is the same every time it is built.
    salt = hashlib.sha256(("cms-demo-salt:" + key).encode()).digest()[:16]
    dk = hashlib.pbkdf2_hmac("sha256", password.encode(), salt, 65536, 32)
    return "pbkdf2$65536$" + base64.b64encode(salt).decode() + "$" + base64.b64encode(dk).decode()


def q(v):
    if v is None:
        return "NULL"
    if isinstance(v, bool):
        return "1" if v else "0"
    if isinstance(v, int):
        return str(v)
    if isinstance(v, str) and v.startswith("@"):
        return v
    return "'" + str(v).replace("\\", "\\\\").replace("'", "''") + "'"


# ------------------------------------------------------------------ small PDF maker

def make_pdf(lines):
    """A one-page PDF with plain text lines (Helvetica)."""
    def esc(s):
        return s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
    body = ["BT", "/F1 18 Tf", "60 780 Td", "(" + esc(lines[0]) + ") Tj", "/F1 11 Tf"]
    for ln in lines[1:]:
        body.append("0 -20 Td")
        body.append("(" + esc(ln) + ") Tj")
    body.append("ET")
    stream = "\n".join(body).encode("latin-1")
    objs = [
        b"<< /Type /Catalog /Pages 2 0 R >>",
        b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 5 0 R >> >> /Contents 4 0 R >>",
        b"<< /Length " + str(len(stream)).encode() + b" >>\nstream\n" + stream + b"\nendstream",
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
    ]
    out = bytearray(b"%PDF-1.4\n")
    offsets = []
    for n, o in enumerate(objs, 1):
        offsets.append(len(out))
        out += str(n).encode() + b" 0 obj\n" + o + b"\nendobj\n"
    xref = len(out)
    out += b"xref\n0 " + str(len(objs) + 1).encode() + b"\n0000000000 65535 f \n"
    for off in offsets:
        out += ("%010d 00000 n \n" % off).encode()
    out += b"trailer\n<< /Size " + str(len(objs) + 1).encode() + b" /Root 1 0 R >>\nstartxref\n" + str(xref).encode() + b"\n%%EOF\n"
    return bytes(out)


def size_text(n):
    # Same as DocumentVersion.getSizeText for small files
    if n < 1024:
        return f"{n} B"
    if n < 1024 * 1024:
        return f"{n / 1024:.1f} KB"
    return f"{n / (1024 * 1024):.1f} MB"


# ------------------------------------------------------------------ the data

USERS = [
    # key, name, email, phone, department, designation, company, role, employee?, active
    ("admin",  "Kiran Kumar",     f"kiran.kumar@{STAFF}",   "+91 90000 00001", "Administration",        "System Administrator", None, "ADMIN",    False, True),
    ("priya",  "Priya Sharma",    f"priya.sharma@{STAFF}",  "+91 90000 00002", "Tax & Compliance",      "Compliance Manager",   None, "MANAGER",  False, True),
    ("rahul",  "Rahul Reddy",     f"rahul.reddy@{STAFF}",   "+91 90000 00003", "Tax & Compliance",      "GST Associate",        None, "EMPLOYEE", True,  True),
    ("anjali", "Anjali Rao",      f"anjali.rao@{STAFF}",    "+91 90000 00004", "Tax & Compliance",      "Senior Associate, TDS", None, "EMPLOYEE", True, True),
    ("sai",    "Sai Teja Goud",   f"saiteja.goud@{STAFF}",  "+91 90000 00005", "Tax & Compliance",      "Associate",            None, "EMPLOYEE", True,  True),
    ("divya",  "Divya Nair",      f"divya.nair@{STAFF}",    "+91 90000 00006", "Corporate Secretarial", "CS Associate",         None, "EMPLOYEE", True,  True),
    ("arjun",  "Arjun Varma",     f"arjun.varma@{STAFF}",   "+91 90000 00007", "Tax & Compliance",      "Junior Associate",     None, "EMPLOYEE", True,  True),
    ("harish", "Harish Babu",     f"harish.babu@{STAFF}",   "+91 90000 00008", "Tax & Compliance",      "Associate",            None, "EMPLOYEE", True,  False),
    ("c_slt",  "Lakshmi Prasad",  "lakshmi.prasad@srilakshmitextiles.test", "+91 90000 00101", "Client", "Director",       "Sri Lakshmi Textiles Pvt Ltd", "CLIENT", False, True),
    ("c_haf",  "Mohammed Imran",  "imran@hyderabadagrofoods.test",          "+91 90000 00102", "Client", "Finance Manager", "Hyderabad Agro Foods",         "CLIENT", False, True),
]
NAME = {u[0]: u[1] for u in USERS}
ROLE = {u[0]: u[7] for u in USERS}

TEMPLATES = [
    ("t_gst9", "GST Annual Return (GSTR-9 and 9C)", "Yearly GST return and reconciliation statement for a regular taxpayer.", "GST", "2026-12-01 10:05:00", [
        ("Collect from client", [
            ("Collect GSTR-1 and GSTR-3B filed copies (Apr to Mar)", "All 12 months of outward supply and summary returns for the year.", 1, "PDF copies downloaded from the GST portal", "HIGH"),
            ("Collect purchase and sales registers", "Full year registers from the client's accounts team.", 1, "Excel registers for the year", "HIGH"),
        ]),
        ("Reconcile", [
            ("Reconcile GSTR-2B with the purchase register", "Find invoices missing on either side and the ITC difference.", 1, "Reconciliation sheet", "CRITICAL"),
            ("Match turnover with the audited financial statements", "Explain every difference between books and returns.", 1, "Turnover working", "HIGH"),
            ("List ITC to reverse and tax to pay through DRC-03", "Any shortfall found during reconciliation.", 1, "Working sheet", "MEDIUM"),
        ]),
        ("Prepare and file", [
            ("Prepare GSTR-9 draft for client approval", "Fill all tables and share the draft with the client.", 1, "Draft GSTR-9 (PDF)", "HIGH"),
            ("Prepare GSTR-9C reconciliation statement", "Needed when turnover is above Rs 5 crore.", 1, "Draft GSTR-9C (PDF)", "HIGH"),
            ("File GSTR-9 and share the acknowledgement (ARN)", "File after the client approves the draft.", 1, "Filing acknowledgement", "CRITICAL"),
        ]),
    ]),
    ("t_tds", "Quarterly TDS Return (24Q and 26Q)", "TDS returns for salary (24Q) and other payments (26Q) for one quarter.", "TDS", "2026-12-01 10:20:00", [
        ("Collect data", [
            ("Collect vendor payment details for the quarter", "Payments where TDS was deducted, with the vendor's PAN.", 1, "Excel of payments with vendor PANs", "HIGH"),
            ("Collect salary details and employee PANs", "Needed for Form 24Q.", 1, "Salary sheet for the quarter", "HIGH"),
        ]),
        ("Check and prepare", [
            ("Match TDS challans on TRACES", "Every challan paid in the quarter must be matched.", 1, "Challan status report", "CRITICAL"),
            ("Verify vendor PANs on TRACES", "Wrong PANs lead to short deduction notices.", 1, "PAN verification report", "MEDIUM"),
            ("Prepare 24Q and 26Q files and validate them", "Use the return preparation utility and the validation utility.", 1, "Validation report", "HIGH"),
        ]),
        ("File and share", [
            ("File the returns and share the acknowledgement", "Upload on the income tax portal.", 1, "Acknowledgement and Form 27A", "CRITICAL"),
            ("Issue Form 16A to vendors", "Download from TRACES after the return is processed.", 1, "Form 16A files", "MEDIUM"),
        ]),
    ]),
    ("t_gstreg", "GST Registration: Additional Place of Business", "Adding a new branch or warehouse to an existing GST registration.", "GST", "2026-12-01 10:35:00", [
        ("Documents", [
            ("Collect rent agreement or ownership proof for the premises", "Rent agreement on stamp paper, or the property tax receipt if owned.", 1, "Signed rent agreement (PDF)", "HIGH"),
            ("Collect the latest electricity bill of the premises", "Not older than two months.", 1, "Electricity bill (PDF)", "MEDIUM"),
            ("Collect NOC from the owner of the premises", "Signed by the owner, with the owner's ID proof.", 1, "Signed NOC", "MEDIUM"),
            ("Take photos of the premises with the name board", "Outside view showing the board, and one inside view.", 1, "Photos (PDF)", "LOW"),
        ]),
        ("Application", [
            ("File the amendment (REG-14) on the GST portal", "Core field amendment to add the new place of business.", 1, "ARN acknowledgement", "CRITICAL"),
            ("Reply to the clarification notice (REG-03), if any", "Reply within 7 working days of the notice.", 1, "Reply copy", "HIGH"),
        ]),
        ("After approval", [
            ("Share the amended registration certificate with the client", "Download the updated certificate after approval.", 1, "Amended certificate", "MEDIUM"),
        ]),
    ]),
    ("t_roc", "Annual ROC Filing (AOC-4 and MGT-7)", "Yearly filing of financial statements and annual return with the Registrar of Companies.", "ROC", "2026-12-02 11:00:00", [
        ("Collect", [
            ("Collect audited financial statements and auditor's report", "Signed copies for the financial year.", 1, "Signed PDF", "HIGH"),
            ("Collect the Board report and AGM notice", "As approved by the Board.", 1, "Board report and notice", "HIGH"),
            ("Collect AGM minutes and the list of shareholders", "List as on the date of the AGM.", 1, "Minutes and shareholder list", "MEDIUM"),
            ("Check DIN KYC and DSC validity of directors", "Every signing director needs a valid DSC.", 0, None, "MEDIUM"),
        ]),
        ("Prepare", [
            ("Prepare form AOC-4", "Financial statements form.", 1, "Draft AOC-4", "HIGH"),
            ("Prepare form MGT-7", "Annual return form.", 1, "Draft MGT-7", "HIGH"),
        ]),
        ("File", [
            ("File AOC-4 within 30 days of the AGM", "Late filing attracts additional fees per day.", 1, "SRN challan", "CRITICAL"),
            ("File MGT-7 within 60 days of the AGM", "Late filing attracts additional fees per day.", 1, "SRN challan", "CRITICAL"),
        ]),
    ]),
]

PROJECTS = [
    dict(key="p1", code="PRJ-2026-1001", name="GST Annual Return FY 2025-26",
         desc="Prepare and file GSTR-9 and GSTR-9C for FY 2025-26. The due date is 31 Dec 2026. The client's turnover is above Rs 5 crore, so the reconciliation statement is also needed.",
         cat="GST", client="c_slt", contact="Lakshmi Prasad", start="2026-12-01", expected="2026-12-29", deadline="2026-12-31",
         dept="Tax & Compliance", prio="CRITICAL", status="IN_PROGRESS", created="2026-12-01 11:10:00", tpl="t_gst9",
         team=[("rahul", "2026-12-01 11:15:00"), ("sai", "2026-12-01 11:15:00"), ("arjun", "2026-12-01 11:15:00")]),
    dict(key="p2", code="PRJ-2026-1002", name="TDS Return Q3 FY 2026-27 (Oct to Dec)",
         desc="Quarterly TDS returns 24Q and 26Q for October to December 2026. Due on 31 Jan 2027. Form 16A to vendors after filing.",
         cat="TDS", client="c_slt", contact="Lakshmi Prasad", start="2026-12-10", expected="2027-01-25", deadline="2027-01-31",
         dept="Tax & Compliance", prio="HIGH", status="IN_PROGRESS", created="2026-12-10 10:30:00", tpl="t_tds",
         team=[("anjali", "2026-12-10 10:35:00"), ("divya", "2026-12-10 10:35:00")]),
    dict(key="p3", code="PRJ-2026-1003", name="GST Registration: Medchal Warehouse",
         desc="Add the new Medchal warehouse as an additional place of business in the client's GST registration.",
         cat="GST", client="c_haf", contact="Mohammed Imran", start="2026-12-01", expected="2027-01-05", deadline="2027-01-10",
         dept="Tax & Compliance", prio="MEDIUM", status="IN_PROGRESS", created="2026-12-01 15:00:00", tpl="t_gstreg",
         team=[("rahul", "2026-12-01 15:05:00"), ("arjun", "2026-12-01 15:05:00")]),
    dict(key="p4", code="PRJ-2026-1004", name="Annual ROC Filing FY 2025-26 (AOC-4 and MGT-7)",
         desc="The AGM was held on 15 Dec 2026 after the extension. AOC-4 is due within 30 days and MGT-7 within 60 days of the AGM.",
         cat="ROC", client="c_haf", contact="Mohammed Imran", start="2026-12-22", expected="2027-02-05", deadline="2027-02-13",
         dept="Corporate Secretarial", prio="HIGH", status="NOT_STARTED", created="2026-12-18 16:20:00", tpl="t_roc",
         team=[("divya", "2026-12-18 16:25:00"), ("sai", "2026-12-18 16:25:00")]),
]

# Per project item: (template step number counted from 1 across sections, due date, story)
# story keys: st=status, who=[assignees], at=assigned time, sub=submitted time,
# docs=[doc specs], rev=[(time, decision, comment)], cm=[(who, time, text)], na=reason, start=time started
ITEMS = {
    "p1": [
        (1, "2026-12-05", dict(st="APPROVED", who=["rahul"], at="2026-12-01 11:30:00", start="2026-12-02 10:00:00", sub="2026-12-04 17:40:00",
            docs=[dict(key="d_gstr_copies", title="GSTR-1 and GSTR-3B filed returns FY 2025-26", visible=True, versions=[("rahul", "2026-12-04 17:35:00", "GSTR-1_GSTR-3B_FY2025-26.pdf")],
                       client=[("view", 1, "2026-12-08 11:05:00"), ("CHANGES_REQUESTED", 1, "2026-12-08 11:12:00", "March 2026 GSTR-1 is missing from this file. Please add it and share the full year again.")])],
            rev=[("2026-12-05 12:10:00", "APPROVED", "All months are there and the totals match the portal. Approved.")])),
        (2, "2026-12-06", dict(st="APPROVED", who=["sai"], at="2026-12-01 11:30:00", start="2026-12-02 11:00:00", sub="2026-12-06 16:20:00",
            docs=[dict(key="d_registers", title="Purchase and sales registers FY 2025-26", visible=False, versions=[("sai", "2026-12-06 16:15:00", "Purchase_Sales_Register_FY2025-26.pdf")])],
            rev=[("2026-12-07 10:30:00", "APPROVED", "Registers received from the client's accounts team. Looks complete.")])),
        (3, "2026-12-18", dict(st="CHANGES_REQUESTED", who=["rahul"], at="2026-12-06 10:00:00", start="2026-12-08 09:45:00", sub="2026-12-15 18:05:00",
            docs=[dict(key="d_2b_recon", title="GSTR-2B vs purchase register reconciliation", visible=False, versions=[("rahul", "2026-12-15 18:00:00", "GSTR-2B_Reconciliation_v1.pdf")])],
            rev=[("2026-12-16 11:20:00", "CHANGES_REQUESTED", "The March invoices from Sri Venkateswara Yarns are missing from the sheet. Please add them and check the ITC total again.")],
            cm=[("rahul", "2026-12-17 10:15:00", "Asked the client's accountant for the March purchase invoices. Will update once they send them.")])),
        (4, "2026-12-23", dict(st="UNDER_REVIEW", who=["arjun"], at="2026-12-06 10:00:00", start="2026-12-09 10:30:00", sub="2026-12-20 17:30:00", review_start="2026-12-21 10:05:00",
            docs=[dict(key="d_turnover", title="Turnover working: books vs returns", visible=False, versions=[("arjun", "2026-12-20 17:25:00", "Turnover_Reconciliation_FY2025-26.pdf")])])),
        (5, "2026-12-22", dict(st="IN_PROGRESS", who=["sai"], at="2026-12-10 12:00:00", start="2026-12-12 10:00:00",
            cm=[("sai", "2026-12-19 15:40:00", "Waiting for the list of credit notes from the client. Rest of the working is ready.")])),
        (6, "2026-12-26", dict(st="ASSIGNED", who=["rahul", "arjun"], at="2026-12-18 12:30:00")),
        (7, "2026-12-28", dict(st="OPEN")),
        (8, "2026-12-31", dict(st="OPEN")),
    ],
    "p2": [
        (1, "2027-01-05", dict(st="SUBMITTED", who=["divya"], at="2026-12-10 11:00:00", start="2026-12-11 10:00:00", sub="2026-12-19 16:45:00",
            docs=[dict(key="d_vendor_pay", title="Vendor payments Oct to Dec 2026", visible=False, versions=[("divya", "2026-12-19 16:40:00", "Vendor_Payments_Q3_FY2026-27.pdf")])])),
        (2, "2027-01-05", dict(st="APPROVED", who=["anjali"], at="2026-12-10 11:00:00", start="2026-12-11 11:00:00", sub="2026-12-16 14:10:00",
            docs=[dict(key="d_salary", title="Salary details Q3 with employee PANs", visible=False, versions=[("anjali", "2026-12-16 14:05:00", "Salary_Details_Q3.pdf")])],
            rev=[("2026-12-17 10:40:00", "APPROVED", "Checked against the payroll summary. Fine.")])),
        (3, "2026-12-24", dict(st="IN_PROGRESS", who=["anjali"], at="2026-12-10 11:00:00", start="2026-12-17 11:30:00",
            cm=[("anjali", "2026-12-18 17:00:00", "October and November challans matched. December challan will be paid by 7 Jan.")])),
        (4, "2027-01-08", dict(st="ASSIGNED", who=["divya"], at="2026-12-15 10:00:00")),
        (5, "2027-01-20", dict(st="OPEN")),
        (6, "2027-01-31", dict(st="OPEN")),
        (7, "2027-01-31", dict(st="OPEN")),
    ],
    "p3": [
        (1, "2026-12-05", dict(st="APPROVED", who=["arjun"], at="2026-12-01 15:20:00", start="2026-12-02 10:00:00", sub="2026-12-03 16:00:00",
            docs=[dict(key="d_rent", title="Rent agreement for Medchal warehouse", visible=False, versions=[("arjun", "2026-12-03 15:55:00", "Rent_Agreement_Medchal_Warehouse.pdf")])],
            rev=[("2026-12-04 10:15:00", "APPROVED", "Agreement is signed by both sides and stamped. Approved.")])),
        (2, "2026-12-05", dict(st="APPROVED", who=["arjun"], at="2026-12-01 15:20:00", start="2026-12-02 10:05:00", sub="2026-12-05 12:40:00",
            docs=[dict(key="d_ebill", title="Electricity bill for Medchal warehouse", visible=False,
                       versions=[("arjun", "2026-12-03 16:00:00", "Electricity_Bill_Aug_2026.pdf"), ("arjun", "2026-12-05 12:35:00", "Electricity_Bill_Nov_2026.pdf")])],
            rev=[("2026-12-04 10:20:00", "CHANGES_REQUESTED", "This bill is from August. Please get the latest bill (November 2026)."),
                 ("2026-12-05 15:00:00", "APPROVED", "November bill is fine.")],
            first_sub="2026-12-03 16:05:00")),
        (3, "2026-12-08", dict(st="APPROVED", who=["rahul"], at="2026-12-01 15:20:00", start="2026-12-03 10:00:00", sub="2026-12-07 13:00:00",
            docs=[dict(key="d_noc", title="NOC from owner of the premises", visible=False, versions=[("rahul", "2026-12-07 12:55:00", "NOC_Owner_Medchal.pdf")])],
            rev=[("2026-12-08 10:00:00", "APPROVED", "NOC is signed and the owner's ID proof is attached.")])),
        (4, "2026-12-08", dict(st="COMPLETED", who=["arjun"], at="2026-12-01 15:20:00", start="2026-12-06 11:00:00", sub="2026-12-06 17:30:00",
            docs=[dict(key="d_photos", title="Photos of the premises with name board", visible=False, versions=[("arjun", "2026-12-06 17:25:00", "Premises_Photos_Medchal.pdf")])],
            rev=[("2026-12-07 10:00:00", "APPROVED", "Name board is clearly visible. Good.")], completed="2026-12-07 10:05:00")),
        (5, "2026-12-12", dict(st="APPROVED", who=["rahul"], at="2026-12-08 10:30:00", start="2026-12-09 10:00:00", sub="2026-12-11 16:30:00",
            docs=[dict(key="d_arn", title="REG-14 amendment ARN acknowledgement", visible=True, versions=[("rahul", "2026-12-11 16:25:00", "REG-14_ARN_Acknowledgement.pdf")],
                       client=[("view", 1, "2026-12-12 09:40:00"), ("ACCEPTED", 1, "2026-12-12 09:42:00", "Received, thank you.")])],
            rev=[("2026-12-12 09:15:00", "APPROVED", "Application filed. Sharing the acknowledgement with the client.")])),
        (6, "2026-12-19", dict(st="NOT_APPLICABLE", na="No clarification notice was issued by the GST officer.", na_at="2026-12-19 11:00:00")),
        (7, "2026-12-20", dict(st="IN_PROGRESS", who=["rahul"], at="2026-12-12 09:20:00", start="2026-12-15 10:00:00",
            cm=[("rahul", "2026-12-20 16:10:00", "Approval still pending on the portal. Will follow up with the GST office on Monday.")])),
    ],
    "p4": [
        (1, "2026-12-26", dict(st="ASSIGNED", who=["divya"], at="2026-12-18 16:30:00")),
        (2, "2026-12-26", dict(st="ASSIGNED", who=["divya"], at="2026-12-18 16:30:00")),
        (3, "2026-12-30", dict(st="ASSIGNED", who=["sai"], at="2026-12-18 16:30:00")),
        (4, "2026-12-30", dict(st="OPEN")),
        (5, "2027-01-08", dict(st="OPEN")),
        (6, "2027-02-05", dict(st="OPEN")),
        (7, "2027-01-14", dict(st="OPEN")),
        (8, "2027-02-13", dict(st="OPEN")),
    ],
}

PROJECT_LOG_EXTRA = {
    # project key -> list of (who, time, action, description) extra Project Activity lines
    "p1": [("priya", "2026-12-08 15:30:00", "PROJECT_STATUS_CHANGED", "Status changed from Not Started to In Progress")],
}


# ------------------------------------------------------------------ SQL writer

class W:
    def __init__(self):
        self.lines = []
        self.files = {}  # stored_name -> bytes

    def emit(self, s):
        self.lines.append(s)

    def insert(self, table, row, var=None):
        cols = ", ".join(row.keys())
        vals = ", ".join(q(v) for v in row.values())
        self.emit(f"  INSERT INTO {table} ({cols}) VALUES ({vals});")
        if var:
            self.emit(f"  SET {var} = LAST_INSERT_ID();")

    def audit(self, who, when, action, module, rtype=None, rid=None, project=None, prev=None, new=None, reason=None, details=None, result="SUCCESS"):
        self.insert("audit_logs", dict(actor_user_id=("@" + who) if who else None, actor_name=NAME.get(who), actor_role=ROLE.get(who),
                                       action=action, module=module, record_type=rtype, record_id=rid, project_id=project,
                                       previous_value=prev, new_value=new, reason=reason, result=result, details=details,
                                       ip_address="192.168.1.24", created_at=when))

    def activity(self, who, when, action, etype, eid, desc):
        self.insert("activity_logs", dict(user_id="@" + who, action=action, entity_type=etype, entity_id=eid, description=desc, created_at=when))


def build():
    w = W()
    w.emit("  -- users ---------------------------------------------------------------")
    w.emit("  SET @n := GREATEST(1,")
    w.emit("    COALESCE((SELECT next_val FROM id_sequences WHERE name = 'employee'), 1),")
    w.emit("    COALESCE((SELECT MAX(CAST(SUBSTRING(employee_id, 4) AS UNSIGNED)) + 1 FROM employee_id_registry WHERE employee_id REGEXP '^EMP[0-9]+$'), 1),")
    w.emit("    COALESCE((SELECT MAX(CAST(SUBSTRING(employee_id, 4) AS UNSIGNED)) + 1 FROM users WHERE employee_id REGEXP '^EMP[0-9]+$'), 1));")
    created = {}
    t0 = ["2026-12-01 09:10:00", "2026-12-01 09:15:00", "2026-12-01 09:20:00", "2026-12-01 09:22:00", "2026-12-01 09:24:00",
          "2026-12-01 09:26:00", "2026-12-01 09:28:00", "2026-12-01 09:30:00", "2026-12-01 09:40:00", "2026-12-01 09:45:00"]
    for idx, (key, name, email, phone, dept, desig, company, role, is_emp, active) in enumerate(USERS):
        created[key] = t0[idx]
        if is_emp:
            w.emit("  SET @emp := CONCAT('EMP', LPAD(@n, 3, '0')); SET @n := @n + 1;")
        w.insert("users", dict(employee_id="@emp" if is_emp else None, full_name=name, email=email, phone=phone, department=dept,
                               designation=desig, company_name=company, password_hash=pw_hash(DEMO_PASSWORD, email), role=role,
                               is_active=1, created_at=t0[idx]), var="@" + key)
        if is_emp:
            w.emit(f"  INSERT INTO employee_id_registry (employee_id, user_id, assigned_at) VALUES (@emp, @{key}, {q(t0[idx])});")
        if key != "admin":
            emp_sql = "', ', @emp, " if is_emp else ""
            w.emit("  INSERT INTO activity_logs (user_id, action, entity_type, entity_id, description, created_at) VALUES (@admin, 'USER_CREATED', 'USER', @" + key + ", "
                   "CONCAT('Created user " + name + " (" + role + "', " + emp_sql + "')'), " + q(t0[idx]) + ");")
            w.emit("  INSERT INTO audit_logs (actor_user_id, actor_name, actor_role, action, module, record_type, record_id, new_value, result, details, ip_address, created_at) "
                   "VALUES (@admin, " + q(NAME["admin"]) + ", 'ADMIN', 'USER_CREATED', 'USER_MANAGEMENT', 'USER', @" + key + ", CONCAT('" + role + "', " + emp_sql + "', ACTIVE'), 'SUCCESS', "
                   + q("Created user " + name + " (" + email + ")") + ", '192.168.1.24', " + q(t0[idx]) + ");")
    w.emit("  INSERT INTO id_sequences (name, next_val) VALUES ('employee', @n) ON DUPLICATE KEY UPDATE next_val = GREATEST(next_val, @n);")
    # Harish left: deactivated with a reason
    w.emit("  UPDATE users SET is_active = 0 WHERE id = @harish;")
    w.insert("user_status_history", dict(user_id="@harish", action="DEACTIVATED", reason="Left the company on 30 Nov 2026.", performed_by="@admin", performed_at="2026-12-02 10:00:00"))
    w.activity("admin", "2026-12-02 10:00:00", "USER_DEACTIVATED", "USER", "@harish", "Deactivated user " + NAME["harish"])
    w.audit("admin", "2026-12-02 10:00:00", "USER_DEACTIVATED", "USER_MANAGEMENT", "USER", "@harish", prev="ACTIVE", new="INACTIVE",
            reason="Left the company on 30 Nov 2026.", details="Deactivated user " + NAME["harish"])

    # templates
    w.emit("")
    w.emit("  -- checklist templates -------------------------------------------------")
    tsteps = {}
    for tkey, tname, tdesc, tcat, tat, sections in TEMPLATES:
        w.insert("checklist_templates", dict(name=tname, description=tdesc, category=tcat, is_active=1, created_by="@admin", created_at=tat, updated_at=tat), var="@" + tkey)
        w.audit("admin", tat, "TEMPLATE_CREATED", "CHECKLIST_TEMPLATES", "TEMPLATE", "@" + tkey, new=tname, details="Category: " + tcat)
        steps = []
        for sn, (sname, items) in enumerate(sections, 1):
            svar = f"@{tkey}_s{sn}"
            w.insert("checklist_template_sections", dict(template_id="@" + tkey, name=sname, sort_order=sn), var=svar)
            for itn, (title, desc, ev, notes, prio) in enumerate(items, 1):
                ivar = f"@{tkey}_i{len(steps) + 1}"
                w.insert("checklist_template_items", dict(template_id="@" + tkey, section_id=svar, title=title, description=desc,
                                                          evidence_required=ev, evidence_notes=notes, priority=prio, sort_order=itn), var=ivar)
                steps.append(dict(var=ivar, section=sname, title=title, desc=desc, ev=ev, notes=notes, prio=prio))
        tsteps[tkey] = (tname, steps)

    # projects
    for p in PROJECTS:
        pk = p["key"]
        client = [u for u in USERS if u[0] == p["client"]][0]
        w.emit("")
        w.emit(f"  -- project {p['code']} {p['name']} " + "-" * 10)
        w.insert("projects", dict(project_code=p["code"], project_name=p["name"], description=p["desc"], project_category=p["cat"],
                                  client_name=client[6], client_contact_person=p["contact"], client_email=client[2], client_phone=client[3],
                                  client_user_id="@" + p["client"], start_date=p["start"], expected_completion_date=p["expected"], deadline=p["deadline"],
                                  manager_id="@priya", department=p["dept"], priority=p["prio"], status=p["status"], is_archived=0,
                                  created_by="@priya", created_at=p["created"], updated_at=p["created"]), var="@" + pk)
        w.activity("priya", p["created"], "PROJECT_CREATED", "PROJECT", "@" + pk, f"Created project {p['code']} ({p['name']})")
        w.audit("priya", p["created"], "PROJECT_CREATED", "PROJECT_MANAGEMENT", "PROJECT", "@" + pk, project="@" + pk,
                new=f"{p['code']} {p['name']}, Not Started", details="Created project " + p["code"])
        for who, at in p["team"]:
            w.insert("project_members", dict(project_id="@" + pk, user_id="@" + who, added_by="@priya", added_at=at))
            w.activity("priya", at, "PROJECT_MEMBER_ADDED", "PROJECT", "@" + pk, f"Added {NAME[who]} to the project team")
            w.audit("priya", at, "PROJECT_MEMBER_ADDED", "PROJECT_MANAGEMENT", "PROJECT", "@" + pk, project="@" + pk, new=NAME[who])
        tname, steps = tsteps[p["tpl"]]
        apply_at = p["team"][0][1].replace(":05:00", ":10:00").replace(":15:00", ":20:00").replace(":25:00", ":28:00").replace(":35:00", ":38:00")
        w.activity("priya", apply_at, "CHECKLIST_TEMPLATE_APPLIED", "PROJECT", "@" + pk, f"Applied checklist template \"{tname}\" ({len(steps)} items)")
        w.audit("priya", apply_at, "CHECKLIST_TEMPLATE_APPLIED", "CHECKLIST", "PROJECT", "@" + pk, project="@" + pk, new=tname, details=f"{len(steps)} items")
        if p["status"] == "IN_PROGRESS":
            when = PROJECT_LOG_EXTRA.get(pk, [(None, None, None, None)])[0][1] or apply_at.replace(":10:00", ":45:00").replace(":20:00", ":45:00").replace(":38:00", ":50:00")
            w.activity("priya", when, "PROJECT_STATUS_CHANGED", "PROJECT", "@" + pk, "Status changed from Not Started to In Progress")
            w.audit("priya", when, "PROJECT_STATUS_CHANGED", "PROJECT_MANAGEMENT", "PROJECT", "@" + pk, project="@" + pk, prev="Not Started", new="In Progress")

        latest = p["created"]
        for sort, (stepno, due, s) in enumerate(ITEMS[pk], 1):
            st = steps[stepno - 1]
            iv = f"@{pk}_i{sort}"
            status = s["st"]
            who = s.get("who", [])
            reviews = s.get("rev", [])
            last_rev = reviews[-1] if reviews else None
            reviewed_by = "@priya" if (last_rev or s.get("review_start")) else None
            reviewed_at = last_rev[0] if last_rev else None
            needs_new = 1 if status == "CHANGES_REQUESTED" else 0
            row = dict(project_id="@" + pk, template_id="@" + p["tpl"], template_item_id=st["var"], section=st["section"], title=st["title"],
                       description=st["desc"], evidence_required=st["ev"], evidence_notes=st["notes"], priority=st["prio"], due_date=due,
                       status=status, assigned_to=("@" + who[0]) if who else None, assigned_by="@priya" if who else None,
                       assigned_at=s.get("at"), allocation_mode="MANAGER" if who else None, submitted_at=s.get("sub"),
                       reviewed_by=reviewed_by, reviewed_at=reviewed_at, na_reason=s.get("na"), client_visible=1,
                       needs_new_version=needs_new, sort_order=sort, created_by="@priya", created_at=apply_at)
            times = [t for t in [apply_at, s.get("at"), s.get("start"), s.get("sub"), reviewed_at, s.get("review_start"), s.get("completed"), s.get("na_at")] if t]
            for c in s.get("cm", []):
                times.append(c[1])
            row["updated_at"] = max(times)
            latest = max(latest, row["updated_at"])
            w.insert("project_checklist_items", row, var=iv)
            title = st["title"]
            if who:
                for u in who:
                    w.insert("checklist_item_assignees", dict(item_id=iv, user_id="@" + u, assigned_by="@priya", assigned_at=s["at"]))
                names = ", ".join(NAME[u] for u in who)
                w.activity("priya", s["at"], "CHECKLIST_ITEM_ASSIGNED", "PROJECT", "@" + pk, f"Assigned \"{title}\" to {names}")
                w.audit("priya", s["at"], "CHECKLIST_ITEM_ASSIGNED", "CHECKLIST", "CHECKLIST_ITEM", iv, project="@" + pk, new=names)
            if s.get("start"):
                w.audit(who[0], s["start"], "CHECKLIST_ITEM_STARTED", "CHECKLIST", "CHECKLIST_ITEM", iv, project="@" + pk, prev="Assigned", new="In Progress")
            # documents
            for d in s.get("docs", []):
                dv = "@" + d["key"]
                first_by, first_at, _ = d["versions"][0]
                last_at = d["versions"][-1][1]
                w.insert("checklist_documents", dict(item_id=iv, project_id="@" + pk, title=d["title"], current_version=len(d["versions"]),
                                                     client_visible=1 if d["visible"] else 0, created_by="@" + first_by, created_at=first_at,
                                                     updated_at=last_at), var=dv)
                for vn, (by, at, fname) in enumerate(d["versions"], 1):
                    pdf = make_pdf([
                        d["title"],
                        f"Client: {client[6]}",
                        f"Project: {p['code']} {p['name']}",
                        f"Checklist item: {title}",
                        f"Version {vn}, uploaded by {NAME[by]}",
                        "",
                        "SAMPLE DOCUMENT FOR THE DEMO. Not a real document.",
                        "All names, numbers and figures are made up.",
                    ])
                    stored = hashlib.md5(f"cms-demo:{d['key']}:v{vn}".encode()).hexdigest() + ".pdf"
                    w.files[stored] = pdf
                    sha = hashlib.sha256(pdf).hexdigest()
                    w.insert("checklist_document_versions", dict(document_id=dv, version_no=vn, original_name=fname, stored_name=stored,
                                                                 content_type="application/pdf", size_bytes=len(pdf), sha256=sha,
                                                                 uploaded_by="@" + by, uploaded_at=at))
                    if vn == 1:
                        w.audit(by, at, "DOCUMENT_UPLOADED", "DOCUMENTS", "DOCUMENT", dv, project="@" + pk,
                                new=f"{d['title']} v1 ({fname}, {size_text(len(pdf))})", details=f"Item: {title}; SHA-256 {sha}")
                    else:
                        w.audit(by, at, "DOCUMENT_VERSION_UPLOADED", "DOCUMENTS", "DOCUMENT", dv, project="@" + pk,
                                prev=f"v{vn - 1}", new=f"v{vn} ({fname}, {size_text(len(pdf))})", details=f"Item: {title}; SHA-256 {sha}")
                if d["visible"]:
                    w.audit("priya", reviewed_at or first_at, "DOCUMENT_VISIBILITY_CHANGED", "DOCUMENTS", "DOCUMENT", dv,
                            project="@" + pk, prev="Internal", new="Visible to client", details=d["title"])
                for c in d.get("client", []):
                    if c[0] == "view":
                        w.insert("client_document_views", dict(document_id=dv, version_no=c[1], client_user_id="@" + p["client"], first_viewed_at=c[2]))
                    else:
                        decision, vno, at, comment = c
                        w.insert("client_document_feedback", dict(document_id=dv, version_no=vno, client_user_id="@" + p["client"], decision=decision,
                                                                  comment=comment, created_at=at))
                        ok = decision == "ACCEPTED"
                        what = f"{d['title']} v{vno}"
                        w.activity(p["client"], at, "CLIENT_DOCUMENT_ACCEPTED" if ok else "CLIENT_CHANGES_REQUESTED", "PROJECT", "@" + pk,
                                   (f"Client accepted \"{what}\"" if ok else f"Client asked for changes on \"{what}\""))
                        w.audit(p["client"], at, "CLIENT_DOCUMENT_ACCEPTED" if ok else "CLIENT_CHANGES_REQUESTED", "DOCUMENTS", "DOCUMENT", dv,
                                project="@" + pk, new="Accepted" if ok else "Changes requested", reason=comment, details=what)
                        if not ok:
                            w.emit(f"  UPDATE project_checklist_items SET needs_new_version = 1 WHERE id = {iv};")
            # submissions and reviews, in time order
            subs = []
            if s.get("first_sub"):
                subs.append(s["first_sub"])
            if s.get("sub"):
                subs.append(s["sub"])
            events = [(t, "sub", None) for t in subs] + [(r[0], "rev", r) for r in reviews]
            if s.get("review_start"):
                events.append((s["review_start"], "start", None))
            events.sort(key=lambda e: e[0])
            prev_state = "In Progress"
            for t, kind, r in events:
                if kind == "sub":
                    w.activity(who[0], t, "CHECKLIST_ITEM_SUBMITTED", "PROJECT", "@" + pk, f"{NAME[who[0]]} submitted \"{title}\" for review")
                    w.audit(who[0], t, "CHECKLIST_ITEM_SUBMITTED", "CHECKLIST", "CHECKLIST_ITEM", iv, project="@" + pk, prev=prev_state, new="Submitted")
                    prev_state = "Submitted"
                elif kind == "start":
                    w.audit("priya", t, "REVIEW_STARTED", "REVIEW", "CHECKLIST_ITEM", iv, project="@" + pk, prev="Submitted", new="Under Review")
                else:
                    when, decision, comment = r
                    w.insert("checklist_item_reviews", dict(item_id=iv, reviewer_id="@priya", decision=decision, comment=comment, reviewed_at=when))
                    ok = decision == "APPROVED"
                    w.activity("priya", when, "CHECKLIST_ITEM_APPROVED" if ok else "CHECKLIST_CHANGES_REQUESTED", "PROJECT", "@" + pk,
                               (f"Approved \"{title}\"" if ok else f"Requested changes on \"{title}\""))
                    w.audit("priya", when, "CHECKLIST_ITEM_APPROVED" if ok else "CHECKLIST_CHANGES_REQUESTED", "REVIEW", "CHECKLIST_ITEM", iv,
                            project="@" + pk, prev=prev_state, new="Approved" if ok else "Changes Requested", reason=comment)
                    prev_state = "Changes Requested"
            if s.get("completed"):
                w.activity("priya", s["completed"], "CHECKLIST_ITEM_COMPLETED", "PROJECT", "@" + pk, f"Completed \"{title}\"")
                w.audit("priya", s["completed"], "CHECKLIST_ITEM_COMPLETED", "CHECKLIST", "CHECKLIST_ITEM", iv, project="@" + pk, prev="Approved", new="Completed")
            if s.get("na"):
                w.audit("priya", s["na_at"], "CHECKLIST_ITEM_NOT_APPLICABLE", "CHECKLIST", "CHECKLIST_ITEM", iv, project="@" + pk, prev="Open", new="Not Applicable", reason=s["na"])
            for cw, ct, text in s.get("cm", []):
                w.insert("checklist_item_comments", dict(item_id=iv, user_id="@" + cw, body=text, created_at=ct))
                w.audit(cw, ct, "CHECKLIST_COMMENT_ADDED", "CHECKLIST", "CHECKLIST_ITEM", iv, project="@" + pk)
        w.emit(f"  UPDATE projects SET updated_at = {q(latest)} WHERE id = @{pk};")

    # a few sign-ins so Audit Logs looks used
    w.emit("")
    w.emit("  -- sign-ins -------------------------------------------------------------")
    for who, at in [("admin", "2026-12-01 09:05:00"), ("priya", "2026-12-21 09:55:00"), ("rahul", "2026-12-21 10:02:00"),
                    ("anjali", "2026-12-21 10:10:00"), ("c_haf", "2026-12-12 09:38:00"), ("c_slt", "2026-12-08 11:01:00")]:
        if who == "admin":
            continue  # the admin exists only after this script creates it; earlier sign-ins are not invented
        w.audit(who, at, "LOGIN_SUCCESS", "AUTHENTICATION", "USER", "@" + who, details="Signed in")
        w.activity(who, at, "LOGIN", "USER", "@" + who, "User logged in")
    w.audit("rahul", "2026-12-21 10:01:00", "LOGIN_FAILED", "AUTHENTICATION", "USER", "@rahul", details="Wrong password", result="FAILED")
    return w


HEADER = """-- =====================================================================================
-- Checklist Management System: DEMO DATA (v5.2, 2026-12-21)
--
-- Adds a ready-made demo on top of your existing database: 1 admin, 1 manager, 6 employees (1 deactivated),
-- 2 clients with portal logins, 4 checklist templates and 4 projects (2 per client) with items in every status,
-- sample documents and versions, reviews, client answers, comments, Project Activity and Audit Logs.
--
-- * It ONLY ADDS rows. It never changes or deletes your own users, projects or anything else.
-- * Safe to run more than once: if the demo is already loaded it does nothing and says so.
-- * Everything is in one transaction: if any line fails, nothing is added.
-- * All logins use the password  {pw}  (see README, "Demo data").
-- * Emails end in .test (a reserved domain), so no alert email can reach a real person.
-- * Names, companies and numbers are made up. No real PAN, GSTIN, Aadhaar or bank number is used.
-- * The sample PDFs it points to are in database/demo_files/. Copy them into your UPLOAD_DIR folder
--   (load_demo_data.sh does both steps for you).
--
-- Remove it again with database/demo_data_remove.sql.
-- Generated by tests/make_demo_data.py. Do not edit by hand.
-- =====================================================================================
USE checklist_mgmt;

DROP PROCEDURE IF EXISTS cms_load_demo;
DELIMITER //
CREATE PROCEDURE cms_load_demo()
main: BEGIN
  DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; RESIGNAL; END;

  IF EXISTS (SELECT 1 FROM users WHERE email IN ({emails}))
     OR EXISTS (SELECT 1 FROM projects WHERE project_code IN ({codes})) THEN
    SELECT 'Demo data is already loaded (or one of its emails or project codes is already used). Nothing was changed.' AS message;
    LEAVE main;
  END IF;

  START TRANSACTION;
"""

FOOTER = """
  COMMIT;
  SELECT 'Demo data loaded: 10 users, 2 clients, 4 projects, 4 templates.' AS message;
END //
DELIMITER ;

CALL cms_load_demo();
DROP PROCEDURE IF EXISTS cms_load_demo;
"""

REMOVE = """-- =====================================================================================
-- Checklist Management System: REMOVE DEMO DATA (v5.2)
--
-- Deletes exactly what database/demo_data.sql added (the 10 demo users, the 4 demo projects
-- PRJ-2026-1001 to 1004, the 4 demo templates) plus anything done inside those demo projects since.
-- Your own users and projects are not touched.
-- If a demo user was used in one of YOUR projects (added to a team, assigned an item, ...), it stops
-- and changes nothing, so no real record loses its history.
-- Run database/demo_data.sql again afterwards to get a fresh demo.
-- The sample PDF files stay in UPLOAD_DIR; they are small and harmless.
-- =====================================================================================
USE checklist_mgmt;

DROP PROCEDURE IF EXISTS cms_remove_demo;
DELIMITER //
CREATE PROCEDURE cms_remove_demo()
main: BEGIN
  DECLARE EXIT HANDLER FOR SQLEXCEPTION BEGIN ROLLBACK; DROP TABLE IF EXISTS cms_demo_ids; RESIGNAL; END;

  -- a scratch list of the demo rows' ids (removed again at the end)
  DROP TABLE IF EXISTS cms_demo_ids;
  CREATE TABLE cms_demo_ids (kind CHAR(1) NOT NULL, id BIGINT NOT NULL, PRIMARY KEY (kind, id));
  INSERT INTO cms_demo_ids SELECT 'u', id FROM users WHERE email IN ({emails});
  INSERT INTO cms_demo_ids SELECT 'p', id FROM projects WHERE project_code IN ({codes})
         AND manager_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  INSERT INTO cms_demo_ids SELECT 't', id FROM checklist_templates WHERE name IN ({templates})
         AND created_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  INSERT INTO cms_demo_ids SELECT 'i', id FROM project_checklist_items WHERE project_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p');
  INSERT INTO cms_demo_ids SELECT 'd', id FROM checklist_documents WHERE project_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p');

  IF NOT EXISTS (SELECT 1 FROM cms_demo_ids WHERE kind IN ('u', 'p')) THEN
    DROP TABLE IF EXISTS cms_demo_ids;
    SELECT 'No demo data found. Nothing was changed.' AS message;
    LEAVE main;
  END IF;

  -- Stop if a demo user or template is used outside the demo projects.
  IF EXISTS (SELECT 1 FROM projects WHERE id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'p')
               AND (manager_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR client_user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')
                    OR created_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR archived_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')))
     OR EXISTS (SELECT 1 FROM project_members WHERE project_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'p')
               AND (user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR added_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')))
     OR EXISTS (SELECT 1 FROM project_checklist_items WHERE project_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'p')
               AND (assigned_to IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR assigned_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR reviewed_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')
                    OR created_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR template_id IN (SELECT id FROM cms_demo_ids WHERE kind = 't')))
     OR EXISTS (SELECT 1 FROM checklist_item_assignees WHERE item_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'i')
               AND (user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR assigned_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')))
     OR EXISTS (SELECT 1 FROM checklist_item_comments WHERE item_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'i') AND user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'))
     OR EXISTS (SELECT 1 FROM checklist_item_reviews WHERE item_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'i') AND reviewer_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'))
     OR EXISTS (SELECT 1 FROM checklist_documents WHERE project_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'p') AND created_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'))
     OR EXISTS (SELECT 1 FROM checklist_document_versions WHERE document_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'd') AND uploaded_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'))
     OR EXISTS (SELECT 1 FROM client_calls WHERE (project_id IS NULL OR project_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'p'))
               AND (client_user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR manager_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR uploaded_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')
                    OR draft_edited_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') OR approved_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')))
     OR EXISTS (SELECT 1 FROM checklist_templates WHERE id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 't') AND created_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'))
     OR EXISTS (SELECT 1 FROM user_status_history WHERE user_id NOT IN (SELECT id FROM cms_demo_ids WHERE kind = 'u') AND performed_by IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')) THEN
    DROP TABLE IF EXISTS cms_demo_ids;
    SELECT 'A demo user or demo template is used in your own projects, users or templates. Nothing was removed.' AS message;
    LEAVE main;
  END IF;

  START TRANSACTION;
  DELETE FROM client_document_feedback WHERE document_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'd');
  DELETE FROM client_document_views WHERE document_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'd');
  DELETE FROM checklist_document_versions WHERE document_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'd');
  DELETE FROM checklist_documents WHERE id IN (SELECT id FROM cms_demo_ids WHERE kind = 'd');
  DELETE FROM checklist_item_assignees WHERE item_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'i');
  DELETE FROM checklist_item_comments WHERE item_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'i');
  DELETE FROM checklist_item_reviews WHERE item_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'i');
  DELETE FROM project_checklist_items WHERE id IN (SELECT id FROM cms_demo_ids WHERE kind = 'i');
  DELETE FROM project_members WHERE project_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p');
  DELETE FROM client_calls WHERE project_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p');
  DELETE FROM activity_logs WHERE (entity_type = 'PROJECT' AND entity_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p'))
                               OR user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')
                               OR (entity_type = 'USER' AND entity_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'));
  DELETE FROM audit_logs WHERE project_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p')
                            OR actor_user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u')
                            OR (record_type = 'USER' AND record_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u'))
                            OR (record_type = 'TEMPLATE' AND record_id IN (SELECT id FROM cms_demo_ids WHERE kind = 't'));
  DELETE FROM projects WHERE id IN (SELECT id FROM cms_demo_ids WHERE kind = 'p');
  DELETE FROM checklist_template_items WHERE template_id IN (SELECT id FROM cms_demo_ids WHERE kind = 't');
  DELETE FROM checklist_template_sections WHERE template_id IN (SELECT id FROM cms_demo_ids WHERE kind = 't');
  DELETE FROM checklist_templates WHERE id IN (SELECT id FROM cms_demo_ids WHERE kind = 't');
  DELETE FROM user_notification_prefs WHERE user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  DELETE FROM password_reset_tokens WHERE user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  DELETE FROM user_status_history WHERE user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  -- id_sequences is left as it is, so the demo Employee IDs are not handed out again
  DELETE FROM employee_id_registry WHERE user_id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  DELETE FROM users WHERE id IN (SELECT id FROM cms_demo_ids WHERE kind = 'u');
  COMMIT;
  DROP TABLE IF EXISTS cms_demo_ids;
  SELECT 'Demo data removed.' AS message;
END //
DELIMITER ;

CALL cms_remove_demo();
DROP PROCEDURE IF EXISTS cms_remove_demo;
"""


def main():
    w = build()
    emails = ", ".join(q(u[2]) for u in USERS)
    codes = ", ".join(q(p["code"]) for p in PROJECTS)
    templates = ", ".join(q(t[1]) for t in TEMPLATES)
    sql = HEADER.format(pw=DEMO_PASSWORD, emails=emails, codes=codes) + "\n".join(w.lines) + "\n" + FOOTER
    with open(OUT_SQL, "w", encoding="utf-8") as f:
        f.write(sql)
    with open(os.path.join(ROOT, "database", "demo_data_remove.sql"), "w", encoding="utf-8") as f:
        f.write(REMOVE.format(emails=emails, codes=codes, templates=templates))
    os.makedirs(OUT_FILES, exist_ok=True)
    for old in os.listdir(OUT_FILES):
        if old.endswith(".pdf") and old not in w.files:
            os.remove(os.path.join(OUT_FILES, old))
    for name, data in w.files.items():
        with open(os.path.join(OUT_FILES, name), "wb") as f:
            f.write(data)
    print(f"wrote {OUT_SQL} ({len(w.lines)} lines) and {len(w.files)} sample PDFs")


if __name__ == "__main__":
    sys.exit(main())
