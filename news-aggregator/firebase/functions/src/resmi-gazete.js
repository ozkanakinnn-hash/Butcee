'use strict';

/**
 * Resmi Gazete (Aralık 2026): günün fihristi (https://www.resmigazete.gov.tr/eskiler/YYYY/MM/YYYYMMDD.htm) okunur,
 * haber niteliği taşıyan kararlar (vatandaşı doğrudan ilgilendiren: ücret, vergi/harç, zam, af, sınav, tatil, düzenleme,
 * üst düzey atama…) yapay zekâ editörüyle seçilir ve X'te "RESMÎ GAZETE |" ile paylaşılır.
 *  - Her gün 07:30 TSİ sonrası bir kez okunur; seçilenler kuyruğa alınır, her turda (5 dk) bir tanesi gönderilir (en çok 3/gün).
 *  - İlan bölümü alınmaz. Yapay zekâ yanıt vermezse kural tabanlı seçim (anahtar sözcükler).
 *  - Kamu belgesi: başlık ve özet kendi cümlemizle; bağlantı ana gönderide yok. Ayar: x_resmi_gazete=false → kapalı.
 */

const { Timestamp } = require('firebase-admin/firestore');

const BASE = 'https://www.resmigazete.gov.tr/eskiler';
const UA = 'Mozilla/5.0 (compatible; HaberAkisi/1.0; +https://haberakisiapp.web.app)';
const MAX_GUNLUK = 3;

