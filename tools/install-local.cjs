/* Installs the plugin into the local Halo instance using a form login session. */
const fs = require('fs');
const path = require('path');

const BASE = 'http://127.0.0.1:8090';
const JAR = process.argv[2];
let cookies = [];

function keepCookies(res) {
  const list = res.headers.getSetCookie ? res.headers.getSetCookie() : [];
  for (const raw of list) {
    const pair = raw.split(';')[0];
    const idx = pair.indexOf('=');
    const name = pair.slice(0, idx);
    cookies = cookies.filter((c) => !c.startsWith(name + '='));
    cookies.push(pair);
  }
}

const cookieHeader = () => cookies.join('; ');

function xsrf() {
  const entry = cookies.find((c) => c.startsWith('XSRF-TOKEN='));
  return entry ? decodeURIComponent(entry.slice('XSRF-TOKEN='.length)) : '';
}

async function main() {
  let res = await fetch(`${BASE}/login`);
  keepCookies(res);
  const html = await res.text();
  const match = html.match(/name="_csrf"\s+value="([^"]+)"/);
  if (!match) {
    throw new Error('csrf token not found on login page');
  }
  const body = new URLSearchParams({
    username: 'admin',
    password: 'Demo@2026',
    _csrf: match[1],
  });
  res = await fetch(`${BASE}/login`, {
    method: 'POST',
    body,
    redirect: 'manual',
    headers: {
      'Content-Type': 'application/x-www-form-urlencoded',
      Cookie: cookieHeader(),
    },
  });
  keepCookies(res);
  console.log('login status', res.status, 'location', res.headers.get('location'));
  console.log('cookies', cookies.map((c) => c.split('=')[0]).join(','));

  res = await fetch(`${BASE}/apis/api.console.halo.run/v1alpha1/plugins?page=0&size=3`, {
    headers: { Cookie: cookieHeader(), Accept: 'application/json' },
  });
  console.log('list plugins ->', res.status);

  const buffer = fs.readFileSync(JAR);
  const form = new FormData();
  form.append('file', new Blob([buffer], { type: 'application/java-archive' }), path.basename(JAR));
  res = await fetch(`${BASE}/apis/api.console.halo.run/v1alpha1/plugins/install`, {
    method: 'POST',
    body: form,
    headers: { Cookie: cookieHeader(), 'X-XSRF-TOKEN': xsrf() },
  });
  const text = await res.text();
  console.log('install ->', res.status, text.slice(0, 500));
}

main().catch((error) => {
  console.error('FAILED', error);
  process.exit(1);
});
