'use strict';

/**
 * Editör özeti (uygulamanın kendi içeriği): aynı olayı veren yayıncıların başlıklarından, yapay zekâ editörünün
 * KENDİ CÜMLELERİYLE yazdığı kısa özet + en fazla 3 ana nokta + "neden önemli". Haber detay ekranında yayıncı metni
 * yerine bu gösterilir; yayıncının sitesi yalnızca "Kaynağa git" ile açılır (Apple 4.2.2: web tarayıcısı değil).
 *
 * Telif güvenliği (kodla garanti):
 *  - Girdi yalnızca başlıklar + RSS'teki kısa açıklama (≤140 karakter); tam metin hiç okunmaz.
 *  - Yayıncı başlığı/özetinden art arda 6 gerçek kelime kopya → o alan atılır (özetse tümü atılır).
 *  - Girdide olmayan rakam → alan atılır (uydurma bilgi yok). Emoji, bağlantı, ünlem yok.
 *  - Kaynak adları belgede kalır; uygulama her özette "N yayıncının haberlerinden derlendi" ve kaynak listesini gösterir.
 * Ücretsiz: Gemini ücretsiz katmanı (görev "dosya", düşük öncelik payı); günde en fazla `app_meta/ai.brief_daily`
 * (vars. 60) özet, turda en fazla 3. Kota/yoğunlukta özet yazılmaz, uygulama kod tabanlı "olgular" kutusunu gösterir.
 * Belge: articles/{id}.brief (aynı olaydaki tüm haber belgelerine). Durum: notify_state/brief.
 */

const { fold } = require('./quiet-hours');

const PER_TICK = 3;
const DAILY_DEFAULT = 60;
const MAX_AGE_MS = 12 * 3_600_000;
const REBRIEF_MS = 3 * 3_600_000;

const SCHEMA = {
  type: 'OBJECT',
  properties: {
    ozet: { type: 'STRING' },
    noktalar: { type: 'ARRAY', items: { type: 'STRING' } },
    neden: { type: 'STRING' },
  },
  required: ['ozet', 'noktalar', 'neden'],
};

const dayOf = (ms) => new Date(ms + 3 * 3_600_000).toISOString().slice(0, 10);

/** Özet yazılacak hikâyeler (saf fonksiyon): 2+ yayıncı, son 12 saat, önem sırası; daha önce özetlenmişse yalnız gelişince. */
function pickStories(stories = [], done = {}, { now = Date.now(), n = PER_TICK } = {}) {
  const guard = require('./guard');
  return stories
    .filter((s) => (s.srcs || []).length >= 2 && now - (s.last_ms || s.first_ms || 0) <= MAX_AGE_MS)
    .filter((s) => !guard.blockReason(s, now))
    .filter((s) => {
      const d = done[s.id];
      if (!d) return true;
      // Yeniden özet: en az 2 yeni yayıncı ve son özetten 3 saat sonra (gelişme)
      return (s.srcs.length - (d.n || 0) >= 2) && now - (d.at || 0) >= REBRIEF_MS;
    })
    .sort((a, b) => (b.onem || 0) - (a.onem || 0) || b.srcs.length - a.srcs.length || (b.last_ms || 0) - (a.last_ms || 0))
    .slice(0, n);
}

/** İstem (saf fonksiyon). Yalnız başlıklar + kısa açıklama. */
function buildPrompt(story) {
  const items = require('./importance').storyItems(story).filter((i) => !i.w);
  const lines = items.map((i) => `- ${i.s}: ${i.t}`);
  return [
    require('./editor').preamble({ formal: true }),
    'Aşağıda AYNI olayı veren yayıncıların başlıkları var. Bu olayı okura KENDİ CÜMLELERİNLE anlat.',
    'Kurallar:',
    '1) ozet: 2-3 cümle, en fazla 420 karakter. Tarafsız, sade, haber dili. Olayın ne olduğunu, nerede/kimin ilgili olduğunu söyle.',
    '2) noktalar: en fazla 3 kısa madde (her biri en fazla 120 karakter); başlıklarda geçen farklı ayrıntıları topla. Yoksa boş liste.',
    '3) neden: tek cümle, en fazla 160 karakter: bu gelişme okuru neden ilgilendiriyor (kimi etkiler). Abartma, tahmin yürütme.',
    '4) YALNIZCA verilen bilgileri kullan. Verilmeyen rakam, isim, yer, tarih EKLEME. Kaynaklar farklı rakam veriyorsa ikisini de "kaynaklara göre" diye yaz.',
    '5) Yayıncı cümlelerini KOPYALAMA: hiçbir başlıktan art arda 5 kelimeden fazlasını aynen alma. Başlıktaki kelime',
    '   sırasını izleme; olayı farklı cümle yapısı ve farklı fiillerle anlat (özne/yüklem yerini değiştir, eş anlamlı kullan).',
    '   Örnek başlık: "Merkez Bankası politika faizini yüzde 40 seviyesinde sabit tuttu"',
    '   KÖTÜ (kopya): "Merkez Bankası politika faizini yüzde 40 seviyesinde sabit tuttu ve piyasalar..."',
    '   İYİ: "Politika faizinde değişiklik olmadı; oran yüzde 40\'ta kaldı. Karar, Merkez Bankası\'nın toplantısında alındı."',
    '6) Emoji, ünlem, bağlantı, etiket yok. "İddia" ise iddia olduğunu belirt.',
    '',
    `Olay: ${story.title}`,
    story.sum ? `Kısa açıklama (${story.source || (story.srcs || [])[0] || 'yayıncı'}): ${story.sum}` : '',
    'Başlıklar:',
    ...lines,
    '',
    'Yalnızca JSON döndür: {"ozet":"...","noktalar":["..."],"neden":"..."}',
  ].filter((x) => x !== '').join('\n');
}

