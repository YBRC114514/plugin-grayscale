/* End to end check of the visitor switch: grey page -> close -> colour page -> restore. */
const { chromium } = require('C:/Users/Administrator/.workbuddy/binaries/node/workspace/node_modules/playwright-core');
const OUT = 'D:/WorkBuddy/Work/2026-11-20-23-03-10/.cache';

(async () => {
  const browser = await chromium.launch({
    executablePath: 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
    args: ['--no-proxy-server'],
  });
  const page = await browser.newPage({ viewport: { width: 1440, height: 900 } });
  const errors = [];
  page.on('pageerror', (e) => errors.push(String(e)));
  page.on('console', (m) => {
    if (m.type() === 'error') errors.push(m.text());
  });

  await page.goto('http://127.0.0.1:8090/', { waitUntil: 'networkidle' });
  await page.waitForTimeout(800);
  const before = await page.evaluate(() => ({
    style: !!document.getElementById('halo-grayscale-style'),
    badge: (document.getElementById('halo-grayscale-badge') || {}).textContent || '',
    toggle: (document.getElementById('halo-grayscale-toggle') || {}).textContent || '',
    gray: getComputedStyle(document.documentElement, '::after').backdropFilter,
  }));
  await page.screenshot({ path: `${OUT}/v11-gray.png` });

  await page.click('#halo-grayscale-toggle');
  await page.waitForTimeout(600);
  const after = await page.evaluate(() => ({
    style: !!document.getElementById('halo-grayscale-style'),
    restore: (document.getElementById('halo-grayscale-restore') || {}).textContent || '',
    cookie: document.cookie,
    gray: getComputedStyle(document.documentElement, '::after').backdropFilter,
  }));
  await page.screenshot({ path: `${OUT}/v11-off.png` });

  await page.reload({ waitUntil: 'networkidle' });
  await page.waitForTimeout(600);
  const reloaded = await page.evaluate(() => ({
    styleTag: !!document.getElementById('halo-grayscale-style'),
    restore: (document.getElementById('halo-grayscale-restore') || {}).textContent || '',
  }));

  if (reloaded.restore) {
    await page.click('#halo-grayscale-restore');
    await page.waitForTimeout(1500);
  }
  const restored = await page.evaluate(() => ({
    style: !!document.getElementById('halo-grayscale-style'),
    badge: (document.getElementById('halo-grayscale-badge') || {}).textContent || '',
    cookie: document.cookie,
  }));

  console.log(JSON.stringify({ before, after, reloaded, restored, errors: errors.slice(0, 5) },
    null, 2));
  await browser.close();
})();
