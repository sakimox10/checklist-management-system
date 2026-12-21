// v5.2 real-browser checks of the demo data (test machine only). Needs puppeteer-core and @sparticuz/chromium (npm)
// in the folder you run it from. Load the demo first (database/demo_data.sql + demo_files in UPLOAD_DIR).
// Opens the main pages as each demo role, fails on any script error, and saves screenshots for a look.
// Usage: node browser_v5_2.js <projectId PRJ-2026-1001> <projectId PRJ-2026-1003>
const puppeteer = require('puppeteer-core');
const _c = require('@sparticuz/chromium'); const chromium = _c.default || _c;
const BASE = 'http://localhost:8080/checklist-management-system';
const [P1, P3] = process.argv.slice(2);
const shots = '/home/user/pw/shots-v52';
require('fs').mkdirSync(shots, { recursive: true });
let pass = 0, fail = 0;
function check(name, ok, info) { if (ok) { pass++; console.log('PASS ' + name); } else { fail++; console.log('FAIL ' + name + (info !== undefined ? '  -> ' + JSON.stringify(info).slice(0, 300) : '')); } }
async function login(page, email) {
  const ck = await page.cookies(BASE); if (ck.length) await page.deleteCookie(...ck);
  await page.goto(BASE + '/login', { waitUntil: 'networkidle0' });
  await page.type('input[name=email]', email);
  await page.type('input[name=password]', 'Demo@2026');
  await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle0' }), page.click('button[type=submit]')]);
}
async function open(page, path, shot, mustHave) {
  const r = await page.goto(BASE + path, { waitUntil: 'networkidle0' });
  if (path.includes('#')) await new Promise(res => setTimeout(res, 300));
  await page.screenshot({ path: shots + '/' + shot + '.png', fullPage: true });
  const t = await page.evaluate(() => document.body.textContent.replace(/\s+/g, ' '));
  const missing = mustHave.filter(m => !t.includes(m));
  check(shot + ': opens and shows ' + mustHave.join(' / '), r.status() === 200 && missing.length === 0, { status: r.status(), missing });
  return t;
}

(async () => {
  const args = chromium.args.filter(a => a !== '--single-process');
  const browser = await puppeteer.launch({ args, executablePath: await chromium.executablePath(), headless: true, defaultViewport: { width: 1360, height: 900 } });
  const page = await browser.newPage();
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));

  await login(page, 'priya.sharma@compliancegroup.test');
  await open(page, '/manager/dashboard', 'manager-dashboard', ['Priya Sharma']);
  await open(page, '/manager/projects', 'manager-projects', ['GST Annual Return FY 2025-26', 'Sri Lakshmi Textiles Pvt Ltd', 'Hyderabad Agro Foods']);
  const t1 = await open(page, '/manager/projects/' + P1 + '#checklist', 'project-gstr9', ['Reconcile GSTR-2B with the purchase register', 'Changes Requested', 'Under Review']);
  const red = await page.$$eval('td.text-danger', tds => tds.map(td => td.textContent.trim()));
  check('overdue item shows its date in red', red.includes('18 Dec 2026'), red);
  await open(page, '/manager/projects/' + P3 + '#checklist', 'project-medchal', ['latest electricity bill', 'Not Applicable']);
  await open(page, '/reviews', 'review-queue', ['Collect vendor payment details for the quarter', 'March 2026 GSTR-1 is missing']);
  await open(page, '/audit-logs', 'audit-logs', ['Priya Sharma']);

  await login(page, 'kiran.kumar@compliancegroup.test');
  await open(page, '/admin/users', 'admin-users', ['Rahul Reddy', 'Harish Babu', 'Mohammed Imran']);
  await open(page, '/admin/templates', 'admin-templates', ['Quarterly TDS Return (24Q and 26Q)']);

  await login(page, 'rahul.reddy@compliancegroup.test');
  await open(page, '/employee/home', 'employee-home', ['Reconcile GSTR-2B with the purchase register']);

  await login(page, 'lakshmi.prasad@srilakshmitextiles.test');
  await open(page, '/client/projects/' + P1, 'client-gstr9', ['GSTR-1 and GSTR-3B filed returns FY 2025-26']);

  await login(page, 'imran@hyderabadagrofoods.test');
  await open(page, '/client/projects/' + P3, 'client-medchal', ['REG-14 amendment ARN acknowledgement']);

  check('no script errors on any page', errors.length === 0, errors);
  await browser.close();
  console.log(pass + ' of ' + (pass + fail) + ' browser checks passed');
  process.exit(fail ? 1 : 0);
})();
