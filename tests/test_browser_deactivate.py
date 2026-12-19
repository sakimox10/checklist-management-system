"""Real-browser check (headless Chromium via Playwright) of the Deactivate flow, plus cache-busted asset links.
Run after tests/reset_test_db.sh and tests/deploy.sh. Needs: pip install playwright && python3 -m playwright install chromium"""
import subprocess, sys
from playwright.sync_api import sync_playwright

BASE = "http://localhost:8080/checklist-management-system"
results = []
def check(name, cond, info=""):
    results.append((name, bool(cond)))
    print(("PASS " if cond else "FAIL ") + name + ("" if cond else "  -> " + str(info)[:300]))
def sql(q):
    return subprocess.run(["sudo", "mysql", "-N", "-B", "checklist_mgmt", "-e", q], capture_output=True, text=True).stdout.strip()

with sync_playwright() as p:
    b = p.chromium.launch()
    page = b.new_page()
    errors = []
    page.on("pageerror", lambda e: errors.append(str(e)))
    page.goto(BASE + "/login")
    page.fill("#email", "admin@checklist.local")
    page.fill("#password", "Admin@123")
    page.click("button[type=submit]")
    page.wait_for_url("**/admin/dashboard")
    check("admin signs in in the browser", True)
    page.goto(BASE + "/admin/users")
    css = page.get_attribute("link[rel=stylesheet][href*='app.css']", "href")
    js = page.get_attribute("script[src*='app.js']", "src")
    check("app.css and app.js links carry a version", "?v=" in (css or "") and "?v=" in (js or ""), (css, js))
    row = page.locator("tr", has_text="maya.lin@checklist.local")
    row.locator("[data-action-menu-toggle]").click()
    menu_item = row.locator("[data-deactivate]")
    check("three-dot menu opens and shows Deactivate", menu_item.is_visible())
    menu_item.click()
    modal = page.locator("#deactivateModal")
    check("deactivation modal opens with the user's name", modal.is_visible() and "Maya" in page.inner_text("#deactivateUserName"))
    page.click("#deactivateForm button[type=submit]")
    check("empty reason blocked with a message", "enter a reason" in page.inner_text("#deactivateReasonError") and modal.is_visible())
    page.fill("#deactivateReason", "testing")
    page.click("#deactivateForm button[type=submit]")
    check("weak reason blocked", page.inner_text("#deactivateReasonError") != "" and sql("select is_active from users where id=5") == "1")
    page.click("[data-deactivate-close]")
    check("Cancel closes the modal", not modal.is_visible())
    row.locator("[data-action-menu-toggle]").click()
    row.locator("[data-deactivate]").click()
    page.fill("#deactivateReason", "Contract ended on 17 December and access is no longer needed.")
    with page.expect_navigation():
        page.click("#deactivateForm button[type=submit]")
    check("valid reason deactivates the user (CSRF token accepted)", sql("select is_active from users where id=5") == "0")
    check("success message shown", "deactivated" in page.inner_text("body").lower())
    check("reason kept in status history", sql("select count(*) from user_status_history where user_id=5 and reason like 'Contract ended%'") == "1")
    check("no JavaScript errors", not errors, errors)
    b.close()

passed = sum(1 for _, ok in results if ok)
print("\n%d of %d checks passed" % (passed, len(results)))
sys.exit(0 if passed == len(results) else 1)
