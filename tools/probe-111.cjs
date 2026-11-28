/* End to end check of 1.1.1: badge fade, visitor button color, dashboard selects. */
const fs = require('fs');
const path = require('path');
const { chromium } = require('C:/Users/Administrator/.workbuddy/binaries/node/workspace/node_modules/playwright-core');
const { login, req } = require('./halo-client.cjs');

const BASE = 'http://127.0.0.1:8090';
const OUT = 'D:/WorkBuddy/Work/2026-11-20-23-03-10/plugin-grayscale/screenshots';
const SESSION = path.join(__dirname, '.session-cookies.json');

async function patchConfig(patch) {
  const res = await req('GET', '/api/v1alpha1/configmaps/grayscale-config');
  const cm = JSON.parse(res.text);
  cm.data = cm.data || {};
  for (const [group, values] of Object.entries(patch)) {
    const current = cm.data[group] ? JSON.parse(cm.data[group]) : {};
    cm.data[group] = JSON.stringify(Object.assign(current, values));
  }
  const out = await req('PUT', '/api/v1alpha1/configmaps/grayscale-config', cm);
  if (out.status >= 300) {
    throw new Error('configmap update failed: ' + out.status + ' ' + out.text.slice(0, 200));
  }
}

(async () => {
  await login();

  await patchConfig({
    general: { enabled: true, renderMode: 'layer', strength: 100 },
    manual: { forceOn: true, forceUntil: '' },
    badge: {
      enabled: true,
      position: 'bottom-right',
      autoHideSeconds: 6,
      text: '今天是{name}，本站已开启默哀模式',
      closable: true,
    },
    visitor: {
      enabled: true,
      position: 'bottom-left',
      showRestore: true,
      buttonColor: '#1e88e5',
      buttonTextColor: '',
    },
  });
  console.log('config patched');

  await new Promise((r) => setTimeout(r, 6000));

  const raw = JSON.parse(fs.readFileSync(SESSION, 'utf8'));
  const cookies = raw.map((pair) => {
    const index = pair.indexOf('=');
    return { name: pair.slice(0, index), value: decodeURIComponent(pair.slice(index + 1)), domain: '127.0.0.1', path: '/' };
  });

  const browser = await chromium.launch({
    executablePath: 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
    args: ['--no-proxy-server'],
  });

  // ---- front page as an anonymous visitor ------------------------------------------------
  const visitorContext = await browser.newContext({ viewport: { width: 1280, height: 800 } });
  const page = await visitorContext.newPage();
  const errors = [];
  page.on('pageerror', (e) => errors.push(String(e)));
  await page.goto(BASE + '/', { waitUntil: 'networkidle' });
  await page.waitForSelector('#halo-grayscale-toggle', { timeout: 8000 });
  await page.waitForSelector('#halo-grayscale-badge', { timeout: 8000 });

  const toggleStyle = await page.evaluate(() => {
    const el = document.getElementById('halo-grayscale-toggle');
    const s = getComputedStyle(el);
    return { background: s.backgroundColor, color: s.color, text: el.textContent };
  });
  console.log('toggle style:', JSON.stringify(toggleStyle));
  await page.screenshot({ path: `${OUT}/v120-badge-toggle.png` });

  const fadeBefore = await page.evaluate(() => {
    const el = document.getElementById('halo-grayscale-badge');
    const s = getComputedStyle(el);
    return { opacity: s.opacity, visibility: s.visibility, animation: s.animationName + ' ' + s.animationDuration };
  });
  await page.waitForTimeout(7000);
  const fadeAfter = await page.evaluate(() => {
    const el = document.getElementById('halo-grayscale-badge');
    if (!el) return { removed: true };
    const s = getComputedStyle(el);
    return { opacity: s.opacity, visibility: s.visibility };
  });
  console.log('badge fade:', JSON.stringify({ fadeBefore, fadeAfter }));

  await page.click('#halo-grayscale-toggle');
  await page.waitForSelector('#halo-grayscale-restore', { timeout: 8000 });
  const restoreStyle = await page.evaluate(() => {
    const el = document.getElementById('halo-grayscale-restore');
    const s = getComputedStyle(el);
    return { background: s.backgroundColor, color: s.color, text: el.textContent };
  });
  console.log('restore style:', JSON.stringify(restoreStyle));
  await page.screenshot({ path: `${OUT}/v120-restore-button.png` });
  await visitorContext.close();

  // ---- console dashboard ----------------------------------------------------------------
  const adminContext = await browser.newContext({ viewport: { width: 1440, height: 1000 } });
  await adminContext.addCookies(cookies);
  const admin = await adminContext.newPage();
  admin.on('pageerror', (e) => errors.push('console: ' + String(e)));
  await admin.goto(`${BASE}/console/grayscale`, { waitUntil: 'networkidle' });
  await admin.waitForSelector('.hg-title', { timeout: 15000 });
  await admin.waitForTimeout(1500);

  const labels = await admin.evaluate(() =>
    Array.from(document.querySelectorAll('.hg-field')).map((el) => el.textContent.trim() + ' = ' + (el.querySelector('select') || {}).value)
  );
  console.log('fields:', JSON.stringify(labels));
  await admin.screenshot({ path: `${OUT}/v120-console-dashboard.png`, fullPage: true });

  // change the render mode through the dropdown and wait for the save round trip
  const before = await admin.evaluate(() => document.querySelectorAll('.hg-field select')[3].value);
  await admin.evaluate(() => {
    const select = document.querySelectorAll('.hg-field select')[3];
    select.value = select.value === 'auto' ? 'layer' : 'auto';
    select.dispatchEvent(new Event('change', { bubbles: true }));
  });
  await admin.waitForTimeout(2500);
  const after = await admin.evaluate(() => ({
    value: document.querySelectorAll('.hg-field select')[3].value,
    saved: (document.querySelector('.hg-saved') || {}).textContent || '',
    error: (document.querySelector('.hg-err') || {}).textContent || '',
  }));
  console.log('render mode switch:', JSON.stringify({ before, after }));
  await admin.screenshot({ path: `${OUT}/v120-console-saved.png`, fullPage: true });

  console.log('page errors:', JSON.stringify(errors.slice(0, 5)));
  await browser.close();

  // ---- restore a neutral configuration --------------------------------------------------
  await patchConfig({
    general: { enabled: true, renderMode: 'auto', strength: 100 },
    manual: { forceOn: false },
    badge: { enabled: false, autoHideSeconds: 8, position: 'bottom-right' },
    visitor: { buttonColor: '', buttonTextColor: '', hours: 24, position: 'bottom-left' },
  });
  console.log('reset done');
})().catch((e) => {
  console.error('FAILED', e.message);
  process.exit(1);
});
