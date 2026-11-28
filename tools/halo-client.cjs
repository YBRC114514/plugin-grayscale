/* Small authenticated client for the local Halo instance: login once, then run the requested calls. */
const crypto = require('crypto');
const fs = require('fs');

const BASE = process.env.HALO_BASE || 'http://127.0.0.1:8090';
const USER = 'admin';
const PASSWORD = 'Dev@2026Halo';
const SESSION_FILE = require('path').join(__dirname, process.env.HALO_SESSION || '.session-cookies.json');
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

async function login() {
  if (await reuse()) {
    return;
  }
  let res = await fetch(`${BASE}/login`);
  keepCookies(res);
  const html = await res.text();
  const csrf = html.match(/name="_csrf"\s+value="([^"]+)"/);
  const key = html.match(/const publicKey = "([^"]+)"/);
  const encrypted = crypto
    .publicEncrypt({ key: pemFromDer(key[1]), padding: crypto.constants.RSA_PKCS1_PADDING },
      Buffer.from(PASSWORD, 'utf8'))
    .toString('base64');
  res = await fetch(`${BASE}/login`, {
    method: 'POST',
    body: new URLSearchParams({ username: USER, password: encrypted, _csrf: csrf[1] }),
    redirect: 'manual',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded', Cookie: cookieHeader() },
  });
  keepCookies(res);
  if (res.status >= 400 || (res.headers.get('location') || '').includes('error')) {
    throw new Error('login failed: ' + res.headers.get('location'));
  }
  fs.writeFileSync(SESSION_FILE, JSON.stringify(cookies));
}

/** Reuses a cached session, so the login rate limiter is not hit while iterating. */
async function reuse() {
  try {
    cookies = JSON.parse(fs.readFileSync(SESSION_FILE, 'utf8'));
  } catch (e) {
    return false;
  }
  const res = await fetch(`${BASE}/apis/api.console.halo.run/v1alpha1/users/-`, {
    headers: { Cookie: cookieHeader(), Accept: 'application/json' },
    // Without manual redirects an expired session answers 302 -> HTML login page, which would
    // look like a healthy 200 response and make every later call silently unauthenticated.
    redirect: 'manual',
  });
  return res.status === 200;
}

async function req(method, path, body) {
  const headers = { Accept: 'application/json', Cookie: cookieHeader() };
  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
    headers['X-XSRF-TOKEN'] = xsrf();
  }
  const res = await fetch(BASE + path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });
  const text = await res.text();
  return { status: res.status, text };
}

module.exports = { login, req, cookieHeader };

if (require.main === module) {
  (async () => {
    await login();
    const [method, path, bodyFile] = process.argv.slice(2);
    const body = bodyFile ? JSON.parse(fs.readFileSync(bodyFile, 'utf8')) : undefined;
    const out = await req(method || 'GET', path, body);
    console.log(out.status, out.text.slice(0, 3000));
  })().catch((e) => {
    console.error('FAILED', e.message);
    process.exit(1);
  });
}
