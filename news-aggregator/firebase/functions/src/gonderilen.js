'use strict';

/**
 * ORTAK "GÖNDERİLDİ" HAFIZASI (25 Aralık 2026) — son dakika, bülten ve özet bildirimleri aynı listeye bakar.
 *
 * Sorun: üç yol ayrı hafıza tutuyordu; "Solunum yolu" haberi 24 Aralık'ta 15:40 (önemli gelişme), 16:10 (özet) ve
 * 17:10'da (önemli gelişme) aynı metinle üç kez gitti. Ayrıca bülteni iki iş (haber turu ve bülten güvencesi) aynı
 * anda hazırlayabiliyordu.
 *
 * Kural KİTLEYE göredir: "Tümü", "Dengeli" ve "Sadece önemli" ayrı kitledir; aynı kişiye aynı haber 24 saatte bir gider.
 * Gerçek gelişme (scoring.shouldRenotify) yeniden bildirilebilir ama aynı metinle asla.
 * Belge: notify_state/gonderilen { liste: [{ id, t, a, o, at, kime, tur, n, lvl, dev, anahtar, hedef, d }] }.
 * hedef: FCM koşulu ("Yeni gelişme" ve "Düzeltme" aynı kitleye gider); d: metni src/devam.js denetledi.
 */

const PENCERE_MS = 24 * 3_600_000;
const AZAMI = 120;
const BELGE = 'notify_state/gonderilen';

/** Mesaj hangi kitleye gidiyor? (FCM konu/koşulundan) */
function kimeOf(m = {}) {
  if (m.topic === 'bulletin') return ['tumu', 'dengeli', 'onemli'];
  const c = String(m.condition || '');
  if (/'calm' in topics/.test(c)) return ['onemli', 'dengeli'];
  if (/'lvl_important' in topics/.test(c)) return ['onemli'];
  if (/'lvl_balanced' in topics/.test(c)) return ['dengeli'];
  if (/'lvl_all' in topics/.test(c)) return ['tumu'];
  return ['tumu', 'dengeli', 'onemli'];
}

