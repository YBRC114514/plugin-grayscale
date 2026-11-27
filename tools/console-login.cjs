/* Logs into the local Halo console (RSA encrypted password, like the login page) and probes the plugin. */
const crypto = require('crypto');

const BASE = 'http://127.0.0.1:8090';
const USER = process.argv[2] || 'admin';
const PASSWORD = process.argv[3] || 'Dev@2026Halo';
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

function pemFromDer(b64) {
  const body = b64.replace(/\\\//g, '/').match(/.{1,64}/g).join('\n');
  return `-----BEGIN PUBLIC KEY-----\n${body}\n-----END PUBLIC KEY-----\n`;
}

function encryptPassword(plain, publicKeyDer) {
  if (!publicKeyDer) return plain;
  return crypto
    .publicEncrypt({ key: pemFromDer(publicKeyDer), padding: crypto.constants.RSA_PKCS1_PADDING },
      Buffer.from(plain, 'utf8'))
    .toString('base64');
}

async function main() {
  let res = await fetch(`${BASE}/login`);
  keepCookies(res);
  const html = await res.text();
  const csrf = html.match(/name="_csrf"\s+value="([^"]+)"/);
  const key = html.match(/const publicKey = "([^"]+)"/);
  if (!csrf) throw new Error('csrf token not found');
  console.log('publicKey:', key ? key[1].length + ' chars' : 'none (plaintext login)');

  res = await fetch(`${BASE}/login`, {
    method: 'POST',
    body: new URLSearchParams({
      username: USER,
      password: encryptPassword(PASSWORD, key && key[1]),
      _csrf: csrf[1],
    }),
    redirect: 'manual',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded', Cookie: cookieHeader() },
  });
  keepCookies(res);
  const location = res.headers.get('location') || '';
  console.log('login ->', res.status, location);
  if (res.status >= 400 || location.includes('error')) {
    console.log('LOGIN_FAILED');
    return;
  }

  res = await fetch(`${BASE}/apis/api.console.halo.run/v1alpha1/plugins/plugin-grayscale`, {
    headers: { Cookie: cookieHeader(), Accept: 'application/json' },
  });
  const plugin = await res.json();
  console.log('plugin ->', res.status, JSON.stringify({
    version: plugin.spec && plugin.spec.version,
    enabled: plugin.spec && plugin.spec.enabled,
    phase: plugin.status && plugin.status.phase,
    stylesheet: plugin.status && plugin.status.stylesheet,
    entry: plugin.status && plugin.status.entry,
  }));

  res = await fetch(`${BASE}/apis/console.api.grayscale.ybrc114514.halo.run/v1alpha1/overview`, {
    headers: { Cookie: cookieHeader(), Accept: 'application/json' },
  });
  const body = await res.text();
  console.log('overview ->', res.status, body.slice(0, 800));

  console.log('COOKIE=' + cookieHeader());
}

main().catch((e) => {
  console.error('FAILED', e);
  process.exit(1);
});
