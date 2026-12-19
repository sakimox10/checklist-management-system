// v4 real-browser checks. Needs puppeteer-core and @sparticuz/chromium (npm) in the folder you run it from; test machine only.
// Real-browser checks for v4: popups, inline junk-check errors, page bar, section headings.
const puppeteer = require('puppeteer-core');
const _c = require('@sparticuz/chromium'); const chromium = _c.default || _c;
const BASE = 'http://localhost:8080/checklist-management-system';
const ITEM = process.argv[2] || '4';
const shots = '/home/user/pw/shots';
require('fs').mkdirSync(shots, { recursive: true });
let pass = 0, fail = 0;
function check(name, ok, info) { if (ok) { pass++; console.log('PASS ' + name); } else { fail++; console.log('FAIL ' + name + (info ? '  -> ' + JSON.stringify(info).slice(0, 300) : '')); } }

async function login(page, email, pw) {
  const ck = await page.cookies(BASE); if (ck.length) await page.deleteCookie(...ck);
  await page.goto(BASE + '/login', { waitUntil: 'networkidle0' });
  await page.type('input[name=email]', email);
  await page.type('input[name=password]', pw);
  await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle0' }), page.click('button[type=submit]')]);
}
const visible = (page, sel) => page.$eval(sel, el => !!(el.offsetWidth || el.offsetHeight || el.getClientRects().length) && getComputedStyle(el).visibility !== 'hidden').catch(() => false);

