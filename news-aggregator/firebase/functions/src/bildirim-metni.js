'use strict';

/**
 * BİLDİRİM METNİ (25 Aralık 2026, sahibin isteği): üst satır haberin başlığı, altında 1–2 cümle özet, sonra kaynak.
 * Emoji, "ÖNEMLİ GELİŞME" ve "N kaynakta" yazılmaz. Gerçek son dakikada üst satır "SON DAKİKA", altında başlık ve özet.
 *
 * Tetikleyen örnek: "⚡ ÖNEMLİ GELİŞME / Kupada son 16 turu kuraları çekildi / 4 kaynakta" — hangi kupa, kim kiminle
 * eşleşti yazmıyordu; haberin özeti de "takımların rakipleri belirlendi" diyordu. Böyle içi boş özet bildirilmez.
 */

const { fold } = require('./quiet-hours');

const OZET_AZAMI = 220;

const cumleler = (t) => (String(t || '').replace(/\s+/g, ' ').trim()
  // "Prof. Dr. Ali", "3. Lig", "T.C." cümle sonu değildir
  .replace(/\b(Prof|Doç|Dr|Av|St|No|vb|vs|T\.C|[A-ZÇĞİÖŞÜ]|\d{1,3})\.(?=\s)/gu, '$1\u0001')
  .match(/[^.!?…]+(?:[.!?…]+(?=\s|$)|[.!?…](?=\S)[^.!?…]*)*[.!?…]*/gu) || [])
  .map((c) => c.replace(/\u0001/g, '.').trim()).filter(Boolean);

/** Bildirim gövdesi: özetin ilk 1–2 tam cümlesi. Cümle ortasından kesilmez; ilk cümle uzunsa tek başına kalır. */
function kisaOzet(metin, azami = OZET_AZAMI) {
  const c = cumleler(metin);
  if (!c.length) return '';
  return c[1] && c[0].length + 1 + c[1].length <= azami ? `${c[0]} ${c[1]}` : c[0];
}

