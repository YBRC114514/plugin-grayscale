/* Installs (or upgrades) a plugin jar through the console API, using the RSA login flow. */
const crypto = require('crypto');
const fs = require('fs');
const path = require('path');

const BASE = process.env.HALO_BASE || 'http://127.0.0.1:8090';
const USER = process.env.HALO_USER || 'admin';
const PASSWORD = process.env.HALO_PASSWORD || 'Dev@2026Halo';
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

function pemFromDer(b64) {
  const body = b64.replace(/\\\//g, '/').match(/.{1,64}/g).join('\n');
  return `-----BEGIN PUBLIC KEY-----\n${body}\n-----END PUBLIC KEY-----\n`;
}

(async () => {
  if (!JAR) {
    throw new Error('usage: node install-jar.cjs <plugin.jar>');
  }
  let res = await fetch(`${BASE}/login`);
  keepCookies(res);
  const html = await res.text();
  const csrf = html.match(/name="_csrf"\s+value="([^"]+)"/);
  const key = html.match(/const publicKey = "([^"]+)"/);
  const password = key
    ? crypto.publicEncrypt(
        { key: pemFromDer(key[1]), padding: crypto.constants.RSA_PKCS1_PADDING },
        Buffer.from(PASSWORD, 'utf8')
      ).toString('base64')
    : PASSWORD;

  res = await fetch(`${BASE}/login`, {
    method: 'POST',
    body: new URLSearchParams({ username: USER, password, _csrf: csrf[1] }),
    redirect: 'manual',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded', Cookie: cookieHeader() },
  });
  keepCookies(res);
  console.log('login ->', res.status, res.headers.get('location'));

  const buffer = fs.readFileSync(JAR);
  const form = new FormData();
  form.append('file', new Blob([buffer], { type: 'application/java-archive' }), path.basename(JAR));
  res = await fetch(`${BASE}/apis/api.console.halo.run/v1alpha1/plugins/install`, {
    method: 'POST',
    body: form,
    headers: { Cookie: cookieHeader(), 'X-XSRF-TOKEN': xsrf() },
  });
  console.log('install ->', res.status, (await res.text()).slice(0, 600));
})().catch((e) => {
  console.error('FAILED', e.message);
  process.exit(1);
});