(async () => {
  const args = chromium.args.filter(a => a !== '--single-process');
  const browser = await puppeteer.launch({ args, executablePath: await chromium.executablePath(), headless: true, defaultViewport: { width: 1360, height: 900 } });
  const page = await browser.newPage();
  const errors = [];
  page.on('pageerror', e => errors.push(e.message));

  // ---- Admin: Users menu, View page, deactivate junk check ----
  await login(page, 'admin@checklist.local', 'Admin@123');
  await page.goto(BASE + '/admin/users', { waitUntil: 'networkidle0' });
  await page.click('[data-action-menu-toggle]');
  const items = await page.$$eval('.action-menu.open .action-menu-list [role=menuitem], .action-menu-list.show [role=menuitem]', els => els.map(e => e.textContent.trim()));
  const anyItems = items.length ? items : await page.$$eval('.action-menu-list [role=menuitem]', els => els.slice(0, 3).map(e => e.textContent.trim()));
  check('6: Users three-dot menu shows only View', anyItems.length >= 1 && anyItems.every(t => t === 'View'), anyItems);
  await page.goto(BASE + '/admin/users/5', { waitUntil: 'networkidle0' });
  await page.screenshot({ path: shots + '/user-view.png' });
  await page.click('.topbar-right [data-deactivate]');
  check('6: Deactivate on View page opens the reason popup', await visible(page, '#deactivateModal .modal'));
  await page.type('#deactivateReason', 'alr thanks');
  await page.click('#deactivateForm button[type=submit]');
  await new Promise(r => setTimeout(r, 400));
  const err1 = await page.$eval('#deactivateReasonError', e => e.textContent);
  check('9: popup shows inline error for "alr thanks" and stays open', /at least 15 characters/.test(err1) && page.url().endsWith('/admin/users/5'), err1);
  await page.$eval('#deactivateReason', e => e.value = '');
  await page.type('#deactivateReason', 'dfknfdkgflkgmas;kftorwtjrighjeirghntkegmasr;lpkfgojqhoitgijretog');
  await page.click('#deactivateForm button[type=submit]');
  await new Promise(r => setTimeout(r, 300));
  check('9: keyboard mash refused in the browser', /meaningful/.test(await page.$eval('#deactivateReasonError', e => e.textContent)));
  await page.keyboard.press('Escape');

  // ---- Admin: template reason popup ----
  await page.goto(BASE + '/admin/templates/1', { waitUntil: 'networkidle0' });
  await page.click('.topbar-right [data-reason-open]');
  check('7: Deactivate template opens the reason popup', await visible(page, '#reasonModal .modal'));
  check('7: popup title', (await page.$eval('#reasonModalTitle', e => e.textContent)) === 'Deactivate this template?');
  await page.type('#reasonText', 'test test test test');
  await page.click('#reasonForm button[type=submit]');
  await new Promise(r => setTimeout(r, 300));
  const terr = await page.$eval('#reasonForm .field-error', e => e.textContent);
  check('7+9: junk template reason shows inline error', /meaningful/.test(terr), terr);
  await page.screenshot({ path: shots + '/template-reason.png' });
  await page.$eval('#reasonText', e => e.value = '');
  await page.type('#reasonText', 'Replaced by the new onboarding template.');
  await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle0' }), page.click('#reasonForm button[type=submit]')]);
  const tnote = await page.$eval('[data-template-reason]', e => e.textContent).catch(() => '');
  check('7: template page shows the reason after deactivating', /Replaced by the new onboarding template\./.test(tnote), tnote);
  await page.screenshot({ path: shots + '/template-deactivated.png' });

  // ---- Audit logs page bar + Go to page ----
  await page.goto(BASE + '/audit-logs', { waitUntil: 'networkidle0' });
  const navText = await page.$eval('.pagination', e => e.textContent.replace(/\s+/g, ' ').trim());
  check('4: page bar shows First Previous 1 2 3 … last Next Last', /^First\s*Previous 1 2 3 … \d+ Next Last$/.test(navText), navText);
  await page.type('.pager-go input', '3');
  await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle0' }), page.keyboard.press('Enter')]);
  check('4: Go to page 3 + Enter opens page 3', /page=3/.test(page.url()) && (await page.$eval('.pagination .current', e => e.textContent)) === '3', page.url());
  await page.type('.pager-go input', '999');
  await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle0' }), page.keyboard.press('Enter')]);
  const lastNo = await page.$eval('.pagination .current', e => e.textContent);
  check('4: Go to page 999 lands on the last page', +lastNo > 3, lastNo);
  await page.screenshot({ path: shots + '/audit-pager.png' });
  const auditTime = await page.$eval('tbody tr td', e => e.textContent.trim());
  check('2: audit time reads like "19 Dec, 6:45 PM"', /^\d{1,2} [A-Z][a-z]{2}, \d{1,2}:\d{2} [AP]M$/.test(auditTime), auditTime);

  // ---- Manager: archive popup ----
  await login(page, 'manager@checklist.local', 'Manager@123');
  await page.goto(BASE + '/manager/projects/1', { waitUntil: 'networkidle0' });
  await page.click('[data-archive-open]');
  check('8: Archive opens the reason popup', await visible(page, '#archiveModal .modal'));
  check('8: comment box hidden until Other', !(await visible(page, '#archiveComment')));
  await page.click('#archiveForm button[type=submit]');
  await new Promise(r => setTimeout(r, 300));
  check('8: no reason: inline error, not sent', /Choose a reason/.test(await page.$eval('#archiveReasonError', e => e.textContent)) && /\/manager\/projects\/1/.test(page.url()));
  await page.select('#archiveReason', 'OTHER');
  check('8: Other shows the comment box', await visible(page, '#archiveComment'));
  await page.type('#archiveComment', 'alr thanks');
  await page.click('#archiveForm button[type=submit]');
  await new Promise(r => setTimeout(r, 300));
  const aerr = await page.$eval('[data-archive-other] .field-error', e => e.textContent);
  check('8+9: junk Other comment shows inline error', /15 characters/.test(aerr), aerr);
  await page.screenshot({ path: shots + '/archive-popup.png' });
  await page.keyboard.press('Escape');

  // ---- Manager: review comment junk check only for Request changes ----
  await page.goto(BASE + '/checklist/items/' + ITEM, { waitUntil: 'networkidle0' });
  const startBtn = await page.$('form[action$="/start-review"] button');
  if (startBtn) { await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle0' }), startBtn.click()]); }
  await page.type('#revComment', 'alr thanks');
  await page.click('button[name=decision][value=CHANGES_REQUESTED]');
  await new Promise(r => setTimeout(r, 300));
  const rerr = await page.$eval('#revComment + .field-error, #revComment ~ .field-error', e => e.textContent).catch(() => '');
  check('9: Request changes with "alr thanks" shows inline error', /15 characters/.test(rerr) && page.url().includes('/checklist/items/' + ITEM), rerr);
  await page.$eval('#revComment', e => e.value = '');
  await page.type('#revComment', 'Please add the signed copy of the minutes.');
  await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle0' }), page.click('button[name=decision][value=CHANGES_REQUESTED]')]);

  // ---- Employee: resubmit blocked, sections once ----
  await login(page, 'employee@checklist.local', 'Employee@123');
  await page.goto(BASE + '/checklist/items/' + ITEM, { waitUntil: 'networkidle0' });
  const disabled = await page.$eval('form[action$="/submit"] button[type=submit]', b => b.disabled).catch(() => null);
  const note = await page.$eval('[data-needs-new-version]', e => e.textContent).catch(() => '');
  check('10: Submit greyed out with "Upload a new version before resubmitting."', disabled === true && /Upload a new version before resubmitting\./.test(note), { disabled, note });
  await page.screenshot({ path: shots + '/resubmit-blocked.png' });
  await page.goto(BASE + '/employee/projects/1', { waitUntil: 'networkidle0' });
  const heads = await page.$$eval('tr.group-row th', els => els.map(e => e.textContent.trim()));
  const uniq = new Set(heads);
  check('11: each section heading shows once', heads.length > 0 && heads.length === uniq.size, heads);
  await page.screenshot({ path: shots + '/employee-sections.png', fullPage: true });
  // sort Name Z–A: headings still once, rows stay under their own section
  await page.click('[data-lt-open="sort"]');
  await page.click('[data-lt-sort="name_desc"]');
  await new Promise(r => setTimeout(r, 300));
  const order = await page.$$eval('#projectItems tbody tr, .table-wrap tbody tr', trs => trs.filter(t => !t.classList.contains('lt-hide')).map(t => t.classList.contains('group-row') ? 'H:' + t.textContent.trim() : 'R:' + (t.getAttribute('data-lt-group') || '')));
  let ok = true, cur = null; const seen = new Set();
  for (const o of order) { if (o.startsWith('H:')) { cur = o.slice(2); if (seen.has(cur)) ok = false; seen.add(cur); } else if (o.startsWith('R:') && o.length > 2 && o.slice(2) !== cur) ok = false; }
  check('11: after sorting, headings still once and rows under their section', ok && seen.size > 0, order.slice(0, 12));
  check('no script errors on any page', errors.length === 0, errors);
  await browser.close();
  console.log(`\n${pass} of ${pass + fail} browser checks passed`);
  process.exit(fail ? 1 : 0);
})().catch(e => { console.error(e); process.exit(2); });
