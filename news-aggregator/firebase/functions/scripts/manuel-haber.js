'use strict';

/**
 * Elle son dakika yayını (sahibin onayıyla): haberi uygulama + web için doğrulanmış olarak kaydeder (Son Dakika),
 * veri kartını Storage'a yükler ve Son Dakika bildirimini gönderir. X gönderisi ayrıca (Buffer) yapılır.
 *   node scripts/manuel-haber.js scripts/manuel/<dosya>.json
 * Aynı haber ikinci kez çalıştırılırsa bildirim tekrar gitmez (manuel_yayin işareti).
 */
const fs = require('fs');
const path = require('path');
const { getFirestore, Timestamp } = require('firebase-admin/firestore');
const { initAdmin } = require('./init-admin');

async function main(file) {
  const h = JSON.parse(fs.readFileSync(path.resolve(file), 'utf8'));
  const app = initAdmin();
  const db = getFirestore();
  const ref = db.doc(`articles/${h.id}`);
  const snap = await ref.get();
  if (!snap.exists) throw new Error(`haber yok: ${h.id}`);
  const a = snap.data();
  const now = Date.now();
  // Veri kartı → Storage (visuals/, 30 gün)
  const k = require('../src/kart');
  const { Resvg } = require('@resvg/resvg-js');
  const png = new Resvg(k.veriKartiSvg(h.kart), { font: { fontFiles: k.fontFiles(), loadSystemFonts: false, defaultFontFamily: 'DejaVu Sans' }, fitTo: { mode: 'width', value: 1200 } }).render().asPng();
  const { getStorage } = require('firebase-admin/storage');
  const bucket = getStorage(app).bucket(`${app.options.projectId}.firebasestorage.app`);
  const url = await k.uploadPng(png, { id: `manuel-${h.id}`, now, bucket, dir: 'visuals' });
  console.log('KART_URL=' + url);
  const zaten = a.manuel_yayin === true;
  await ref.update({
    ai_title: h.baslik,
    brief: { text: h.ozet, points: h.noktalar, why: h.neden, n: h.kaynaklar.length, srcs: h.kaynaklar, at: Timestamp.fromMillis(now), model: 'editor-manuel', ai: false },
    verify: { score: 95, groups: h.kaynaklar.length, agencies: 1, notes: ['sahip onaylı elle yayın'] },
    visual: { url, kind: 'kart', credit: 'Haber Akışı', license: '', source_url: '', rep: false, stored: true },
    verified: true, site_listed: true, verified_at: Timestamp.fromMillis(now), breaking_at: Timestamp.fromMillis(now),
    category_id: db.doc('categories/son-dakika'), source_count: h.kaynaklar.length, sources: h.kaynaklar, manuel_yayin: true,
  });
  console.log('Haber kaydedildi (uygulama + web): https://haberakisi.web.app/h/' + h.id);
  // X: Make senaryosu üzerinden (kartlı). Bir kez gönderilir (x_manuel işareti).
  if (h.x_metin && a.x_manuel !== true) {
    const mk = require('../src/make');
    const config = (await db.doc('app_meta/social').get()).data() || {};
    const hook = mk.webhookUrl(config);
    if (!hook) console.log('X: Make webhook adresi yok, gönderilmedi');
    else {
      const payload = { tur: 'son_dakika', zaman: new Date(now).toISOString(), baslik: h.baslik, ozet: h.ozet, kaynak: a.source_name || '', kaynak_sayisi: h.kaynaklar.length,
        kaynaklar: h.kaynaklar.join(', '), link: `https://haberakisi.web.app/h/${h.id}`, gorsel: url, gorsel_kart: url, kategori: 'son-dakika', metin: h.x_metin, haber_id: h.id, maddeler: [], deneme: false, acil: true };
      await mk.webhookSend(hook, payload);
      await ref.update({ x_manuel: true });
      await db.collection('social_log').add({ at: Timestamp.fromMillis(now), tur: 'son_dakika', story_id: h.id, title: h.baslik, url: payload.link, make: true, x: h.x_metin, dry_run: false, via: 'make', manuel: true });
      console.log('X: Make senaryosuna gönderildi (kartlı)');
    }
  } else if (a.x_manuel === true) console.log('X: daha önce gönderilmiş, tekrar gönderilmedi');
  if (zaten) { console.log('Bildirim daha önce gönderilmiş, tekrar gönderilmedi.'); return; }
  const { getMessaging } = require('firebase-admin/messaging');
  const [title, ...rest] = String(h.bildirim_govde).split('\n');
  const msg = {
    condition: "'news_son-dakika' in topics",
    notification: { title: '🔴 SON DAKİKA', body: [title, ...rest].join('\n'), imageUrl: url },
    data: { type: 'article', category_id: 'son-dakika', article_id: h.id, url: a.original_url || '', title: h.baslik, source: a.source_name || '' },
    android: { priority: 'high', collapseKey: 'news_son-dakika', notification: { channelId: 'breaking_news', tag: `manuel_${h.id.slice(0, 12)}`, icon: 'ic_stat_news', color: '#E10600' } },
    apns: { payload: { aps: { sound: 'default' } } },
  };
  const id = await getMessaging(app).send(msg);
  console.log('Bildirim gönderildi: ' + id);
  await db.collection('notifications').add({ title: '🔴 SON DAKİKA', body: msg.notification.body, topic: 'news_son-dakika', article_id: h.id, sent_at: Timestamp.fromMillis(now), manuel: true }).catch(() => {});
}

if (require.main === module) main(process.argv[2]).catch((err) => { console.error('HATA: ' + err.message); process.exit(1); });
module.exports = { main };