const ist = (ms) => {
  const p = Object.fromEntries(new Intl.DateTimeFormat('en-CA', { timeZone: 'Europe/Istanbul', year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
    .formatToParts(new Date(ms)).map((x) => [x.type, x.value]));
  return { y: p.year, m: p.month, d: p.day, h: Number(p.hour), min: Number(p.minute), key: `${p.year}${p.month}${p.day}` };
};
const fihristUrl = (ms) => { const t = ist(ms); return `${BASE}/${t.y}/${t.m}/${t.key}.htm`; };

const decode = (s) => String(s || '')
  .replace(/&nbsp;/g, ' ').replace(/&amp;/g, '&').replace(/&quot;/g, '"').replace(/&#39;|&rsquo;|&lsquo;/g, "'")
  .replace(/&#(\d+);/g, (_, n) => String.fromCharCode(Number(n))).replace(/&[a-z]+;/g, ' ');
const clean = (s) => decode(String(s || '').replace(/<[^>]+>/g, ' ')).replace(/\s+/g, ' ').replace(/^[\s–—-]+/, '').trim();
/** Resmi Gazete sayfaları Windows-1254 (Türkçe) kodludur; UTF-8 ise olduğu gibi. */
function decodeHtml(buf, contentType = '') {
  const head = buf.subarray(0, 2000).toString('latin1');
  const enc = /utf-8/i.test(contentType) || /charset=["']?utf-8/i.test(head) ? 'utf-8' : 'windows-1254';
  try { return new TextDecoder(enc).decode(buf); } catch { return buf.toString('utf8'); }
}
const isHeading = (t) => t.length >= 5 && t.length <= 80 && !/[a-zçğıöşü]/.test(t) && /[A-ZÇĞİÖŞÜ]{4,}/.test(t);

/**
 * Saf fonksiyon: fihrist HTML'i → [{ bolum, baslik, url }]. Bölüm başlıkları (BÜYÜK HARF) izlenir; İLAN bölümü atlanır.
 */
function parseFihrist(html, url = '') {
  const out = [];
  let bolum = '';
  const re = /<a\b[^>]*href="([^"]+)"[^>]*>([\s\S]*?)<\/a>|>([^<>]{5,120})</g;
  let m;
  while ((m = re.exec(String(html || '')))) {
    if (m[3] !== undefined) {
      const t = clean(m[3]);
      if (isHeading(t)) bolum = t;
      continue;
    }
    const href = m[1];
    const baslik = clean(m[2]);
    if (!/\d{8}-\d+[a-z]?\.(htm|pdf)$/i.test(href) || baslik.length < 12) continue;
    if (/İL[AÂ]N/.test(bolum)) continue; // "İLÂN BÖLÜMÜ"
    const abs = /^https?:/.test(href) ? href : url ? new URL(href, url).toString() : href;
    if (!out.some((x) => x.url === abs)) out.push({ bolum, baslik: baslik.slice(0, 300), url: abs });
  }
  return out;
}

// Kural tabanlı haber değeri (yapay zekâ yoksa): vatandaşı doğrudan ilgilendiren konular önce
const ONEMLI = /asgari|ücret|maaş|vergi|harç|zam|tarife|af\b|affı|emekli|sınav|tatil|öğrenci|kredi|faiz|gümrük|ithalat|ihracat|elektrik|doğal ?gaz|akaryakıt|konut|kira|trafik|ehliyet|pasaport|sağlık|ilaç|asker|bedelli|seçim|kanun|olağanüstü|deprem|afet/i;
const ATAMA = /atama kararı|büyükelçi|vali|rektör|genel müdür/i;
function kuralSec(items) {
  return items
    .map((it, i) => ({ i, puan: (ONEMLI.test(it.baslik) ? 2 : 0) + (/KANUN|CUMHURBAŞKANI KARAR/.test(it.bolum) ? 1 : 0) + (ATAMA.test(it.baslik) ? 0.5 : 0) }))
    .filter((x) => x.puan >= 2)
    .sort((a, b) => b.puan - a.puan)
    .slice(0, MAX_GUNLUK)
    .map((x) => ({ i: x.i, baslik: items[x.i].baslik.slice(0, 110), ozet: '', etiket: '' }));
}

const SCHEMA = {
  type: 'OBJECT',
  properties: {
    secilenler: {
      type: 'ARRAY',
      items: { type: 'OBJECT', properties: { i: { type: 'INTEGER' }, baslik: { type: 'STRING' }, ozet: { type: 'STRING' }, etiket: { type: 'STRING' }, gorsel: { type: 'STRING' } }, required: ['i', 'baslik', 'ozet'] },
    },
  },
  required: ['secilenler'],
};

function buildPrompt(items, tarih) {
  return [
    `Sen bir haber editörüsün. Aşağıda ${tarih} tarihli Resmi Gazete'nin içindekiler listesi var (numara, bölüm, başlık).`,
    `HABER NİTELİĞİ taşıyan en fazla ${MAX_GUNLUK} kararı seç: vatandaşı doğrudan ilgilendiren (ücret, vergi/harç, zam/tarife,`,
    'af, sınav, tatil, kredi/faiz, gümrük, trafik, sağlık, eğitim), geniş kitleyi etkileyen düzenleme, kanun ya da çok üst düzey',
    'atama. Sıradan teknik yönetmelik, üniversite iç yönetmeliği, kurum içi atama, ilan seçme. Uygun yoksa boş liste döndür.',
    'Her seçilen için: "baslik" ÖZGÜN ve sade haber başlığı (en çok 100 karakter, emoji/ünlem yok, "Resmi Gazete" yazma);',
    '"ozet" kararın ne getirdiğini anlatan TEK cümle (en çok 180 karakter, yalnız başlıktan çıkarılabilen bilgi, uydurma yok);',
    '"etiket" konuya özgü 1 hashtag (ör. #vergi, #asgariücret); "gorsel" kart fotoğrafı için 2-3 İNGİLİZCE kelime (kişisiz).',
    'Yalnızca JSON döndür: {"secilenler":[{"i":0,"baslik":"...","ozet":"...","etiket":"#...","gorsel":"..."}]}',
    '',
    ...items.map((it, i) => `${i}. [${it.bolum || '-'}] ${it.baslik}`),
  ].join('\n');
}

function parseSecim(text, items) {
  try {
    const raw = String(text || '').replace(/```(?:json)?/gi, '');
    const j = JSON.parse(raw.slice(raw.indexOf('{'), raw.lastIndexOf('}') + 1));
    return (j.secilenler || [])
      .filter((s) => Number.isInteger(s.i) && items[s.i] && String(s.baslik || '').trim().length >= 10)
      .slice(0, MAX_GUNLUK)
      .map((s) => ({ i: s.i, baslik: String(s.baslik).trim().slice(0, 110), ozet: String(s.ozet || '').trim().slice(0, 200),
        etiket: /^#[\p{L}\p{N}_]{2,30}$/u.test(String(s.etiket || '').trim()) ? String(s.etiket).trim() : '', gorsel: String(s.gorsel || '').replace(/[^\p{L}\p{N} ]/gu, ' ').trim().slice(0, 40) }));
  } catch {
    return null;
  }
}

/** X metni (saf): "RESMÎ GAZETE | başlık" + özet + etiketler, ≤ 280. */
function rgXText(s) {
  const tags = ['#ResmiGazete', s.etiket].filter(Boolean).join(' ');
  const head = `RESMÎ GAZETE | ${s.baslik}`;
  const room = 280 - head.length - tags.length - 4;
  const oz = s.ozet && room > 40 ? `\n\n${s.ozet.length <= room ? s.ozet : `${s.ozet.slice(0, room - 1).trimEnd()}…`}` : '';
  return `${head}${oz}\n\n${tags}`;
}

async function runResmiGazete(db, { now = Date.now(), fetchImpl = fetch, generate, send } = {}) {
  const config = (await db.doc('app_meta/social').get()).data() || {};
  if (config.x_resmi_gazete === false) return { status: 'kapalı' };
  if (config.enabled !== true || config.x_enabled !== true) return { status: 'X kapalı' };
  const t = ist(now);
  if (t.h < 7 || (t.h === 7 && t.min < 30)) return { status: 'bekle' };
  const ref = db.doc('notify_state/resmi_gazete');
  const st = (await ref.get()).data() || {};

  // 1) Günün fihristi bir kez okunur (hata olursa sonraki turda yeniden; günde en çok 6 deneme)
  if (st.gun !== t.key) {
    if (st.deneme_gun === t.key && (st.deneme || 0) >= 6) return { status: 'okunamadı' };
    const url = fihristUrl(now);
    let items = [];
    try {
      const res = await fetchImpl(url, { headers: { 'User-Agent': UA }, signal: AbortSignal.timeout(20_000) });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      items = parseFihrist(decodeHtml(Buffer.from(await res.arrayBuffer()), res.headers && res.headers.get ? res.headers.get('content-type') : ''), url);
    } catch (err) {
      await ref.set({ deneme_gun: t.key, deneme: (st.deneme_gun === t.key ? st.deneme || 0 : 0) + 1, hata: err.message.slice(0, 160) }, { merge: true });
      return { status: `hata: ${err.message}` };
    }
    let secim = null;
    if (items.length) {
      try {
        const gem = require('./gemini');
        const gen = generate || (async (p) => gem.generate(p, { config: await gem.loadAiConfig(db), json: true, schema: SCHEMA, maxOutputTokens: 2048, timeoutMs: 45_000, db, role: 'resmi', now }));
        const r = await gen(buildPrompt(items.slice(0, 80), `${t.d}.${t.m}.${t.y}`));
        secim = parseSecim(r && r.text, items);
      } catch { secim = null; }
    }
    const secilen = (secim || kuralSec(items)).map((s) => ({ ...s, url: items[s.i].url, kaynak: items[s.i].baslik, bolum: items[s.i].bolum || '' }));
    await ref.set({ gun: t.key, kuyruk: secilen, gonderilen: 0, kalem: items.length, yz: Boolean(secim), deneme: 0 }, { merge: true });
    return { status: 'okundu', kalem: items.length, secilen: secilen.length };
  }

  // 2) Kuyruktan her turda bir tane (en az 20 dk arayla)
  const kuyruk = Array.isArray(st.kuyruk) ? st.kuyruk : [];
  if (!kuyruk.length || (st.gonderilen || 0) >= MAX_GUNLUK || now - (st.son_at || 0) < 20 * 60_000) return { status: 'bekle' };
  const s = kuyruk[0];
  const metin = rgXText(s);
  const rest = { kuyruk: kuyruk.slice(1), gonderilen: (st.gonderilen || 0) + 1, son_at: now };
  if (config.dry_run) {
    await db.collection('social_log').add({ at: Timestamp.fromMillis(now), tur: 'resmi_gazete', dry_run: true, x: metin });
    await ref.set(rest, { merge: true });
    return { status: 'dry_run', metin };
  }
  // Fotoğrafsız Resmî Gazete veri kartı (yeni marka): yalnız fihristte bulunan bilgiler (bölüm, yayım tarihi)
  const bolumAd = String(s.bolum || '').toLocaleLowerCase('tr-TR').replace(/(^|\s)\p{L}/gu, (c) => c.toLocaleUpperCase('tr-TR'));
  const kart = send ? '' : await require('./kart').veriKartUrl({ rozet: 'RESMÎ GAZETE', baslik: s.baslik, sag: `${t.d}.${t.m}.${t.y}`,
    alanlar: [{ ad: 'Yayım tarihi', deger: `${t.d}.${t.m}.${t.y}` }, ...(bolumAd ? [{ ad: 'Bölüm', deger: bolumAd }] : [])],
    alt: 'Kaynak: Resmî Gazete' }, { id: `rg-${t.key}-${s.i}`, now });
  await ref.set(rest, { merge: true }); // hata olsa da aynı karar tekrar denenmez
  try {
    const r = await (send || require('./x-gonder').sendX)(db, config, { tur: 'resmi_gazete', baslik: s.baslik, metin, gorsel_kart: kart, kategori: 'gundem', haber_id: `rg-${t.key}-${s.i}`, link: '' }, { fetchImpl, now });
    await db.collection('social_log').add({ at: Timestamp.fromMillis(now), tur: 'resmi_gazete', title: s.baslik, url: s.url || '', x: metin, via: r.via || '' });
    return { status: 'gönderildi', metin };
  } catch (err) {
    await db.collection('social_log').add({ at: Timestamp.fromMillis(now), tur: 'resmi_gazete', title: s.baslik, errors: [err.message] });
    return { status: `hata: ${err.message}` };
  }
}

module.exports = { decodeHtml, fihristUrl, parseFihrist, kuralSec, buildPrompt, parseSecim, rgXText, runResmiGazete };
