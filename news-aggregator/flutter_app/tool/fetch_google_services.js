'use strict';

/**
 * google-services.json dosyasını Firebase Management API'den indirir (cihaz testi için). NEWS_GOOGLE_SERVICES_JSON sırrı
 * eski paket adına ait kaldığında cihaz testi hiç başlamıyordu; bu yol her zaman doğru paketin güncel dosyasını alır.
 * Erişim belirteci FIREBASE_TOKEN_ACCESS ortam değişkeninden okunur, kayda yazılmaz.
 *
 * Kullanım: node tool/fetch_google_services.js <hedef> <paket> <proje>
 */
const fs = require('node:fs');

const [target, pkg, project] = process.argv.slice(2);
const API = 'https://firebase.googleapis.com/v1beta1';

async function get(path) {
  const r = await fetch(`${API}/${path}`, {
    headers: { Authorization: `Bearer ${process.env.FIREBASE_TOKEN_ACCESS}`, 'x-goog-user-project': project },
  });
  if (!r.ok) throw new Error(`Firebase API ${r.status}: ${path}`);
  return r.json();
}

(async () => {
  const { apps = [] } = await get(`projects/${project}/androidApps?pageSize=100`);
  const app = apps.find((a) => a.packageName === pkg);
  if (!app) throw new Error(`${project} projesinde ${pkg} yok (bulunan: ${apps.map((a) => a.packageName).join(', ')})`);
  const { configFileContents } = await get(`${app.name}/config`);
  const json = JSON.parse(Buffer.from(configFileContents, 'base64').toString('utf8'));
  const paketler = json.client.map((c) => c.client_info.android_client_info.package_name);
  if (!paketler.includes(pkg)) throw new Error(`indirilen dosyada ${pkg} yok`);
  fs.writeFileSync(target, JSON.stringify(json, null, 2) + '\n');
  console.log(`google-services.json indirildi: proje=${project}, paket=${pkg}`);
})().catch((e) => { console.log(`::error::${e.message}`); process.exit(1); });
