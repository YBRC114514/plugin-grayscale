/* Checks that the plugin detail page renders the new settings fields without errors. */
const fs = require('fs');
const path = require('path');
const { chromium } = require('C:/Users/Administrator/.workbuddy/binaries/node/workspace/node_modules/playwright-core');
const { login } = require('./halo-client.cjs');

const BASE = 'http://127.0.0.1:8090';
const SESSION = path.join(__dirname, '.session-cookies.json');
const OUT = 'D:/WorkBuddy/Work/2026-11-20-23-03-10/plugin-grayscale/screenshots';

(async () => {
  await login();
  const raw = JSON.parse(fs.readFileSync(SESSION, 'utf8'));
  const cookies = raw.map((pair) => {
    const index = pair.indexOf('=');
    return { name: pair.slice(0, index), value: decodeURIComponent(pair.slice(index + 1)), domain: '127.0.0.1', path: '/' };
  });

  const browser = await chromium.launch({
    executablePath: 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
    args: ['--no-proxy-server'],
  });
  const context = await browser.newContext({ viewport: { width: 1440, height: 1000 } });
  await context.addCookies(cookies);
  const page = await context.newPage();
  const errors = [];
  page.on('pageerror', (e) => errors.push(String(e)));

  await page.goto(`${BASE}/console/plugins/plugin-grayscale`, { waitUntil: 'networkidle' });
  await page.waitForTimeout(2500);
  // The detail page keeps the setting form behind a tab labelled 设置.
  let clicked = true;
  try {
    await page.getByText('访客自主关闭', { exact: true }).first().click({ timeout: 5000 });
  } catch (e) {
    clicked = false;
  }
  await page.waitForTimeout(2500);

  const found = await page.evaluate(() => {
    const text = document.body.innerText;
    return ['按钮颜色', '按钮文字颜色', '记忆时长（小时）', '显示「关闭黑白」入口'].map((key) => key + '=' + text.includes(key));
  });
  console.log('tab clicked:', clicked, 'fields:', JSON.stringify(found), 'errors:', JSON.stringify(errors.slice(0, 3)));
  await page.screenshot({ path: `${OUT}/v120-settings-visitor.png`, fullPage: true });
  await browser.close();
})().catch((e) => {
  console.error('FAILED', e.message);
  process.exit(1);
});