const kok = (w) => fold(w).replace(/['’].*$/, '').replace(/[^a-z0-9]/g, '').slice(0, 5);

/** Somut bilgi: rakamlar ve cümle başında olmayan özel adlar (kök hâliyle). */
function somut(metin) {
  const s = new Set();
  for (const c of cumleler(metin)) {
    c.split(/\s+/).forEach((w, i) => {
      const y = w.replace(/^[^\p{L}\p{N}]+/u, '');
      if (/\d/.test(y)) s.add((y.match(/\d+(?:[.,]\d+)*/) || [''])[0]);
      else if (/^\p{Lu}/u.test(y) && (i > 0 || /['’]/.test(y)) && kok(y).length >= 2) s.add(kok(y));
    });
  }
  // Yazıyla sayı da somuttur ("sekiz kat"); "bir" ve "iki" sayılmaz
  for (const w of fold(metin).split(/[^a-z]+/)) if (/^(uc|dort|bes|alti|yedi|sekiz|dokuz|on|yirmi|otuz|kirk|elli|yuz|bin)$/.test(w)) s.add(w);
  // Cümle başındaki özel ad: "Volvo, …" / "İran, …" (virgülle ayrılmış özne)
  for (const c of cumleler(metin)) { const m = /^(\p{Lu}[\p{L}]+),/u.exec(c); if (m) s.add(kok(m[1])); }
  s.delete('');
  return s;
}

const MUGLAK = /\b(isim|isimler|ismi) (?!hakk)|\b(ust duzey|onemli|resmi|ilgili|yeni) bir (makam|isim|kurum|aciklama|karar|surec|gelisme|asama)|\bcesitli (konu|baslik|alan)|\bilgili (duyuru|karar|makam|kurum)|\bsoz konusu\b/;

/**
 * Özet okura başlığın üstüne bir şey söylüyor mu? Saf. '' = evet, dolu = neden bildirilmeyeceği.
 *  - Hiç rakam/özel ad yoksa ve başlık da somut değilse: kim, nerede, ne kadar belli değil ("Takımların rakipleri belirlendi").
 *  - Başlıktaki kelimeler dışında çok az yeni kelime varsa: tekrar.
 */
function bosOzet(ozet, baslik) {
  const o = String(ozet || '').trim();
  if (!o) return 'özet yok';
  const s = somut(o);
  if (!s.size) return 'somut bilgi yok';
  const b = new Set(String(baslik || '').split(/\s+/).map(kok).filter((x) => x.length >= 2));
  const yeni = new Set(o.split(/\s+/).map(kok).filter((x) => x.length >= 3 && !b.has(x)));
  if (yeni.size < 4) return 'başlığın tekrarı';
  // Başlığa rakam/ad eklemiyor, üstelik "görevi bırakan isim", "üst düzey bir makam" gibi adını vermeden anlatıyor
  if (yeniBilgi(o, baslik) < 1 && MUGLAK.test(fold(o))) return 'adını vermeden anlatıyor';
  return '';
}

/** Yeni metin öncekinin üstüne kaç somut bilgi (rakam, özel ad) ekliyor? */
function yeniBilgi(yeni, eski) {
  const e = new Set([...somut(eski), ...String(eski || '').split(/\s+/).map(kok)]);
  return [...somut(yeni)].filter((x) => !e.has(x)).length;
}

const BULTEN = /Bülteni$/u;

/**
 * Mesajı son biçimine getirir (saf). `a`: haberin articles belgesi (yoksa yalnız başlık ve kaynak kalır).
 * İç etiket (SON DAKİKA / ÖNEMLİ GELİŞME / … Bülteni / kategori adı) → başlık öneki ya da hiç.
 */
function bicimle(m, a, { sonDakika = 'SON DAKİKA' } = {}) {
  const n = m.notification || {};
  const satir = String(n.body || '').split('\n');
  const uzunBaslik = String((a && a.ai_title) || '').trim() || satir[0];
  const baslik = String((a && a.bildirim_baslik) || '').trim() || uzunBaslik;
  const ham = kisaOzet(a && a.brief && a.brief.text);
  const ozet = bosOzet(ham, uzunBaslik) ? '' : ham;
  // Telefonda üst satır tek satırdır (~42 karakter). Son dakikada etiket oraya, haberin tam başlığı hemen altına yazılır;
  // bülten adı da üst satırı yemesin diye kaynak satırının başına gider.
  const sd = n.title === sonDakika;
  const alt = [BULTEN.test(n.title || '') ? n.title : '', ...satir.slice(1)].filter(Boolean).join(' · ');
  return { ...m, haber: { baslik: uzunBaslik, ozet },
    notification: { ...n, title: sd ? sonDakika : baslik, body: [sd ? uzunBaslik : '', ozet, alt].filter(Boolean).join('\n') } };
}

/** Haber belgesi (tur içinde bir kez okunur). Okunamazsa null. */
async function haberOku(db, id, cache = new Map()) {
  if (!cache.has(id)) {
    let d = null;
    try { d = (await db.doc(`articles/${id}`).get()).data() || {}; } catch { /* okunamadı */ }
    cache.set(id, d);
  }
  return cache.get(id);
}

/**
 * Özeti henüz yazılmamış ya da içi boş olduğu için bildirilmeyecek haberler. Son dakika beklemez.
 * Haber belgesi okunamadıysa (ağ hatası) engel sayılmaz: bildirim başlık ve kaynakla gider.
 * @returns {Promise<{id: string, t: string, neden: string}[]>}
 */
async function bosHaberler(db, messages, { cache = new Map(), sonDakika = 'SON DAKİKA' } = {}) {
  const out = [];
  for (const m of messages) {
    const id = (m.data || {}).article_id;
    if (!id || (m.notification || {}).title === sonDakika) continue;
    const a = await haberOku(db, id, cache);
    if (!a) continue;
    const baslik = a.ai_title || (m.data || {}).title || '';
    const neden = bosOzet(kisaOzet(a.brief && a.brief.text), baslik);
    if (neden) out.push({ id, t: String(baslik).slice(0, 120), neden });
  }
  return out;
}

module.exports = { yeniBilgi, bicimle, haberOku, bosHaberler, OZET_AZAMI, cumleler, kisaOzet, somut, bosOzet };
