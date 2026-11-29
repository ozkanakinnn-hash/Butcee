'use strict';

/**
 * Editör Paket 2 — editöre verilen bağlam verileri (yeni yapay zekâ çağrısı yok):
 *  B2 Hikâye geçmişi: haber ne zaman başladı, daha önce bildirildi mi, hangi gelişmeler var/yeni.
 *  B3 Gündem takvimi: `app_meta/takvim.olaylar` [{tarih:'YYYY-MM-DD', saat:'14:00', ad:'...'}] + aylık tekrarlar
 *     `app_meta/takvim.tekrar` [{gun: 3, saat:'10:00', ad:'...'}]. Panelden: /takvim, /takvim_ekle, /takvim_sil.
 *  B4 Unvanlar: `app_meta/ai.unvanlar` { "Ad Soyad": "Unvan" } (yalnızca doğrulanmış kayıtlar; panelden /unvan).
 *     Listede olmayan kişi için editör yalnızca haber metnindeki unvanı kullanır, kendi bilgisinden unvan eklemez.
 */

const TZ = 3 * 3_600_000;
const dayStr = (ms) => new Date(ms + TZ).toISOString().slice(0, 10);

// Varsayılan aylık tekrar: TÜİK TÜFE her ayın 3'ü 10:00 (resmi tatile denk gelirse kayabilir; panelden düzeltilebilir)
const DEFAULT_TEKRAR = [{ gun: 3, saat: '10:00', ad: 'TÜİK enflasyon (TÜFE) açıklaması' }];

/** Hikâye geçmişi (saf fonksiyon) — aday JSON'una eklenir. */
function gecmis(story, now = Date.now()) {
  const dk = (ms) => (ms ? Math.max(0, Math.round((now - ms) / 60_000)) : null);
  const out = { ilk_haber_dk_once: dk(story.first_ms) };
  if (story.notified_ms) out.daha_once_bildirildi_dk_once = dk(story.notified_ms);
  if (story.notify_count) out.bildirim_sayisi = story.notify_count;
  if ((story.dev || []).length) out.gelismeler = (story.dev || []).slice(-4);
  if ((story.pending_dev || []).length) out.yeni_gelisme = story.pending_dev.slice(-3);
  return out;
}

/** Bugün ve yarının takvim olayları (saf fonksiyon). */
function takvimGunleri(doc = {}, now = Date.now()) {
  const today = dayStr(now);
  const tomorrow = dayStr(now + 86_400_000);
  const list = [];
  for (const o of Array.isArray(doc.olaylar) ? doc.olaylar : []) {
    if (o && (o.tarih === today || o.tarih === tomorrow)) list.push({ tarih: o.tarih, saat: o.saat || '', ad: String(o.ad || '').slice(0, 100) });
  }
  const tekrar = Array.isArray(doc.tekrar) ? doc.tekrar : DEFAULT_TEKRAR;
  for (const r of tekrar) {
    for (const d of [today, tomorrow]) if (Number(d.slice(8, 10)) === Number(r.gun)) list.push({ tarih: d, saat: r.saat || '', ad: String(r.ad || '').slice(0, 100) });
  }
  return list.sort((a, b) => `${a.tarih}${a.saat}`.localeCompare(`${b.tarih}${b.saat}`));
}

/** İsteme eklenecek bağlam bloğu (takvim + unvanlar). Okunamazsa boş. */
async function contextBlock(db, now = Date.now()) {
  if (!db) return '';
  try {
    const [t, ai] = await Promise.all([db.doc('app_meta/takvim').get(), db.doc('app_meta/ai').get()]);
    const events = takvimGunleri((t && t.data && t.data()) || {}, now);
    const unvan = ((ai && ai.data && ai.data()) || {}).unvanlar || {};
    const lines = [];
    if (events.length) {
      lines.push('GÜNDEM TAKVİMİ (planlı; bu konudaki haberler beklenen gelişmedir, açıklandığında önemlidir):');
      const today = dayStr(now);
      for (const e of events) lines.push(`- ${e.tarih === today ? 'Bugün' : 'Yarın'} ${e.saat} ${e.ad}`.replace(/\s+/g, ' '));
    }
    const u = Object.entries(unvan).slice(0, 40);
    if (u.length) {
      lines.push('DOĞRULANMIŞ UNVANLAR (yalnızca bunlar; listede olmayan kişide haberdeki unvanı kullan):');
      for (const [ad, un] of u) lines.push(`- ${String(ad).slice(0, 40)}: ${String(un).slice(0, 80)}`);
    }
    return lines.join('\n');
  } catch {
    return '';
  }
}

