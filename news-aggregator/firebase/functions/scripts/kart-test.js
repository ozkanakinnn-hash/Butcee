'use strict';

/**
 * Görsel kart canlı testi: kart üretir, Firebase Storage'a yükler, bağlantının herkese açık PNG döndürdüğünü doğrular,
 * sonra test dosyasını siler. X'e/Make'e hiçbir şey göndermez.
 */

const { initAdmin } = require('./init-admin');

(async () => {
  initAdmin();
  const { getStorage } = require('firebase-admin/storage');
  const pid = process.env.GCLOUD_PROJECT || process.env.PROJECT_ID;
  const candidates = [process.env.STORAGE_BUCKET, `${pid}.firebasestorage.app`, `${pid}.appspot.com`].filter(Boolean);
  let bucket = null;
  for (const name of candidates) {
    try {
      const b = getStorage().bucket(name);
      const [exists] = await b.exists();
      console.log(`Kova ${name}: ${exists ? 'VAR' : 'yok'}`);
      if (exists && !bucket) bucket = b;
    } catch (err) {
      console.log(`Kova ${name}: kontrol edilemedi (${err.message})`);
    }
  }
  if (!bucket) {
    console.log('SONUÇ: Firebase Storage kovası bulunamadı → Console → Storage → Başlayın ile açılmalı. Kartlar üretilmez, gönderiler kartsız gider.');
    process.exit(1);
  }
  const k = require('../src/kart');
  const url = await k.cardUrl({ id: 'kart-test', title: 'Görsel kart testi: Haber Akışı telifsiz kart altyapısı çalışıyor', kategori: 'Teknoloji', kaynak: 'Haber Akışı', kaynakSayisi: 0, now: Date.now(), bucket });
  if (!url) { console.log('SONUÇ: kart yüklenemedi.'); process.exit(1); }
  const res = await fetch(url);
  const buf = Buffer.from(await res.arrayBuffer());
  console.log(`İndirme: HTTP ${res.status}, tür ${res.headers.get('content-type')}, ${buf.length} bayt, PNG imzası ${buf.subarray(1, 4).toString() === 'PNG' ? 'doğru' : 'YANLIŞ'}`);
  const day = new Date(Date.now() + 3 * 3_600_000).toISOString().slice(0, 10);
  await bucket.file(`cards/${day}/kart-test.png`).delete().catch(() => {});
  console.log(res.ok && buf.subarray(1, 4).toString() === 'PNG' ? `SONUÇ: BAŞARILI — kova ${bucket.name}` : 'SONUÇ: bağlantı açılmadı');
  if (!res.ok) process.exit(1);
})().catch((err) => { console.error(err.message); process.exit(1); });
