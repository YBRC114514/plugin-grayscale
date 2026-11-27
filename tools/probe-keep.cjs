/* Diagnoses the "keep color" clones in a real browser. */
const { chromium } = require('C:/Users/Administrator/.workbuddy/binaries/node/workspace/node_modules/playwright-core');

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
  await page.waitForTimeout(1200);

  const report = await page.evaluate(() => {
    const clones = Array.from(document.querySelectorAll('body > span.brand-mark'));
    const originals = Array.from(document.querySelectorAll('.site-header .brand-mark'));
    const describe = (el) => {
      const cs = getComputedStyle(el);
      const r = el.getBoundingClientRect();
      return {
        rect: [Math.round(r.x), Math.round(r.y), Math.round(r.width), Math.round(r.height)],
        zIndex: cs.zIndex,
        position: cs.position,
        display: cs.display,
        visibility: cs.visibility,
        opacity: cs.opacity,
        transform: cs.transform,
        background: cs.backgroundImage.slice(0, 50),
        parent: el.parentElement ? el.parentElement.tagName : null,
      };
    };
    const layer = document.querySelector('html');
    const afterStyle = layer ? getComputedStyle(layer, '::after') : null;
    return {
      cloneCount: clones.length,
      clones: clones.map(describe),
      originals: originals.map(describe),
      layer: afterStyle ? {
        content: afterStyle.content,
        zIndex: afterStyle.zIndex,
        backdrop: afterStyle.backdropFilter,
      } : null,
      bodyCreateStackingContext: (() => {
        const cs = getComputedStyle(document.body);
        return {
          isolation: cs.isolation,
          transform: cs.transform,
          filter: cs.filter,
          zIndex: cs.zIndex,
          position: cs.position,
          contain: cs.contain,
          willChange: cs.willChange,
        };
      })(),
    };
  });
  console.log(JSON.stringify(report, null, 2));
  console.log('errors', errors.slice(0, 5));
  await page.screenshot({ path: 'D:/WorkBuddy/Work/2026-11-20-23-03-10/.cache/pw-precise.png' });
  await browser.close();
})();