/** "Van'da …" / "Bolu'da …": başlıklarda kesme işaretli özel adlar. İkisinde de var ve hiç ortak değilse farklı olaydır. */
const ozelAdlar = (t) => new Set([...String(t || '').matchAll(/([A-ZÇĞİÖŞÜ][\p{L}]+)['’]/gu)].map((m) => m[1].toLocaleLowerCase('tr')));
function ayniOlay(a, b) {
  if (!a || !b) return false;
  const x = ozelAdlar(a);
  const y = ozelAdlar(b);
  if (x.size && y.size && ![...x].some((w) => y.has(w))) return false;
  return require('./sondakika-temizle').benzer(a, b);
}

/** Metin aynı mı? (harf/rakam dışındakiler yok sayılır; kısaltılmış "…" metin de eşleşir) */
const yalin = (t) => String(t || '').toLocaleLowerCase('tr').replace(/[^\p{L}\p{N}]+/gu, ' ').trim();
function ayniMetin(a, b) {
  const x = yalin(a);
  const y = yalin(b);
  if (!x || !y) return false;
  if (x === y) return true;
  const kisa = x.length < y.length ? x : y;
  const uzun = x.length < y.length ? y : x;
  return kisa.length >= 40 && uzun.startsWith(kisa);
}

const taze = (liste, now) => (Array.isArray(liste) ? liste : []).filter((e) => e && now - (e.at || 0) < PENCERE_MS);

/** Bu olay bu kitleye son 24 saatte gitti mi? En yeni kaydı döner (yoksa null). */
function gittiMi(liste, { id = '', basliklar = [] } = {}, kime = [], now = Date.now()) {
  const adlar = basliklar.filter(Boolean);
  return [...taze(liste, now)].reverse().find((e) => (e.kime || []).some((k) => kime.includes(k))
    && ((id && e.id === id) || adlar.some((b) => ayniOlay(b, e.t) || ayniOlay(b, e.a)))) || null;
}

/** Mesajdan hafıza kaydı. `ham`: yayıncı başlığı (metin yapay zekâ başlığıyla değişmiş olabilir). */
function kayit(m, { now = Date.now(), tur = '', ham = '', story = null, anahtar = '', denetli = false } = {}) {
  const d = m.data || {};
  return {
    id: d.article_id || '', t: String(ham || d.title || '').slice(0, 160),
    // Biçimlenmiş mesajda başlık üst satırdadır (src/bildirim-metni.js); özet `o` alanında, tekrar denetimi ona da bakar
    a: String((m.haber && m.haber.baslik) || (m.notification || {}).body || '').split('\n')[0].slice(0, 160),
    ...(m.haber && m.haber.ozet ? { o: m.haber.ozet.slice(0, 260) } : {}),
    at: now, kime: m.kime || kimeOf(m), tur, anahtar, ...(anahtar ? {} : { hedef: m.condition || '' }), ...(denetli ? { d: 1 } : {}),
    n: story ? (story.srcs || []).length : 0, lvl: Number(d.level) || 0, dev: story ? (story.dev || []).slice(0, 12) : [],
  };
}

/** Saf: bu kayıt gönderilebilir mi? ('' = evet, dolu = engel nedeni) */
function engel(liste, k, now = Date.now()) {
  const l = taze(liste, now);
  if (k.anahtar) return l.some((e) => e.anahtar === k.anahtar) ? 'bu bülten gönderildi' : '';
  const ayni = l.filter((e) => (e.kime || []).some((x) => k.kime.includes(x)));
  if (ayni.some((e) => ayniMetin(e.a, k.a))) return 'aynı metin 24 saat içinde gitti';
  // Denetlenmiş devam bildirimi (src/devam.js): sınırları orada; burada yalnız aynı metin ve ikinci düzeltme engellenir
  if (k.d) return k.tur === 'duzeltme' && l.some((e) => e.tur === 'duzeltme' && e.id === k.id) ? 'düzeltme gönderildi' : '';
  const { yeniBilgi } = require('./bildirim-metni');
  const metin = (e) => `${e.a || ''}. ${e.o || ''}`;
  if (k.tur === 'gelisme') { // gerçek gelişme: yeni bir rakam ya da ad taşıyorsa gider (özeti saklanmamış eski kayıtta metin farkı yeter)
    const e = [...ayni].reverse().find((x) => (k.id && x.id === k.id) || ayniOlay(k.a, x.a));
    return e && e.o && k.o && yeniBilgi(metin(k), metin(e)) < 1 ? 'yeni bilgi yok' : '';
  }
  if (gittiMi(l, { id: k.id, basliklar: [k.t, k.a] }, k.kime, now)) return 'aynı olay 24 saat içinde gitti';
  // Başlıklar farklı ama özetler aynı olayı anlatıyor (375 haberde 6 kez): belirgin yeni bilgi yoksa tekrar sayılır
  if (k.o && ayni.some((e) => e.o && ayniOlay(k.o, e.o) && yeniBilgi(metin(k), metin(e)) < 3)) return 'aynı olay 24 saat içinde gitti (özet)';
  return '';
}

async function oku(db, now = Date.now()) {
  try { return taze(((await db.doc(BELGE).get()).data() || {}).liste, now); } catch { return []; }
}

const islem = (db, f) => (typeof db.runTransaction === 'function'
  ? db.runTransaction(f) : f({ get: (r) => r.get(), set: (r, v, o) => r.set(v, o) }));

/**
 * Göndermeden hemen önce: kayıtlar tek işlemde sahiplenilir. İki iş aynı anda çalışsa da haber bir kez gider.
 * @returns {Promise<string[]>} her kayıt için engel nedeni ('' = gönder)
 */
async function sahiplen(db, kayitlar, now = Date.now()) {
  return islem(db, async (tx) => {
    const ref = db.doc(BELGE);
    const liste = taze(((await tx.get(ref)).data() || {}).liste, now);
    const sonuc = [];
    for (const k of kayitlar) {
      const neden = engel(liste, k, now);
      sonuc.push(neden);
      if (!neden) liste.push(k);
    }
    if (sonuc.some((n) => !n)) tx.set(ref, { liste: liste.slice(-AZAMI), updated_at: now });
    return sonuc;
  });
}

/** Gönderim hiç yapılamadıysa (ağ hatası) sahiplenme geri alınır; sonraki tur yeniden dener. */
async function birak(db, kayitlar) {
  const anahtar = (k) => `${k.at}|${k.id}|${k.anahtar}|${(k.kime || []).join()}`;
  const sil = new Set(kayitlar.map(anahtar));
  return islem(db, async (tx) => {
    const ref = db.doc(BELGE);
    const liste = ((await tx.get(ref)).data() || {}).liste || [];
    tx.set(ref, { liste: liste.filter((k) => !sil.has(anahtar(k))), updated_at: Date.now() });
  });
}

module.exports = { PENCERE_MS, BELGE, kimeOf, ayniOlay, ayniMetin, gittiMi, kayit, engel, oku, sahiplen, birak };
