/* Verifies the /settings endpoint of the console API and the effects it has on the front page. */
const { login, req } = require('./halo-client.cjs');

const OVERVIEW = '/apis/console.api.grayscale.ybrc114514.halo.run/v1alpha1/overview';
const SETTINGS = '/apis/console.api.grayscale.ybrc114514.halo.run/v1alpha1/settings';

function show(label, out) {
  const body = out.text.length > 400 ? out.text.slice(0, 400) + '…' : out.text;
  console.log(`${label} -> ${out.status} ${body}`);
}

(async () => {
  await login();

  let out = await req('GET', OVERVIEW);
  const before = JSON.parse(out.text);
  console.log('before:', JSON.stringify({
    enabled: before.enabled,
    renderMode: before.renderMode,
    strength: before.strength,
    badge: before.badge,
    visitor: before.visitor,
  }));

  // 1. unknown keys must be rejected instead of silently ignored
  show('reject unknown key', await req('PUT', SETTINGS, { 'general.unknown': 1 }));
  // 2. out of range values too
  show('reject bad strength', await req('PUT', SETTINGS, { 'general.strength': 500 }));
  // 3. writes that the dashboard offers
  out = await req('PUT', SETTINGS, {
    'general.enabled': true,
    'general.renderMode': 'layer',
    'general.strength': 80,
    'manual.forceOn': true,
    'badge.enabled': true,
    'badge.position': 'bottom-left',
    'badge.autoHideSeconds': 5,
    'visitor.enabled': true,
    'visitor.hours': 12,
    'exclusion.keepMode': 'css',
  });
  const after = out.status === 200 ? JSON.parse(out.text) : {};
  console.log('save ->', out.status, JSON.stringify({
    enabled: after.enabled,
    active: after.active,
    reason: after.reasonCode,
    strength: after.strength,
    renderMode: after.renderMode,
    badge: after.badge,
    visitor: after.visitor,
  }));

  // 4. persisted?
  out = await req('GET', OVERVIEW);
  const reloaded = JSON.parse(out.text);
  console.log('reload ->', JSON.stringify({
    strength: reloaded.strength,
    renderMode: reloaded.renderMode,
    badgeAutoHide: reloaded.badge.autoHideSeconds,
    visitorHours: reloaded.visitor.hours,
  }));

  // 5. front page must carry the fade animation and the forced gray
  const page = await fetch('http://127.0.0.1:8090/');
  const html = await page.text();
  console.log('front page:', page.status, JSON.stringify({
    overlay: html.includes('backdrop-filter:grayscale(80%)'),
    fade: html.includes('halo-grayscale-badge-fade 5s'),
    buttonColorConfig: /"bg":"[^"]+"/.test(html),
  }));

  // 6. restore everything the test touched
  await req('PUT', SETTINGS, {
    'general.renderMode': 'auto',
    'general.strength': 100,
    'manual.forceOn': false,
    'badge.enabled': false,
    'badge.position': 'bottom-right',
    'badge.autoHideSeconds': 8,
    'visitor.hours': 24,
  });
  console.log('reset done');
})().catch((e) => {
  console.error('FAILED', e.message);
  process.exit(1);
});