/** Metinde yayıncılardan aynen alınmış ilk 6 kelimelik dizi (yoksa ''). flood.copied ile aynı kelime kuralı. */
function copiedPhrase(text, sources = []) {
  const w = (x) => String(x || '').split(/\s+/).map((y) => ({ raw: y, k: fold(y).replace(/[^a-z0-9]/g, '') })).filter((y) => y.k && !/^\d+$/.test(y.k));
  const a = w(text);
  for (const src of sources) {
    const b = ` ${w(src).map((y) => y.k).join(' ')} `;
    for (let i = 0; i + 6 <= a.length; i++) {
      if (b.includes(` ${a.slice(i, i + 6).map((y) => y.k).join(' ')} `)) return a.slice(i, i + 6).map((y) => y.raw).join(' ');
    }
  }
  return '';
}

/** Kopyaya takılan özet için tek seferlik yeniden yazma istemi (saf fonksiyon). */
function rewritePrompt(story, ai, phrases = []) {
  return [
    buildPrompt(story),
    '',
    'ÖNCEKİ YANITIN REDDEDİLDİ: yayıncı başlığından kelimesi kelimesine alınmış ifade(ler) içeriyordu:',
    ...phrases.map((p) => `- "${p}"`),
    'Aynı bilgiyi TAMAMEN farklı cümle yapısıyla yeniden yaz. Bu ifadeleri ve başlıkların kelime sırasını kullanma.',
    `Önceki özetin: ${String((ai && ai.ozet) || '').slice(0, 500)}`,
  ].join('\n');
}

const numbers = (t) => (String(t || '').match(/\d+(?:[.,]\d+)?/g) || []).map((x) => x.replace(',', '.'));

/**
 * Yapay zekâ çıktısını doğrular (saf fonksiyon). Kopya / girdide olmayan rakam / emoji / bağlantı içeren alan atılır.
 * @returns {{brief: object|null, dropped: string[]}}
 */
function validate(ai, story) {
  const dropped = [];
  if (!ai || typeof ai !== 'object') return { brief: null, dropped: ['JSON yok'] };
  const { copied } = require('./flood');
  const items = require('./importance').storyItems(story);
  const sources = [story.title, story.sum, ...items.map((i) => i.t)].filter(Boolean);
  const inputNums = new Set(numbers(sources.join(' ')));
  const clean = (t, max) => String(t || '').replace(/\s+/g, ' ').replace(/[!]+/g, '.').trim().slice(0, max);
  const bad = (t, label) => {
    if (!t) return 'boş';
    if (/\p{Extended_Pictographic}/u.test(t)) return 'emoji';
    if (/https?:\/\/|www\.|\.com\b|\.tr\b/i.test(t)) return 'bağlantı';
    if (sources.some((s) => copied(t, s))) return 'kopya';
    const extra = numbers(t).filter((x) => !inputNums.has(x));
    if (extra.length) return `girdide olmayan rakam (${extra.join(', ')})`;
    if (/\b(ozkan|patron|taslak|json)\b/.test(fold(t))) return 'iç yazışma';
    return label ? '' : '';
  };
  const ozet = clean(ai.ozet, 480);
  const why = bad(ozet, 'ozet');
  if (why || ozet.length < 60) return { brief: null, dropped: [`özet: ${why || 'çok kısa'}`] };
  const points = [];
  for (const p of (Array.isArray(ai.noktalar) ? ai.noktalar : []).slice(0, 3)) {
    const c = clean(p, 140).replace(/^[-•*\d.)\s]+/, '');
    const w = bad(c, 'nokta');
    if (w) { dropped.push(`nokta: ${w}`); continue; }
    if (fold(ozet).includes(fold(c))) continue; // özetin aynısı
    points.push(c);
  }
  let neden = clean(ai.neden, 180);
  const wn = bad(neden, 'neden');
  if (wn) { dropped.push(`neden: ${wn}`); neden = ''; }
  return { brief: { text: ozet, points, why: neden }, dropped };
}

