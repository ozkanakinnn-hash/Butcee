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
    if (fn === 'fetchrssfeeds') await atilanlar(client, project);
    for (const e of entries.reverse()) {
      const msg = e.textPayload || (e.jsonPayload && (e.jsonPayload.message || JSON.stringify(e.jsonPayload))) || '';
      if (!msg.trim()) continue;
      console.log(`  ${e.timestamp.slice(5, 19).replace('T', ' ')} ${e.severity && e.severity !== 'DEFAULT' && e.severity !== 'INFO' ? `[${e.severity}] ` : ''}${msg.replace(/\s+/g, ' ').slice(0, 300)}`);
    }
  }
}

/** Son 24 saatte özet yazımında boşa giden çağrıların nedenleri (editor-ozet.js out[].dropped). */
async function atilanlar(client, project) {
  const say = new Map();
  let atilan = 0, yazilan = 0, sayfa = '';
  try {
    do {
      const res = await client.request({ url: 'https://logging.googleapis.com/v2/entries:list', method: 'POST',
        data: { resourceNames: [`projects/${project}`], filter: `timestamp >= "${new Date(Date.now() - 86_400_000).toISOString()}" AND jsonPayload.message = "Editör özetleri"`, pageSize: 500, ...(sayfa ? { pageToken: sayfa } : {}) } });
      for (const e of res.data.entries || []) for (const o of (e.jsonPayload.out || [])) {
        if (o.status === 'atıldı') atilan += 1; else yazilan += 1;
        for (const d of o.dropped || []) { const k = `${o.status === 'atıldı' ? 'ATILDI' : 'yazıldı'} · ${String(d).replace(/"[^"]*"|“[^”]*”|\d+/g, '…').slice(0, 90)}`; say.set(k, (say.get(k) || 0) + 1); }
      }
      sayfa = res.data.nextPageToken || '';
    } while (sayfa);
  } catch (err) { console.log(`  özet nedenleri okunamadı: ${err.message.slice(0, 160)}`); return; }
  console.log(`  Özet yazımı (24 sa): yazılan ${yazilan}, atılan ${atilan}`);
  for (const [k, n] of [...say].sort((a, b) => b[1] - a[1]).slice(0, 45)) console.log(`   ${n}× ${k}`);
}

main().catch((err) => {
  console.log(`günlük okuma hatası: ${err.message}`);
}).then(() => process.exit(0));
