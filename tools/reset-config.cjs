/* Restores the grayscale ConfigMap to the shipped defaults after a test run. */
const { login, req } = require('./halo-client.cjs');

const DEFAULTS = {
  general: { enabled: true, renderMode: 'auto', strength: 100, timezone: 'Asia/Shanghai' },
  schedule: { windows: [] },
  memorial: { presets: ['nanking-massacre'], custom: [] },
  exclusion: { paths: '', keepSelectors: '', keepMode: 'css', bypassQuery: 'grayscale' },
  manual: { forceOn: false, forceUntil: '' },
  badge: {
    enabled: false,
    text: '今天是{name}，本站已开启默哀模式',
    otherText: '本站已开启默哀模式',
    position: 'bottom-right',
    closable: true,
  },
  visitor: {
    enabled: true,
    position: 'bottom-left',
    label: '关闭黑白',
    restoreLabel: '恢复黑白',
    hours: 24,
    showRestore: true,
  },
};

(async () => {
  await login();
  const current = await req('GET', '/api/v1alpha1/configmaps/grayscale-config');
  const map = JSON.parse(current.text);
  for (const [group, value] of Object.entries(DEFAULTS)) {
    map.data[group] = JSON.stringify(value);
  }
  const out = await req('PUT', '/api/v1alpha1/configmaps/grayscale-config', map);
  console.log('reset ->', out.status);
})().catch((e) => {
  console.error('FAILED', e.message);
  process.exit(1);
});