/** Bir tur: en fazla 3 hikâyeye özet yazar. */
async function runBriefs(db, { now = Date.now(), generate, max } = {}) {
  const cfg = (await db.doc('app_meta/ai').get()).data() || {};
  if (cfg.briefs === false) return { status: 'kapalı' };
  const stRef = db.doc('notify_state/brief');
  const st = (await stRef.get()).data() || {};
  const day = dayOf(now);
  const count = st.day === day ? st.count || 0 : 0;
  const limit = Number(cfg.brief_daily) || DAILY_DEFAULT;
  if (count >= limit) return { status: 'günlük sınır', count };
  const news = (await db.doc('notify_state/news').get()).data() || {};
  const done = { ...(st.done || {}) };
  const picks = pickStories(news.stories || [], done, { now, n: Math.min(max || PER_TICK, limit - count) });
  if (!picks.length) return { status: 'yok' };
  const gem = require('./gemini');
  const gen = generate || (async (p) => gem.generate(p, { config: await gem.loadAiConfig(db), maxOutputTokens: 2048, timeoutMs: 25_000, json: true, schema: SCHEMA, temperature: 0.3, db, role: 'dosya', now }));
  const { Timestamp } = require('firebase-admin/firestore');
  const out = [];
  let used = 0;
  for (const story of picks) {
    const r = await gen(buildPrompt(story));
    used += 1;
    if (!r || !r.text) {
      out.push({ id: story.id, status: `yapay zekâ yok: ${String((r && r.error) || '').slice(0, 120)}` });
      if (/kota koruması|devre kesici|tüm modeller/.test(String(r && r.error))) break; // bu tur yeniden deneme yok
      continue;
    }
    let ai = null;
    try {
      const raw = String(r.text).replace(/```(?:json)?/gi, '');
      ai = JSON.parse(raw.slice(raw.indexOf('{'), raw.lastIndexOf('}') + 1));
    } catch { ai = null; }
    let { brief, dropped } = validate(ai, story);
    // Kopyaya takıldıysa bir kez "daha özgün yaz" denenir (aynı turda; günlük sayaca eklenir)
    if (!brief && ai && dropped.some((d) => /kopya/.test(d)) && used < picks.length + PER_TICK && count + used < limit) {
      const items0 = require('./importance').storyItems(story);
      const srcs = [story.title, story.sum, ...items0.map((i) => i.t)].filter(Boolean);
      const phrases = [ai.ozet, ...(Array.isArray(ai.noktalar) ? ai.noktalar : []), ai.neden].map((t) => copiedPhrase(t, srcs)).filter(Boolean);
      const r2 = await gen(rewritePrompt(story, ai, [...new Set(phrases)]));
      used += 1;
      let ai2 = null;
      try {
        const raw2 = String((r2 && r2.text) || '').replace(/```(?:json)?/gi, '');
        ai2 = JSON.parse(raw2.slice(raw2.indexOf('{'), raw2.lastIndexOf('}') + 1));
      } catch { ai2 = null; }
      const v2 = validate(ai2, story);
      if (v2.brief) { brief = v2.brief; dropped = [...dropped.map((d) => `ilk: ${d}`), 'yeniden yazıldı', ...v2.dropped]; if (r2.model) r.model = r2.model; }
      else dropped = [...dropped, `yeniden yazım: ${v2.dropped.join('; ') || 'yanıt yok'}`];
    }
    // Başarısız da olsa kayıt: aynı hikâye 3 saat boyunca yeniden denenmez (kota israfı yok)
    done[story.id] = { n: story.srcs.length, at: now, ok: Boolean(brief) };
    if (!brief) { out.push({ id: story.id, status: 'atıldı', dropped }); continue; }
    const items = require('./importance').storyItems(story).filter((i) => !i.w);
    const ids = [...new Set([story.id, ...items.map((i) => i.id)])];
    const doc = { ...brief, n: story.srcs.length, srcs: story.srcs.slice(0, 8), at: Timestamp.fromMillis(now), model: r.model || '', ai: true };
    await Promise.allSettled(ids.map((id) => db.doc(`articles/${id}`).update({ brief: doc })));
    out.push({ id: story.id, status: 'yazıldı', ids: ids.length, dropped });
  }
  // Durum: eski kayıtlar budanır (en fazla 400)
  const entries = Object.entries(done).sort((a, b) => (b[1].at || 0) - (a[1].at || 0)).slice(0, 400);
  const written = out.filter((o) => o.status === 'yazıldı').length;
  await stRef.set({
    day, count: count + used, written: (st.day === day ? st.written || 0 : 0) + written, done: Object.fromEntries(entries),
    last_at: now, last: out.map((o) => `${o.status}${o.dropped && o.dropped.length ? ` (${o.dropped.join('; ')})` : ''}`).join(' | ').slice(0, 400),
  });
  return { status: 'tamam', out };
}

module.exports = { pickStories, buildPrompt, rewritePrompt, copiedPhrase, validate, runBriefs, SCHEMA, PER_TICK, DAILY_DEFAULT };
