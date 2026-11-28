/* Checks that the Console dashboard reflows with the viewport instead of a fixed width. */
const fs = require('fs');
const { chromium } = require('C:/Users/Administrator/.workbuddy/binaries/node/workspace/node_modules/playwright-core');
const { login } = require('./halo-client.cjs');

const BASE = 'http://127.0.0.1:8090';
const SIZES = [
  { w: 1600, h: 950, tag: '1600' },
  { w: 1280, h: 900, tag: '1280' },
  { w: 1024, h: 900, tag: '1024' },
  { w: 820, h: 900, tag: '820' },
  { w: 480, h: 950, tag: '480' },
];

(async () => {
  await login();
  const raw = JSON.parse(fs.readFileSync('tools/.session-cookies.json', 'utf8'));
  const cookies = raw.map((p) => {
    const i = p.indexOf('=');
    return { name: p.slice(0, i), value: decodeURIComponent(p.slice(i + 1)), domain: '127.0.0.1', path: '/' };
  });
  const browser = await chromium.launch({
    executablePath: 'C://Program Files\\Google\\Chrome\\Application\\chrome.exe',
    args: ['--no-proxy-server'],
  });
  const ctx = await browser.newContext({ viewport: SIZES[0] && { width: 1600, height: 950 } });
  await ctx.addCookies(cookies);
  const page = await ctx.newPage();
  const errors = [];
  page.on('pageerror', (e) => errors.push(String(e)));

  for (const size of SIZES) {
    await page.setViewportSize({ width: size.w, height: size.h });
    await page.goto(BASE + '/console/grayscale', { waitUntil: 'networkidle' });
    await page.waitForSelector('.hg-grid .hg-card', { timeout: 20000 });
    await page.waitForTimeout(600);
    const metrics = await page.evaluate(() => {
      const pageEl = document.querySelector('.hg-page');
      const grid = document.querySelector('.hg-grid');
      const cards = Array.from(document.querySelectorAll('.hg-grid .hg-card'));
      const tops = cards.map((c) => Math.round(c.getBoundingClientRect().top));
      const cols = tops.filter((t) => t === tops[0]).length;
      const cols2 = document.querySelectorAll('.hg-cols')[0];
      const colCards = cols2 ? Array.from(cols2.children).map((c) => Math.round(c.getBoundingClientRect().top)) : [];
      const clock = document.querySelector('.hg-clock');
      return {
        pageWidth: Math.round(pageEl.getBoundingClientRect().width),
        gridWidth: Math.round(grid.getBoundingClientRect().width),
        statColumns: cols,
        statCardWidth: Math.round(cards[0].getBoundingClientRect().width),
        colsColumns: colCards.length ? colCards.filter((t) => t === colCards[0]).length : 0,
        clockFont: clock ? getComputedStyle(clock).fontSize : '-',
        overflowX: document.documentElement.scrollWidth - document.documentElement.clientWidth,
      };
    });
    console.log(size.tag, JSON.stringify(metrics));
    await page.screenshot({ path: 'screenshots/v120-responsive-' + size.tag + '.png', fullPage: true });
  }
  console.log('pageerrors:', JSON.stringify(errors.slice(0, 3)));
  await browser.close();
})().catch((e) => {
  console.error('FAILED', e.message);
  process.exit(1);
});
