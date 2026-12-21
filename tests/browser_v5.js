// v5 real-browser checks (test machine only). Needs puppeteer-core and @sparticuz/chromium (npm) in the folder you run it from.
// Settings switches, Upload call popup, transcript time buttons, Approve popup, team picker on the new-project form.
// Usage: node browser_v5.js <callIdWithDraftReady>
const puppeteer = require('puppeteer-core');
const _c = require('@sparticuz/chromium'); const chromium = _c.default || _c;
const BASE = 'http://localhost:8080/checklist-management-system';
const CALL = process.argv[2];
const shots = '/home/user/pw/shots';
require('fs').mkdirSync(shots, { recursive: true });
let pass = 0, fail = 0;
function check(name, ok, info) { if (ok) { pass++; console.log('PASS ' + name); } else { fail++; console.log('FAIL ' + name + (info !== undefined ? '  -> ' + JSON.stringify(info).slice(0, 300) : '')); } }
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

  // ---- Client: Settings switches ----
  await login(page, 'client@checklist.local', 'Client@123');
  await page.goto(BASE + '/settings', { waitUntil: 'networkidle0' });
  await page.screenshot({ path: shots + '/settings-client.png', fullPage: true });
  check('client sees Settings in the menu', (await page.$$eval('.nav-link', a => a.map(x => x.textContent.trim()))).includes('Settings'));
  const before = await page.$eval('input[value=DOCUMENT_SHARED]', i => i.checked);
  await page.click('label.switch-row:has(input[value=DOCUMENT_SHARED])');
  const after = await page.$eval('input[value=DOCUMENT_SHARED]', i => i.checked);
  check('clicking a switch row turns it off', before === true && after === false, [before, after]);
  await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle0' }), page.click('#alerts button[type=submit]')]);
  check('switch saved', (await page.$eval('input[value=DOCUMENT_SHARED]', i => i.checked)) === false && (await page.content()).includes('Email alert settings saved'));
  await page.click('label.switch-row:has(input[value=DOCUMENT_SHARED])');
  await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle0' }), page.click('#alerts button[type=submit]')]);
  await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle0' }), page.click('#password button[type=submit]')]).catch(() => {});
  check('empty password form is stopped in the page', page.url().endsWith('/settings') || page.url().includes('/settings#'), page.url());
  const sw = await page.$eval('.switch', el => { const r = el.getBoundingClientRect(); return [r.width, r.height]; });
  check('switch has its size', sw[0] === 42 && sw[1] === 24, sw);

  // ---- Manager: Client calls list and Upload popup ----
  await login(page, 'manager@checklist.local', 'Manager@123');
  await page.goto(BASE + '/calls', { waitUntil: 'networkidle0' });
  check('Upload popup hidden at first', !(await visible(page, '#callUploadModal .modal')));
  await page.click('[data-modal-open=callUploadModal]');
  check('Upload call opens the popup', await visible(page, '#callUploadModal .modal'));
  await page.screenshot({ path: shots + '/calls-upload.png' });
  await page.keyboard.press('Escape');
  check('Escape closes it', !(await visible(page, '#callUploadModal .modal')));

  // ---- Manager: a call with a draft ready ----
  await page.goto(BASE + '/calls/' + CALL, { waitUntil: 'networkidle0' });
  await page.screenshot({ path: shots + '/call-view.png', fullPage: true });
  const rows = await page.$$('#transcriptList li');
  check('transcript rows shown', rows.length === 6, rows.length);
  await page.click('#transcriptList li:nth-child(4) .time-link');
  await new Promise(r => setTimeout(r, 300));
  check('clicking a time marks that line', await page.$eval('#transcriptList li:nth-child(4)', li => li.classList.contains('is-target')));
  const cols = await page.$$eval('.call-grid > section', s => s.map(x => Math.round(x.getBoundingClientRect().left)));
  check('transcript left, draft right', cols.length === 2 && cols[0] < cols[1], cols);
  await page.$eval('#d_requirements', t => { t.value = t.value + '\nSend the engagement letter [00:30]'; });
  await page.click('[data-call-approve]');
  check('Approve opens a confirm popup', await visible(page, '#approveModal .modal'));
  await page.click('[data-modal-close=approveModal]');
  check('Cancel closes it without approving', !(await visible(page, '#approveModal .modal')) && page.url().endsWith('/calls/' + CALL));
  await page.click('[data-call-approve]');
  await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle0' }), page.click('#approveConfirm')]);
  const html = await page.content();
  check('approve keeps the text typed on screen', html.includes('Send the engagement letter') && html.includes('Approved'), page.url());
  check('read view has time buttons', (await page.$$('.draft-read .time-link')).length > 0);
  await page.screenshot({ path: shots + '/call-approved.png', fullPage: true });

  // ---- Create project from the call: team picker ----
  await Promise.all([page.waitForNavigation({ waitUntil: 'networkidle0' }), page.click('a[href*="fromCall="]')]);
  check('project form filled in from the call', (await page.$eval('#projectName', i => i.value)).length > 0);
  await page.screenshot({ path: shots + '/project-from-call.png', fullPage: true });
  check('team count starts empty', (await page.$eval('#formTeamCount', e => e.textContent)) === 'No one selected');
  await page.click('#formTeamPicker li:nth-child(1) label');
  await page.click('#formTeamPicker li:nth-child(2) label');
  check('ticking two people counts 2', (await page.$eval('#formTeamCount', e => e.textContent)) === '2 selected');
  await page.type('#formTeamSearch', 'maya');
  const shown = await page.$$eval('#formTeamPicker .picker-list li', l => l.filter(x => x.style.display !== 'none').length);
  check('search narrows the list', shown === 1, shown);

  check('no script errors on any page', errors.length === 0, errors);
  console.log(`\n${pass} of ${pass + fail} browser checks passed`);
  await browser.close();
  process.exit(fail ? 1 : 0);
})().catch(e => { console.error(e); process.exit(2); });
