'use strict';

/**
 * Editör Paket 3 — öğrenme (yeni yapay zekâ çağrısı yok; istemlere örnek eklenir):
 *  C1 Örnek karar bankası (`editor_ornek`): sahibin Telegram onay/ret kararları (Aşama 4) otomatik eklenir; yetmezse
 *     aşağıdaki varsayılan (temsilî, uydurma olmayan genel) örneklerle 8'e tamamlanır. Google'ın önerdiği few-shot.
 *  C2 Hata defteri: panelden `/hata başlık | ne yanlıştı` → istemlere "GEÇMİŞ HATALAR (tekrarlama)" olarak girer.
 *  C3 Editör karnesi: haftalık performans mesajına onay/ret/süre dolan, editör kararları ve hata sayısı eklenir.
 * Örnekler 60 gün geçerlidir; en fazla 200 kayıt tutulur.
 */

const { Timestamp } = require('firebase-admin/firestore');

const KEEP_MS = 60 * 86_400_000;
// Temsilî örnekler (gerçek haber değildir; karar mantığını gösterir)
const DEFAULTS = {
  x: [
    ['gönder', 'etki', 'Asgari ücrete yüzde 25 zam açıklandı', 'milyonları doğrudan etkileyen resmi karar, çok kaynak'],
    ['gönder', 'can güvenliği', 'Marmara Denizi\'nde 5,8 büyüklüğünde deprem (AFAD)', 'gerçekleşmiş afet, resmi kaynak'],
    ['reddet', 'düşük değer', 'Ünlü oyuncudan şaşırtan paylaşım', 'magazin, belirsiz başlık'],
    ['reddet', 'düşük değer', 'Takımda derbi hazırlıkları sürüyor', 'sıradan spor haberi'],
    ['reddet', 'teyit bekle', 'İddia: Bakanlıkta görev değişimi olacak (tek site)', 'tek kaynaklı, doğrulanmamış iddia'],
    ['reddet', 'temkin', 'Lise öğrencisi intihar etti', 'intihar haberi X\'e gitmez (DSÖ ilkesi)'],
    ['reddet', 'tekrar', 'Merkez Bankası faiz kararını açıkladı (2. kez, yeni bilgi yok)', 'bugün paylaşıldı, yeni gelişme yok'],
    ['gönder', 'takip', 'Depremde can kaybı 12\'ye yükseldi (AFAD)', 'önceki habere gerçek yeni gelişme'],
  ],
  bildirim: [
    ['gönder', 'can güvenliği', 'Marmara Denizi\'nde 5,8 büyüklüğünde deprem (AFAD)', 'herkesi ilgilendiren gerçekleşmiş afet'],
    ['gönder', 'etki', 'Akaryakıta büyük zam: benzin 3 lira arttı', 'milyonları hemen etkiler'],
    ['reddet', 'düşük değer', 'Bakan yatırım toplantısında konuştu', 'demeç, olay değil'],
    ['reddet', 'düşük değer', 'Yeni araştırma: kahve ömrü uzatıyor', 'araştırma haberi, acil değil'],
    ['reddet', 'tekrar', 'Depremde son durum (yeni bilgi yok)', 'daha önce bildirildi, yeni gelişme yok'],
    ['reddet', 'temkin', 'Sosyal medyada patlama iddiası (doğrulanmadı)', 'resmi teyit yok'],
  ],
};

async function addExample(db, { kanal = 'x', karar, baslik = '', neden = '', olcut = '', kaynak = 'patron', now = Date.now() }) {
  try {
    await db.collection('editor_ornek').add({
      at: Timestamp.fromMillis(now), kanal, karar, baslik: String(baslik).slice(0, 160), neden: String(neden).slice(0, 160),
      olcut: String(olcut).slice(0, 40), kaynak,
    });
  } catch { /* örnek yazılamazsa karar yine geçerli */ }
}

/** İsteme eklenecek örnek ve hata bloğu (saf: liste verilir). */
function fewShotText(kanal, list = []) {
  const own = list.filter((e) => e.karar !== 'hata' && (e.kanal === kanal || e.kanal === 'genel')).slice(0, 6);
  const hatalar = list.filter((e) => e.karar === 'hata').slice(0, 5);
  const fill = (DEFAULTS[kanal] || DEFAULTS.x).slice(0, Math.max(0, 8 - own.length));
  const lines = ['ÖRNEK KARARLAR (benzer durumda aynı mantıkla karar ver; "patron" olanlar sahibin kendi kararıdır):'];
  for (const e of own) lines.push(`- [${e.karar}${e.olcut ? ` | ${e.olcut}` : ''} | patron] "${e.baslik}" → ${e.neden}`);
  for (const [karar, olcut, baslik, neden] of fill) lines.push(`- [${karar} | ${olcut}] "${baslik}" → ${neden}`);
  if (hatalar.length) {
    lines.push('', 'GEÇMİŞ HATALAR (sahibin işaretledikleri; aynı hatayı TEKRARLAMA):');
    for (const e of hatalar) lines.push(`- ${e.baslik ? `"${e.baslik}": ` : ''}${e.neden}`);
  }
  return lines.join('\n');
}

