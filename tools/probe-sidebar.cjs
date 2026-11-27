/* Clicks the sidebar entry and reports the menu group plus the resulting page. */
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
  await page.goto(`${BASE}/console/`, { waitUntil: 'networkidle' });
  await page.waitForTimeout(2500);

  const group = await page.evaluate(() => {
    const span = Array.from(document.querySelectorAll('span.menu-title')).find((el) =>
      (el.textContent || '').trim() === '灰度模式');
    if (!span) return null;
    const ul = span.closest('ul');
    let node = ul ? ul.previousElementSibling : null;
    let label = node ? node.textContent.trim() : '';
    while (node && !label) {
      node = node.previousElementSibling;
      label = node ? node.textContent.trim() : '';
    }
    return { label, ulClasses: ul ? ul.className : '' };
  });

  await page.evaluate(() => {
    const span = Array.from(document.querySelectorAll('span.menu-title')).find((el) =>
      (el.textContent || '').trim() === '灰度模式');
    span.closest('li').click();
  });
  await page.waitForTimeout(2500);

  const after = await page.evaluate(() => ({
    url: location.href,
    heading: (document.querySelector('.hg-title') || {}).textContent,
    clock: (document.querySelector('.hg-clock') || {}).textContent,
  }));

  const aside = await page.$('aside');
  if (aside) {
    await aside.screenshot({ path: `${OUT}/v11-sidebar.png` }).catch(() => {});
  }
  await page.screenshot({ path: `${OUT}/v11-console-page.png` });

  console.log(JSON.stringify({ group, after, errors: errors.slice(0, 5) }, null, 2));
  await browser.close();
})();
