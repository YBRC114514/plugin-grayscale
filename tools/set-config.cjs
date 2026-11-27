/* Updates the grayscale ConfigMap groups so the theme behaviour can be verified end to end. */
const { login, req } = require('./halo-client.cjs');

const PATCH = {
  general: { enabled: true, renderMode: 'auto', strength: 100, timezone: 'Asia/Shanghai' },
  schedule: { windows: [] },
  memorial: {
    presets: ['nanking-massacre'],
    custom: [{ name: '测试纪念日', date: '11-28', startTime: '', endTime: '', enabled: true }],
  },
  exclusion: { paths: '/about', keepSelectors: '', keepMode: 'css', bypassQuery: 'grayscale' },
  manual: { forceOn: false, forceUntil: '' },
  badge: {
    enabled: true,
    text: '今天是{name}，本站已开启默哀模式',
    otherText: '本站已开启默哀模式（{type}·{date}）',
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
  if (current.status !== 200) throw new Error('read failed ' + current.status);
  const map = JSON.parse(current.text);
  for (const [group, value] of Object.entries(PATCH)) {
    map.data[group] = JSON.stringify(value);
  }
  const out = await req('PUT', '/api/v1alpha1/configmaps/grayscale-config', map);
  console.log('update ->', out.status, out.text.slice(0, 300));
})().catch((e) => {
  console.error('FAILED', e.message);
  process.exit(1);
});
