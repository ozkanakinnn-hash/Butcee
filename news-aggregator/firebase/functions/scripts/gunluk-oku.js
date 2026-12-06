'use strict';

/**
 * Cloud Functions günlüklerinden son kayıtlar (yalnızca okur; hizmet hesabının "Logs Viewer" yetkisi gerekir).
 *   node scripts/gunluk-oku.js [saat=3] [fonksiyon=footballTick,fetchRssFeeds]
 * Yetki yoksa tek satır uyarı yazar, hata vermez.
 */
const { GoogleAuth } = require('google-auth-library');

async function main() {
  const hours = Number(process.argv[2] || 3);
  const fns = (process.argv[3] || 'footballTick,fetchRssFeeds').split(',').map((s) => s.trim().toLowerCase()).filter(Boolean);
  const project = process.env.GCLOUD_PROJECT || process.env.PROJECT_ID;
  const auth = new GoogleAuth({ scopes: ['https://www.googleapis.com/auth/logging.read'] });
  const client = await auth.getClient();
  const since = new Date(Date.now() - hours * 3600_000).toISOString();
  const creds = await auth.getCredentials().catch(() => ({}));
  console.log(`\n══ Fonksiyon günlükleri (son ${hours} saat; hesap: ${creds.client_email || '?'}) ══`);
  for (const fn of fns) {
    const filter = [
      `timestamp >= "${since}"`,
      `(resource.labels.service_name = "${fn}" OR resource.labels.function_name = "${fn}")`,
      '(textPayload:* OR jsonPayload.message:* OR severity >= WARNING)',
    ].join(' AND ');
    let entries = [];
    try {
      const res = await client.request({
        url: 'https://logging.googleapis.com/v2/entries:list',
        method: 'POST',
        data: { resourceNames: [`projects/${project}`], filter, orderBy: 'timestamp desc', pageSize: 120 },
      });
      entries = res.data.entries || [];
    } catch (err) {
      console.log(`  ${fn}: günlük okunamadı (${(err.response && err.response.status) || ''} ${err.message.slice(0, 160)})`);
      continue;
    }
    console.log(`  ── ${fn}: ${entries.length} kayıt`);
    for (const e of entries.reverse()) {
      const msg = e.textPayload || (e.jsonPayload && (e.jsonPayload.message || JSON.stringify(e.jsonPayload))) || '';
      if (!msg.trim()) continue;
      console.log(`  ${e.timestamp.slice(5, 19).replace('T', ' ')} ${e.severity && e.severity !== 'DEFAULT' && e.severity !== 'INFO' ? `[${e.severity}] ` : ''}${msg.replace(/\s+/g, ' ').slice(0, 300)}`);
    }
  }
}

main().catch((err) => {
  console.log(`günlük okuma hatası: ${err.message}`);
}).then(() => process.exit(0));