async function loadRecent(db, now = Date.now()) {
  try {
    const snap = await db.collection('editor_ornek').where('at', '>=', Timestamp.fromMillis(now - KEEP_MS)).orderBy('at', 'desc').limit(60).get();
    return snap.docs.map((d) => d.data());
  } catch { return []; }
}

async function fewShotBlock(db, kanal, now = Date.now()) {
  if (!db) return fewShotText(kanal, []);
  return fewShotText(kanal, await loadRecent(db, now));
}

/** Panel: /hata başlık | ne yanlıştı */
async function hataKomut(db, arg, now = Date.now()) {
  const a = String(arg || '').trim();
  if (a.length < 5) return 'Biçim: /hata Başlık | ne yanlıştı (ör. /hata Greenwood yıldızlaştı | sıradan spor haberi son dakika olarak gitti)';
  const [baslik, neden] = a.includes('|') ? a.split('|').map((x) => x.trim()) : ['', a];
  await addExample(db, { kanal: 'genel', karar: 'hata', baslik, neden: neden || baslik, kaynak: 'hata', now });
  return '📕 Hata defterine eklendi. Editör bundan sonra bu hatayı tekrarlamaması için uyarılacak.';
}

async function orneklerText(db, now = Date.now()) {
  const list = await loadRecent(db, now);
  if (!list.length) return 'Henüz sizden gelen örnek/hata yok (varsayılan örnekler kullanılıyor). Hata eklemek: /hata başlık | neden';
  return ['📚 Editörün öğrendikleri (son 60 gün):', ...list.slice(0, 15).map((e) => `• [${e.karar}] ${e.baslik ? `${e.baslik} — ` : ''}${e.neden}`)].join('\n').slice(0, 3900);
}

/** C3: haftalık editör karnesi metni. */
async function karneText(db, { start, end }) {
  const lines = ['', '🧑‍⚖️ Editör karnesi'];
  try {
    const onay = await db.collection('x_onay').where('at', '>=', start - 7 * 86_400_000).limit(500).get();
    // Aşama 9: 14 günlük onay geçmişinden "otomatiğe al" önerisi (karar her zaman sahibinde)
    const cfg = (await db.doc('app_meta/social').get()).data() || {};
    const oner = require('./onay').otomatikOnerileri(onay.docs.map((d) => d.data()), cfg.onay_muaf || []);
    for (const o of oner) lines.push(`🤖 Öneri: "${o.neden}" haberlerini 2 haftada ${o.onay} kez hiç değiştirmeden onayladınız. Otomatiğe almak için: /otomatik ${o.neden}`);
    const c = {};
    for (const d of onay.docs) { if ((d.get('at') || 0) >= start && (d.get('at') || 0) < end) c[d.get('status')] = (c[d.get('status')] || 0) + 1; }
    const total = Object.values(c).reduce((a, b) => a + b, 0);
    lines.push(total ? `X onayına gelen: ${total} (gönderildi ${c['gönderildi'] || 0}, reddedildi ${c.reddedildi || 0}, süresi doldu ${c['süresi doldu'] || 0}${c.hata ? `, hata ${c.hata}` : ''})` : 'X onayına gelen taslak yok.');
  } catch { lines.push('Onay kaydı okunamadı.'); }
  try {
    const ed = await db.collection('editor_log').where('at', '>=', Timestamp.fromMillis(start)).limit(1000).get();
    const by = {};
    for (const d of ed.docs) {
      if (d.get('at').toMillis() >= end) continue;
      const k = d.get('kanal');
      by[k] = by[k] || { g: 0, r: 0 };
      if (d.get('karar') === 'gönder') by[k].g += 1; else if (d.get('karar') === 'reddet') by[k].r += 1;
    }
    for (const [k, v] of Object.entries(by)) lines.push(`${k}: ${v.g} gönder, ${v.r} reddet${v.g + v.r ? ` (ret %${Math.round((v.r / (v.g + v.r)) * 100)})` : ''}`);
  } catch { /* editör günlüğü 7 gün tutulur */ }
  try {
    const h = await db.collection('editor_ornek').where('at', '>=', Timestamp.fromMillis(start)).limit(200).get();
    const n = h.docs.filter((d) => d.get('karar') === 'hata' && d.get('at').toMillis() < end).length;
    lines.push(`Hata defteri (bu hafta): ${n}`);
  } catch { /* yok say */ }
  return lines.join('\n');
}

/** 60 günden eski örnekleri siler. */
async function cleanup(db, now = Date.now()) {
  const old = await db.collection('editor_ornek').where('at', '<', Timestamp.fromMillis(now - KEEP_MS)).limit(200).get();
  if (old.empty) return 0;
  const b = db.batch();
  old.docs.forEach((d) => b.delete(d.ref));
  await b.commit();
  return old.size;
}

module.exports = { DEFAULTS, addExample, fewShotText, fewShotBlock, hataKomut, orneklerText, karneText, cleanup };
