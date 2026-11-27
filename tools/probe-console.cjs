/* Verifies the Console side: sidebar entry, dashboard page, live server clock. */
const fs = require('fs');
const path = require('path');
const { chromium } = require('C:/Users/Administrator/.workbuddy/binaries/node/workspace/node_modules/playwright-core');

const BASE = 'http://127.0.0.1:8090';
const OUT = 'D:/WorkBuddy/Work/2026-11-20-23-03-10/.cache';
const SESSION = path.join(__dirname, '.session-cookies.json');

(async () => {
  const raw = JSON.parse(fs.readFileSync(SESSION, 'utf8'));
  const cookies = raw.map((pair) => {
    const index = pair.indexOf('=');
    return {
      name: pair.slice(0, index),
      value: decodeURIComponent(pair.slice(index + 1)),
      domain: '127.0.0.1',
      path: '/',
      httpOnly: false,
      secure: false,
    };
  });

  const browser = await chromium.launch({
    executablePath: 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
    args: ['--no-proxy-server'],
  });
  const context = await browser.newContext({ viewport: { width: 1440, height: 900 } });
  await context.addCookies(cookies);
  const page = await context.newPage();
  const errors = [];
  page.on('pageerror', (e) => errors.push(String(e)));
  page.on('console', (m) => {
    if (m.type() === 'error') errors.push(m.text());
  });

  await page.goto(`${BASE}/console/`, { waitUntil: 'networkidle' });
  await page.waitForTimeout(2500);

  const sidebar = await page.evaluate(() => {
    const text = document.body.innerText;
    return {
      hasTool: text.includes('工具'),
      hasEntry: text.includes('灰度模式'),
      title: document.title,
    };
  });
  await page.screenshot({ path: `${OUT}/v11-console-sidebar.png` });

  await page.goto(`${BASE}/console/grayscale`, { waitUntil: 'networkidle' });
  await page.waitForTimeout(2500);

  const first = await page.evaluate(() => {
    const clock = document.querySelector('.hg-clock');
    const values = Array.from(document.querySelectorAll('.hg-value')).slice(0, 6).map((e) => e.textContent);
    return { clock: clock ? clock.textContent : null, values, url: location.href };
  });
  await page.waitForTimeout(2200);
  const second = await page.evaluate(() => {
    const clock = document.querySelector('.hg-clock');
    return clock ? clock.textContent : null;
  });
  await page.screenshot({ path: `${OUT}/v11-console-dashboard.png`, fullPage: true });

  const overview = await page.evaluate(async () => {
    const res = await fetch('/apis/console.api.grayscale.ybrc114514.halo.run/v1alpha1/overview');
    return { status: res.status, body: (await res.text()).slice(0, 200) };
  });

  console.log(JSON.stringify({ sidebar, first, second, clockTicks: first.clock !== second, overview, errors: errors.slice(0, 6) }, null, 2));
  await browser.close();
})();
