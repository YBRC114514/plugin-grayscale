/* Turns the site-wide grayscale off and leaves it off, so theme work is not tinted. */
const { login, req } = require('./halo-client.cjs');

const GENERAL_OFF = { enabled: false, renderMode: 'auto', strength: 100, timezone: 'Asia/Shanghai' };
const MANUAL_OFF = { forceOn: false, forceUntil: '' };

async function overview() {
  const out = await req('GET', '/apis/console.api.grayscale.ybrc114514.halo.run/v1alpha1/overview');
  try {
    return JSON.parse(out.text);
  } catch (e) {
    return { raw: out.text.slice(0, 300) };
  }
}

(async () => {
  await login();
  const before = await overview();
  console.log('before -> active:', before.active, 'reason:', before.reason, 'manual:', JSON.stringify(before.manual || null));

  const current = await req('GET', '/api/v1alpha1/configmaps/grayscale-config');
  if (current.status !== 200) {
    throw new Error('cannot read grayscale-config: ' + current.status);
  }
  const map = JSON.parse(current.text);
  map.data = map.data || {};
  map.data.general = JSON.stringify(GENERAL_OFF);
  map.data.manual = JSON.stringify(MANUAL_OFF);

  const saved = await req('PUT', '/api/v1alpha1/configmaps/grayscale-config', map);
  console.log('save ->', saved.status);

  const after = await overview();
  console.log('after  -> active:', after.active, 'reason:', after.reason, 'manual:', JSON.stringify(after.manual || null));
})().catch((e) => {
  console.error('FAILED', e.message);
  process.exit(1);
});
