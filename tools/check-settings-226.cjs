/* Confirms the plugin settings form renders on the lowest supported Halo (2.26). */
const fs = require('fs');
const { chromium } = require('C:/Users/Administrator/.workbuddy/binaries/node/workspace/node_modules/playwright-core');
const { login } = require('./halo-client.cjs');

const BASE = process.env.HALO_BASE;
const SESSION = require('path').join(__dirname, process.env.HALO_SESSION);

(async () => {
  await login();
  const raw = JSON.parse(fs.readFileSync(SESSION, 'utf8'));
  const cookies = raw.map((p) => { const i = p.indexOf('='); return { name: p.slice(0, i), value: decodeURIComponent(p.slice(i + 1)), domain: '127.0.0.1', path: '/' }; });
  const browser = await chromium.launch({ executablePath: 'C://Program Files\\Google\\Chrome\\Application\\chrome.exe', args: ['--no-proxy-server'] });
  const ctx = await browser.newContext({ viewport: { width: 1440, height: 1000 } });
  await ctx.addCookies(cookies);
  const page = await ctx.newPage();
  const errors = [];
  page.on('pageerror', (e) => errors.push(String(e)));
  await page.goto(BASE + '/console/plugins/plugin-grayscale', { waitUntil: 'domcontentloaded', timeout: 60000 });
  await page.waitForTimeout(6000);
  let clicked = true;
  try {
    await page.getByText('访客自主关闭', { exact: true }).first().click({ timeout: 8000 });
  } catch (e) { clicked = false; }
  await page.waitForTimeout(1500);
  const found = await page.evaluate(() => {
    const text = document.body.innerText;
    return ['按钮颜色', '记忆时长（小时）', '显示「关闭黑白」入口', '自动淡出（秒）'].map((k) => k + '=' + text.includes(k));
  });
  console.log('clicked', clicked, JSON.stringify(found));
  await page.screenshot({ path: 'screenshots/settings-lower.png', fullPage: true });
  console.log('pageerrors', JSON.stringify(errors.slice(0, 2)));
  await browser.close();
})().catch((e) => { console.error('FAILED', e.message); process.exit(1); });
