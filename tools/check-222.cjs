/* Verifies the Console extension on the Halo 2.22.0 lower-bound instance. */
const fs = require('fs');
const { chromium } = require('C:/Users/Administrator/.workbuddy/binaries/node/workspace/node_modules/playwright-core');
const { login } = require('./halo-client.cjs');

const BASE = process.env.HALO_BASE || 'http://127.0.0.1:8092';
const SESSION = require('path').join(__dirname, process.env.HALO_SESSION || '.session-222.json');

(async () => {
  await login();
  const raw = JSON.parse(fs.readFileSync(SESSION, 'utf8'));
  const cookies = raw.map((p) => {
    const i = p.indexOf('=');
    return { name: p.slice(0, i), value: decodeURIComponent(p.slice(i + 1)), domain: '127.0.0.1', path: '/' };
  });
  const browser = await chromium.launch({
    executablePath: 'C://Program Files\\Google\\Chrome\\Application\\chrome.exe',
    args: ['--no-proxy-server'],
  });
  const ctx = await browser.newContext({ viewport: { width: 1440, height: 1000 } });
  await ctx.addCookies(cookies);
  const page = await ctx.newPage();
  const errors = [];
  page.on('pageerror', (e) => errors.push(String(e)));

  await page.goto(BASE + '/console/grayscale', { waitUntil: 'networkidle' });
  await page.waitForSelector('.hg-grid .hg-card', { timeout: 25000 });
  await page.waitForTimeout(1500);
  const panel = await page.evaluate(() => ({
    title: (document.querySelector('.hg-title') || {}).textContent,
    clock: (document.querySelector('.hg-clock') || {}).textContent,
    selects: document.querySelectorAll('.hg-select').length,
    statCards: document.querySelectorAll('.hg-grid .hg-card').length,
  }));
  console.log('console panel:', JSON.stringify(panel));
  await page.screenshot({ path: 'screenshots/console-dashboard-222.png' });

  // Plugin settings page: the visitor group must render on 2.22 (array component exists there).
  await page.goto(BASE + '/console/plugins/plugin-grayscale', { waitUntil: 'networkidle' });
  await page.waitForTimeout(2500);
  let tab = true;
  try {
    await page.getByText('访客自主关闭', { exact: true }).first().click({ timeout: 6000 });
  } catch (e) {
    tab = false;
  }
  await page.waitForTimeout(1200);
  const settings = await page.evaluate(() => {
    const text = document.body.innerText;
    return ['按钮颜色', '记忆时长（小时）', '显示「关闭黑白」入口', '自动淡出（秒）'].map((k) => k + '=' + text.includes(k));
  });
  console.log('settings tab clicked:', tab, JSON.stringify(settings));
  await page.screenshot({ path: 'screenshots/settings-222.png', fullPage: true });
  console.log('pageerrors:', JSON.stringify(errors.slice(0, 3)));
  await browser.close();
})().catch((e) => {
  console.error('FAILED', e.message);
  process.exit(1);
});
