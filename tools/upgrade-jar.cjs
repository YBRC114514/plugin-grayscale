/* Upgrades the local plugin jar (the version in the jar must be newer than the installed record). */
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

const BASE = 'http://127.0.0.1:8090';
const USER = process.env.HALO_USER || 'admin';
const PASSWORD = process.env.HALO_PASSWORD || 'Dev@2026Halo';
const NAME = process.env.HALO_PLUGIN || 'plugin-grayscale';
const JAR = process.argv[2];
let cookies = [];

function keepCookies(res) {
  const list = res.headers.getSetCookie ? res.headers.getSetCookie() : [];
  for (const raw of list) {
    const pair = raw.split(';')[0];
    const name = pair.slice(0, pair.indexOf('='));
    cookies = cookies.filter((c) => !c.startsWith(name + '='));
    cookies.push(pair);
  }
}
const cookieHeader = () => cookies.join('; ');
const xsrf = () => {
  const entry = cookies.find((c) => c.startsWith('XSRF-TOKEN='));
  return entry ? decodeURIComponent(entry.slice('XSRF-TOKEN='.length)) : '';
};
const pemFromDer = (b64) =>
  `-----BEGIN PUBLIC KEY-----\n${b64.replace(/\\\//g, '/').match(/.{1,64}/g).join('\n')}\n-----END PUBLIC KEY-----\n`;

(async () => {
  if (!JAR) {
    throw new Error('usage: node upgrade-jar.cjs <plugin.jar>');
  }
  let res = await fetch(`${BASE}/login`);
  keepCookies(res);
  const html = await res.text();
  const csrf = html.match(/name="_csrf"\s+value="([^"]+)"/);
  const key = html.match(/const publicKey = "([^"]+)"/);
  const password = crypto
    .publicEncrypt({ key: pemFromDer(key[1]), padding: crypto.constants.RSA_PKCS1_PADDING },
      Buffer.from(PASSWORD, 'utf8'))
    .toString('base64');
  res = await fetch(`${BASE}/login`, {
    method: 'POST',
    body: new URLSearchParams({ username: USER, password, _csrf: csrf[1] }),
    redirect: 'manual',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded', Cookie: cookieHeader() },
  });
  keepCookies(res);
  console.log('login ->', res.status, res.headers.get('location'));

  const form = new FormData();
  form.append('file', new Blob([fs.readFileSync(JAR)], { type: 'application/java-archive' }),
    path.basename(JAR));
  res = await fetch(`${BASE}/apis/api.console.halo.run/v1alpha1/plugins/${NAME}/upgrade`, {
    method: 'POST',
    body: form,
    headers: { Cookie: cookieHeader(), 'X-XSRF-TOKEN': xsrf() },
  });
  console.log('upgrade ->', res.status, (await res.text()).slice(0, 500));
})().catch((e) => {
  console.error('FAILED', e.message);
  process.exit(1);
});