// ── Panel komutları ──
async function takvimText(db, now = Date.now()) {
  const doc = (await db.doc('app_meta/takvim').get()).data() || {};
  const today = dayStr(now);
  const until = dayStr(now + 30 * 86_400_000);
  const list = (doc.olaylar || []).map((o, i) => ({ ...o, i: i + 1 })).filter((o) => o.tarih >= today && o.tarih <= until);
  const tekrar = Array.isArray(doc.tekrar) ? doc.tekrar : DEFAULT_TEKRAR;
  const lines = ['📅 Gündem takvimi (30 gün):'];
  if (!list.length) lines.push('(kayıtlı olay yok)');
  for (const o of list) lines.push(`${o.i}. ${o.tarih} ${o.saat || ''} ${o.ad}`);
  lines.push('', 'Her ay:', ...tekrar.map((r) => `• Ayın ${r.gun}'ü ${r.saat} ${r.ad}`));
  lines.push('', 'Ekle: /takvim_ekle 2026-12-11 14:00 PPK faiz kararı · Sil: /takvim_sil <no>');
  return lines.join('\n');
}

async function takvimEkle(db, arg) {
  const m = /^(\d{4}-\d{2}-\d{2})\s+(\d{1,2}:\d{2})?\s*(.{3,100})$/.exec(String(arg || '').trim());
  if (!m) return 'Biçim: /takvim_ekle 2026-12-11 14:00 PPK faiz kararı';
  const ref = db.doc('app_meta/takvim');
  const doc = (await ref.get()).data() || {};
  const olaylar = [...(doc.olaylar || []), { tarih: m[1], saat: m[2] || '', ad: m[3].trim() }]
    .filter((o) => o.tarih >= dayStr(Date.now() - 7 * 86_400_000)).slice(-60);
  await ref.set({ olaylar }, { merge: true });
  return `📅 Eklendi: ${m[1]} ${m[2] || ''} ${m[3].trim()}`;
}

async function takvimSil(db, arg) {
  const ref = db.doc('app_meta/takvim');
  const doc = (await ref.get()).data() || {};
  const list = doc.olaylar || [];
  const i = Number(arg) - 1;
  if (!(i >= 0 && i < list.length)) return 'Geçersiz numara. /takvim ile listeyi görün.';
  const [gone] = list.splice(i, 1);
  await ref.set({ olaylar: list }, { merge: true });
  return `Silindi: ${gone.tarih} ${gone.ad}`;
}

async function unvanKomut(db, arg) {
  const ref = db.doc('app_meta/ai');
  const cur = ((await ref.get()).data() || {}).unvanlar || {};
  const a = String(arg || '').trim();
  if (!a) {
    const e = Object.entries(cur);
    return e.length ? ['👤 Doğrulanmış unvanlar:', ...e.map(([k, v]) => `• ${k}: ${v}`), '', 'Ekle: /unvan Ad Soyad = Unvan · Sil: /unvan Ad Soyad = sil'].join('\n')
      : 'Kayıtlı unvan yok. Ekle: /unvan Ad Soyad = Unvan';
  }
  const m = /^(.{3,40}?)\s*=\s*(.{2,80})$/.exec(a);
  if (!m) return 'Biçim: /unvan Ad Soyad = Unvan';
  const next = { ...cur };
  if (m[2].trim().toLowerCase() === 'sil') delete next[m[1].trim()];
  else next[m[1].trim()] = m[2].trim();
  // mergeFields: yalnızca unvanlar alanı bütünüyle değişir (silinen kişi gerçekten silinir), diğer AI ayarları korunur
  await ref.set({ unvanlar: next }, { mergeFields: ['unvanlar'] });
  return m[2].trim().toLowerCase() === 'sil' ? `Silindi: ${m[1].trim()}` : `👤 Kaydedildi: ${m[1].trim()} — ${m[2].trim()}`;
}

module.exports = { gecmis, takvimGunleri, contextBlock, takvimText, takvimEkle, takvimSil, unvanKomut, DEFAULT_TEKRAR };
