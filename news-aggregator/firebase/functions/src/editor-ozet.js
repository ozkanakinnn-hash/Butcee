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

const PER_TICK = 5;
const DAILY_DEFAULT = 300; // Groq önde, Gemini yedek; saatlik paya bölünür (sabah tükenmesin)
const VERIFY_DEFAULT = 80;
const SITE_MIN_DEFAULT = 30; // app_meta/ai.site_min: web sitesinde listelenecek en düşük doğruluk puanı // app_meta/ai.verify_min: akışa girecek en düşük doğruluk puanı
const MAX_AGE_MS = 12 * 3_600_000;
const REBRIEF_MS = 3 * 3_600_000;

const SCHEMA = {
  type: 'OBJECT',
  properties: {
    ozet: { type: 'STRING' },
    noktalar: { type: 'ARRAY', items: { type: 'STRING' } },
    neden: { type: 'STRING' },
    baslik: { type: 'STRING' },
    gorsel_varlik: { type: 'STRING' },
    gorsel_anahtar: { type: 'STRING' },
  },
  required: ['ozet', 'noktalar', 'neden', 'baslik', 'gorsel_varlik', 'gorsel_anahtar'],
};

const dayOf = (ms) => new Date(ms + 3 * 3_600_000).toISOString().slice(0, 10);

/** Özet yazılacak hikâyeler (saf fonksiyon): 2+ yayıncı, son 12 saat, önem sırası; daha önce özetlenmişse yalnız gelişince. */
/** Hızlı şerit: geniş kitle haberi (asgari ücret, zam, faiz…) ya da acil olay ve 3+ yayıncı → sırada en öne, saatlik paydan muaf. */
function acilHaber(s = {}) {
  const mk = require('./make');
  const t = s.title || '';
  if ((s.srcs || []).length >= 3 && (mk.genisKitle(t) || mk.isOlaganustu(t) || require('./gorsel').hassasOlay(t))) return true;
  // Son dakika adayı (son dakika masasıyla aynı kural: FLAŞ 2+, geniş kitle 3+, her konu 6+ yayıncı) da hızlı şeritte
  return require('./sondakika-temizle').sdAdayi(s);
}

function pickStories(stories = [], done = {}, { now = Date.now(), n = PER_TICK, min = 0 } = {}) {
  const guard = require('./guard');
  const { dogrulukPuani } = require('./puan');
  return stories
    .filter((s) => (s.srcs || []).length >= 2 && now - (s.last_ms || s.first_ms || 0) <= MAX_AGE_MS)
    .filter((s) => !guard.blockReason(s, now))
    .filter((s) => !min || dogrulukPuani(s, { now }).puan >= min)
    .filter((s) => {
      const d = done[s.id];
      if (!d) return true;
      if (min && d.ok && !d.title && !d.v2) return true; // eski (başlıksız) özet: doğrulanınca başlık + görsel için bir kez daha
      // Yeniden özet: en az 2 yeni yayıncı ve son özetten 3 saat sonra (gelişme)
      return (s.srcs.length - (d.n || 0) >= 2) && now - (d.at || 0) >= REBRIEF_MS;
    })
    .sort((a, b) => Number(acilHaber(b)) - Number(acilHaber(a)) || (b.onem || 0) - (a.onem || 0) || b.srcs.length - a.srcs.length || (b.last_ms || 0) - (a.last_ms || 0))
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
    '7) baslik: olayın KENDİ cümlenle yazılmış başlığı, en fazla 80 karakter; yayıncı başlığının aynısı olmasın.',
    '   Açıklama, uyarı, karar ya da iddia haberinde açıklamayı YAPAN kişi ya da kurumu başlıkta ve özetin ilk cümlesinde',
    '   adıyla yaz (ör. "Sağlık Bakanlığı: …", "Bakan Bolat …"); "yetkililer", "yetkili makamlar" gibi belirsiz ifade kullanma.',
    '   Dilbilgisi kusursuz, doğal Türkçe bir haber başlığı olsun (eksik ek, yanlış kelime, anlamsız kısaltma yok). Cümle düzeni:',
    '   yalnız ilk kelime ve özel adlar büyük harfle ("Merkez Bankası faizi sabit tuttu"), Her Kelime Büyük DEĞİL.',
    '8) gorsel_varlik: olaydaki ana yer, kurum ya da kamu kişisinin TÜRKÇE VİKİPEDİ madde adı (ör. "Türkiye Cumhuriyet Merkez Bankası",',
    '   "Sındırgı", "Beşiktaş JK"). Emin değilsen ya da olay genel bir konuysa boş bırak.',
    '9) gorsel_anahtar: olayı TEMSİL eden genel bir fotoğraf için 2-4 İNGİLİZCE arama kelimesi (ör. "gold bars", "snowy street",',
    '   "football stadium", "parliament building"). Kişi adı, kan, yaralı, ceset, silah gibi sert öğeler YAZMA.',
    '   Ölüm, yaralanma, çökme, yangın, patlama, kaza, saldırı ya da afet haberinde BOŞ bırak (stok fotoğraf o olayı göstermez, yanıltır).',
    '',
    `Olay: ${story.title}`,
    story.sum ? `Kısa açıklama (${story.source || (story.srcs || [])[0] || 'yayıncı'}): ${story.sum}` : '',
    'Başlıklar:',
    ...lines,
    '',
    'Yalnızca JSON döndür: {"ozet":"...","noktalar":["..."],"neden":"...","baslik":"...","gorsel_varlik":"...","gorsel_anahtar":"..."}',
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
  let ozet = clean(ai.ozet, 480);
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
  let baslik = require('./text').sentenceCaseTr(clean(ai.baslik, 100).replace(/[.。]+$/, ''), sources);
  // Tık tuzağı başlık yok: ünlem, soru, "işte", "flaş", "merak edilen", "kalem kalem" gibi kalıplar (X'e de gidiyor)
  const tuzak = /[!?]/.test(baslik) || /\b(iste|flas|merak edilen|kalem kalem|son dakika|sok eden|bomba)\b/.test(fold(baslik)) ? 'tık tuzağı' : '';
  const wb = baslik.length < 15 ? 'kısa' : tuzak || bad(baslik, 'baslik');
  if (wb) { if (ai.baslik) dropped.push(`başlık: ${wb}`); baslik = ''; }
  // Açıklama haberinde açıklamayı kimin yaptığı başlıkta ve özette olmalı (24 Aralık: "Sağlık Bakanlığı: …" haberi
  // "Solunum yolu artışı mevsimsel: Salgın durumu yok" başlığıyla, özette "yetkili makamlar" diye çıktı)
  const sahip = beyanSahibi(sources);
  if (sahip) {
    const kok = fold(sahip).split(/\s+/).filter((w) => w.length >= 3).map((w) => w.slice(0, 5));
    const var_ = (t) => kok.some((k) => fold(t).includes(k));
    if (baslik && !var_(baslik)) {
      const yeni = `${sahip}: ${baslik.replace(/:\s*/g, ', ')}`;
      if (yeni.length <= 100) baslik = yeni;
    }
    if (ozet && !var_(ozet)) ozet = ozet.replace(/\b(yetkili makamlar|ilgili makamlar|yetkililer|resmi kaynaklar)\b/i, sahip);
  }
  const hints = {
    entity: clean(ai.gorsel_varlik, 80).replace(/["“”]/g, ''),
    keywords: clean(ai.gorsel_anahtar, 60).replace(/[^\p{L}\p{N} -]/gu, ' ').trim(),
  };
  if (/\b(blood|corpse|dead|body|weapon|gun|injured|victim)\b/i.test(hints.keywords)) hints.keywords = '';
  return { brief: { text: ozet, points, why: neden }, title: baslik, hints, dropped };
}

/**
 * Açıklamayı yapan kişi/kurum: yayıncı başlıklarındaki "Sağlık Bakanlığı: …", "Bakan Bolat: …" kalıbı (en sık geçen).
 * "SON DAKİKA:", "VİDEO:" gibi önekler sayılmaz. Saf fonksiyon.
 */
function beyanSahibi(basliklar = []) {
  const say = new Map();
  for (const t of basliklar) {
    const m = /^\s*([A-ZÇĞİÖŞÜ][^:]{2,40}?)\s*:\s+\S/.exec(String(t || ''));
    if (!m) continue;
    const ad = m[1].trim();
    const f = fold(ad);
    if (/son dakika|flas|video|foto|canli|ozel|galeri|guncel|sicak|gelisme|haber|aciklama/.test(f) || ad.split(/\s+/).length > 5 || /\d{3,}/.test(ad)) continue;
    const e = say.get(f) || { ad, n: 0 };
    e.n += 1;
    say.set(f, e);
  }
  const en = [...say.values()].sort((a, b) => b.n - a.n)[0];
  return en ? en.ad : '';
}

/** Bir tur: en fazla 3 hikâyeye özet yazar. */
const CATEGORY_KEYWORDS = {
  ekonomi: 'stock market finance', 'son-dakika': 'news city', gundem: 'turkey city', dunya: 'world globe', spor: 'stadium sport',
  futbol: 'football stadium', basketbol: 'basketball arena', teknoloji: 'technology computer', bilim: 'science laboratory',
  saglik: 'hospital health', egitim: 'school classroom', otomobil: 'car road', 'kultur-sanat': 'art museum', savunma: 'military aircraft',
  'cevre-iklim': 'nature forest', kripto: 'bitcoin coins',
};

/** Doğrulama özeti (saf): puan, bağımsız yayıncı (medya grubu) ve ajans sayısı, gerekçeler. */
function verifyOf(story, now = Date.now()) {
  const d = require('./puan').dogrulukPuani(story, { now });
  return { score: d.puan, groups: d.gruplar || 0, agencies: d.ajanslar || 0, notes: (d.notlar || []).slice(0, 4) };
}

/** Bir tur: eşik üstü (doğrulanmış) olaylara özet + başlık + telifsiz görsel; sonra yayındakilerin puanı tazelenir. */
async function runBriefs(db, { now = Date.now(), generate, max, findVisual, fetchImpl = fetch } = {}) {
  const cfg = (await db.doc('app_meta/ai').get()).data() || {};
  if (cfg.briefs === false) return { status: 'kapalı' };
  const min = Number(cfg.verify_min) || VERIFY_DEFAULT;
  // Web sitesi daha az süzgeçle: doğrulama puanı ≥ site_min (vars. 30) olan özetli olaylar sitede listelenir
  // (uygulama/bildirim eşiği verify_min aynen kalır). Özet yazımı da bu alt eşikten başlar.
  const siteMin = Math.min(min, Number(cfg.site_min) || SITE_MIN_DEFAULT);
  const stRef = db.doc('notify_state/brief');
  const st = (await stRef.get()).data() || {};
  const day = dayOf(now);
  const count = st.day === day ? st.count || 0 : 0;
  const limit = Number(cfg.brief_daily) || DAILY_DEFAULT;
  const news = (await db.doc('notify_state/news').get()).data() || {};
  const stories = news.stories || [];
  const done = { ...(st.done || {}) };
  const recentFiles = Array.isArray(st.recent_files) ? st.recent_files.slice(-60) : [];
  // Saatlik pay: günlük sınır güne yayılır (TSİ gece yarısında %12,5 ile başlar, doğrusal artar). Önceden 150 çağrı
  // sabah 11'de bitiyor, akşama kadar yeni doğrulanmış haber çıkmıyordu.
  const trDk = Math.floor(((now + 3 * 3_600_000) % 86_400_000) / 60_000);
  const pay = cfg.brief_pacing === false ? limit : Math.min(limit, Math.ceil(limit * (trDk + 180) / 1440));
  // Hızlı şerit: acil/geniş kitle haberi saatlik payı beklemez (günlük sınırın 20 üstüne kadar)
  // Turda en çok 3 acil; günlük sınırın 40 üstüne kadar (son dakika adayı kotaya takılıp saatlerce beklemesin)
  const acilAday = count < limit + 40 ? pickStories(stories, done, { now, n: 3, min: siteMin }).filter(acilHaber) : [];
  const normal = count >= pay ? [] : pickStories(stories, done, { now, n: Math.min(max || PER_TICK, pay - count), min: siteMin });
  const picks = [...acilAday, ...normal.filter((x) => !acilAday.some((a) => a.id === x.id))].slice(0, Math.max(acilAday.length, max || PER_TICK));
  const gem = require('./gemini');
  const gen = generate || (async (p) => gem.generate(p, { config: await gem.loadAiConfig(db), maxOutputTokens: 2048, timeoutMs: 25_000, json: true, schema: SCHEMA, temperature: 0.3, db, role: 'dosya', now }));
  const visualFn = findVisual || ((story, o) => require('./gorsel').findVisual(story, { ...o, fetchImpl, now }));
  const { Timestamp } = require('firebase-admin/firestore');
  const parse = (r) => {
    try {
      const raw = String((r && r.text) || '').replace(/```(?:json)?/gi, '');
      return JSON.parse(raw.slice(raw.indexOf('{'), raw.lastIndexOf('}') + 1));
    } catch { return null; }
  };
  const out = [];
  let used = 0;
  for (const story of picks) {
    const r = await gen(buildPrompt(story));
    used += 1;
    // Hibrit editör kaynağı (yalnız mode != off iken kullanılır)
    const hbKaynak = () => require('./hibrit-editor').kaynakMetinleri(db, story); // ilgili haberlerin RSS metinleri (yalnız mod açıkken)
    const hbDogrula = (val) => Boolean(val && validate(val, story).brief);
    if (!r || !r.text) {
      // Ücretsiz ajan yazamadı: hibrit editör açık ve enforce ise yedek yazar (yoksa eskisi gibi atlanır)
      const hb = await require('./hibrit-editor').hibritUygula({ db, aiCfg: cfg, role: 'ozet', jobKey: `ozet:${story.id}:${story.srcs.length}`,
        sources: hbKaynak, freeValue: null, validate: hbDogrula, now });
      if (!(hb && hb.uygula && hb.status === 'ready')) {
        out.push({ id: story.id, status: `yapay zekâ yok: ${String((r && r.error) || '').slice(0, 120)}` });
        if (/kota koruması|devre kesici|tüm modeller/.test(String(r && r.error))) break; // bu tur yeniden deneme yok
        continue;
      }
      r.text = JSON.stringify(hb.value);
      r.model = 'openai-yedek'; // ücretsiz ajan yazamadı → yedek ajan (OpenAI) yazdı; yerel doğrulayıcıdan geçer
    }
    const ai = parse(r);
    let v = validate(ai, story);
    let hbHam = v.brief ? ai : null;
    // Kopyaya takıldıysa bir kez "daha özgün yaz" denenir (aynı turda; günlük sayaca eklenir)
    if (!v.brief && ai && v.dropped.some((d) => /kopya/.test(d)) && count + used < limit) {
      const items0 = require('./importance').storyItems(story);
      const srcs = [story.title, story.sum, ...items0.map((i) => i.t)].filter(Boolean);
      const phrases = [ai.ozet, ...(Array.isArray(ai.noktalar) ? ai.noktalar : []), ai.neden].map((t) => copiedPhrase(t, srcs)).filter(Boolean);
      const r2 = await gen(rewritePrompt(story, ai, [...new Set(phrases)]));
      used += 1;
      const ai2 = parse(r2);
      const v2 = validate(ai2, story);
      if (v2.brief) { v = { ...v2, dropped: [...v.dropped.map((d) => `ilk: ${d}`), 'yeniden yazıldı', ...v2.dropped] }; hbHam = ai2; if (r2 && r2.model) r.model = r2.model; }
      else v = { ...v, dropped: [...v.dropped, `yeniden yazım: ${v2.dropped.join('; ') || 'yanıt yok'}`] };
    }
    // Hibrit editör denetimi (varsayılan off). Ücretli aday da AYNI yerel doğrulayıcıdan (kopya/rakam/iç yazışma) geçer.
    if (r.model !== 'openai-yedek') {
      const hb = await require('./hibrit-editor').hibritUygula({ db, aiCfg: cfg, role: 'ozet', jobKey: `ozet:${story.id}:${story.srcs.length}`,
        sources: hbKaynak, freeValue: hbHam, validate: hbDogrula, now });
      if (hb && hb.uygula) {
        if (hb.status === 'ready' && hb.source === 'openai') { v = { ...validate(hb.value, story), dropped: [...v.dropped, `editör düzeltti (${hb.reason})`] }; r.model = 'openai-editor'; }
        else if (hb.status !== 'ready') v = { ...v, brief: null, dropped: [...v.dropped, `editör bekletti (${hb.reason})`] };
      }
    }
    const prev = done[story.id] || {};
    // Başarısız da olsa kayıt: aynı hikâye 3 saat boyunca yeniden denenmez (kota israfı yok)
    done[story.id] = { ...prev, n: story.srcs.length, at: now, ok: Boolean(v.brief) || Boolean(prev.ok), v2: true };
    if (!v.brief) { out.push({ id: story.id, status: 'atıldı', dropped: v.dropped }); continue; }

    const verify = verifyOf(story, now);
    let visual = prev.visual || null;
    // Hassas olay (ölüm/çökme/yangın/kaza/saldırı/afet): temsili stok fotoğraf yok, yalnız yerin gerçek görseli
    // Yalnız BAŞLIKLARA bakılır (özetteki "savaş uçağı", "saldırıları kınadı" gibi ifadeler haberi hassas yapmaz)
    const hassas = require('./gorsel').hassasOlay([story.title, v.title].join(' '));
    if (!visual) {
      try {
        visual = await visualFn(story, { entity: v.hints.entity, keywords: v.hints.keywords || CATEGORY_KEYWORDS[story.cat] || 'news', avoid: [...recentFiles], hassas, baslik: v.title });
      } catch { visual = null; }
      if (visual && visual.file) recentFiles.push(visual.file);
    }
    const items = require('./importance').storyItems(story).filter((i) => !i.w);
    const ids = [...new Set([story.id, ...items.map((i) => i.id)])];
    const brief = { ...v.brief, n: story.srcs.length, srcs: story.srcs.slice(0, 8), at: Timestamp.fromMillis(now), model: r.model || '', ai: true };
    const vis = visual ? { url: visual.url, kind: visual.kind, credit: visual.credit || '', license: visual.license || '', source_url: visual.source_url || '', rep: visual.step !== 'varlik', ...(visual.step ? { step: visual.step } : {}) } : null;
    const { FieldValue } = require('firebase-admin/firestore');
    const aiKw = v.title ? require('./text').searchKeywords(v.title) : [];
    const common = { brief, verify, ...(v.title ? { ai_title: v.title } : {}), ...(vis ? { visual: vis } : {}),
      ...(aiKw.length ? { search_keywords: FieldValue.arrayUnion(...aiKw), kw_ai: true } : {}) };
    const vat = prev.vat || now;
    // Akışa yalnız kendi başlığımız + özetimizle girer (yapay zekâ başlığı yoksa yayıncı başlığı gösterilmesin)
    const published = verify.score >= min && Boolean(v.title);
    const siteda = verify.score >= siteMin && Boolean(v.title);
    await Promise.allSettled(ids.map((id) => db.doc(`articles/${id}`).update(id === story.id
      ? { ...common, verified: published, site_listed: siteda, verified_at: Timestamp.fromMillis(vat) }
      : common)));
    // Yayına giren son dakika adayı aynı turda son dakikaya alınır (masa bir sonraki turu beklemez)
    if (published && acilHaber(story)) { try { await require('./sondakika-temizle').tekHaber(db, story.id, { now }); } catch { /* masa sonraki turda yapar */ } }
    done[story.id] = { ...done[story.id], ok: true, title: Boolean(v.title), visual: vis ? { ...vis, file: visual.file || '', ...(visual.pf ? { pf: visual.pf } : {}), ...(visual.stored ? { stored: true } : {}) } : null, score: verify.score, vat, pub: published, hints: v.hints, hassas, hk1: true };
    out.push({ id: story.id, status: published ? 'yayında' : 'yazıldı', ids: ids.length, gorsel: visual ? `${visual.kind}${visual.step ? `/${visual.step}` : ''}` : 'yok', dropped: v.dropped });
  }

  // Eski kuralla seçilmiş yanıltıcı olabilecek temsili görseller (kişi/parti/yabancı yer) yeniden seçilir.
  const purged = [];
  for (const [id, d] of Object.entries(done)) {
    if (d && d.visual && require('./gorsel').staleVisual(d.visual)) {
      d.visual = null;
      d.vtries = 0;
      purged.push(id);
    } else if (d && !d.visual && d.vat && !d.vr2) {
      d.vtries = 0; // bir kerelik: eski kuralla denemeleri tükenmiş görselsiz olaylar yeniden denenir
      d.vr2 = true;
    }
  }
  // Hassas olaya (ölüm/çökme/yangın/kaza…) konmuş temsili fotoğraf (stok/arama/kategori) kalkar; bir kerelik denetim (hk1)
  {
    const g = require('./gorsel');
    const byIdH = new Map(stories.map((x) => [x.id, x]));
    let checked = 0;
    for (const [id, d] of Object.entries(done)) {
      if (!d || !d.vat) continue;
      // hk2: kural yalnız başlığa bakacak şekilde daraltıldı (22 Aralık); özet yüzünden yanlış "hassas" sayılan
      // görselsiz olaylar yeniden görsel arar
      if (d.hk1 && !d.hk2) {
        d.hk2 = true;
        const st0 = byIdH.get(id);
        const t0 = [st0 && st0.title, d.title_ai || ''].filter(Boolean).join(' ');
        if (d.hassas && !g.hassasOlay(t0 || '')) {
          const doc0 = await db.doc(`articles/${id}`).get().catch(() => null);
          const a0 = doc0 && doc0.exists ? doc0.data() : {};
          if (!g.hassasOlay([a0.title, a0.ai_title, st0 && st0.title].filter(Boolean).join(' '))) { d.hassas = false; if (!d.visual) d.vtries = 0; }
        }
        continue;
      }
      if (d.hk1) continue;
      if (checked >= 40) break;
      checked += 1;
      d.hk1 = true;
      d.hk2 = true;
      const st = byIdH.get(id);
      const doc = await db.doc(`articles/${id}`).get().catch(() => null);
      const a = doc && doc.exists ? doc.data() : {};
      const text = [st && st.title, a.title, a.ai_title].filter(Boolean).join(' ');
      if (!g.hassasOlay(text)) continue;
      d.hassas = true;
      if (d.visual && d.visual.rep !== false) {
        d.visual = null;
        d.vtries = 0;
        purged.push(id);
      }
    }
  }
  // Yurt dışı olaya Türkiye'nin elle seçilmiş fotoğrafı (İstanbul/Ankara) konmuşsa: dünya fotoğrafıyla değişir
  {
    const g = require('./gorsel');
    const trFiles = new Set(['son-dakika', 'gundem', 'ekonomi', 'egitim', 'saglik'].flatMap((c) => g.CURATED[c] || []).map((f) => `File:${f}`.replace(/_/g, ' ').toLowerCase()));
    const byIdEarly = new Map(stories.map((x) => [x.id, x]));
    for (const [id, d] of Object.entries(done)) {
      if (!d || !d.visual || d.visual.kind !== 'wikimedia' || !trFiles.has(String(d.visual.file || '').replace(/_/g, ' ').toLowerCase())) continue;
      let st = byIdEarly.get(id);
      if (!st) {
        const doc = await db.doc(`articles/${id}`).get().catch(() => null);
        const a = doc && doc.exists ? doc.data() : null;
        st = a ? { cat: a.category_id && typeof a.category_id === 'object' ? a.category_id.id : '', title: a.title || '', ai_title: a.ai_title || '' } : null;
      }
      if (st && g.curatedCat(st) === 'dunya') {
        d.visual = null;
        d.vtries = 0;
        purged.push(id);
      }
    }
  }
  // Yanıltıcı olabilecek eski fotoğraf hemen kalkar; yenisi aşağıdaki denemelerde gelir.
  await Promise.allSettled(purged.map((id) => db.doc(`articles/${id}`).update({ visual: null })));
  // Görseli bulunamayan yayındaki olaylar: sonraki turlarda yeniden denenir (turda ≤6, olay başına ≤4)
  const byId = new Map(stories.map((x) => [x.id, x]));
  let retried = 0;
  for (const [id, d] of Object.entries(done)) {
    if (retried >= 6) break;
    if (!d.vat || d.visual || (d.vtries || 0) >= 4) continue;
    // Akış penceresinden çıkmış (ama hâlâ yayında olan) olay: belgesinden kurulur
    let story = byId.get(id);
    if (!story) {
      const doc = await db.doc(`articles/${id}`).get().catch(() => null);
      const a = doc && doc.exists ? doc.data() : null;
      if (!a || a.verified !== true) continue;
      const cat = a.category_id && typeof a.category_id === 'object' ? (a.category_id.id || String(a.category_id.path || '').split('/').pop()) : String(a.category_id || '');
      story = { id, cat, title: a.title || '' };
    }
    if (d.hassas) story = { ...story, hassas: true };
    let visual = null;
    try {
      visual = await visualFn(story, { entity: (d.hints || {}).entity || '', keywords: (d.hints || {}).keywords || CATEGORY_KEYWORDS[story.cat] || 'news', avoid: [...recentFiles] });
    } catch { visual = null; }
    retried += 1;
    done[id] = { ...d, vtries: (d.vtries || 0) + 1 };
    if (!visual) continue;
    const vis = { url: visual.url, kind: visual.kind, credit: visual.credit || '', license: visual.license || '', source_url: visual.source_url || '', rep: visual.step !== 'varlik', ...(visual.step ? { step: visual.step } : {}) };
    const items = byId.has(id) ? require('./importance').storyItems(story).filter((i) => !i.w) : [];
    await Promise.allSettled([...new Set([id, ...items.map((i) => i.id)])].map((aid) => db.doc(`articles/${aid}`).update({ visual: vis })));
    if (visual.file) recentFiles.push(visual.file);
    done[id] = { ...done[id], visual: { ...vis, file: visual.file || '', ...(visual.pf ? { pf: visual.pf } : {}), ...(visual.stored ? { stored: true } : {}) } };
  }

  // Eski görselleri kalıcı depoya taşı (Wikimedia bağlantısı ya da 7 günde silinen klasör): turda ≤8
  let persisted = 0;
  for (const [id, d] of Object.entries(done)) {
    if (persisted >= 8) break;
    if (!d || !d.visual || d.visual.stored || !d.visual.url) continue;
    persisted += 1;
    const moved = await require('./gorsel').persistVisual(fetchImpl, d.visual, { storyId: id, now }).catch(() => null);
    if (!moved) {
      d.visual = { ...d.visual, stored: true, persist_failed: true }; // bir kez denenir
      continue;
    }
    const vis = { url: moved.url, kind: d.visual.kind, credit: d.visual.credit || '', license: d.visual.license || '', source_url: d.visual.source_url || '', rep: d.visual.rep !== false };
    await db.doc(`articles/${id}`).update({ visual: vis }).catch(() => {});
    d.visual = { ...d.visual, url: moved.url, stored: true };
  }

  // Yayındakilerin puanı tazelenir: yeni kaynak / rakam çelişkisi / yayın yasağı → puan değişir; eşik altı → akıştan çıkar
  let refreshed = 0;
  for (const [id, d] of Object.entries(done)) {
    if (refreshed >= 25) break;
    if (!d.vat) continue;
    const story = byId.get(id);
    if (!story) continue;
    const verify = verifyOf(story, now);
    // Puan tazelemesi: başlıksız (yalnız yayıncı başlıklı) olay akışa alınmaz
    const published = verify.score >= min && Boolean(d.title);
    if (verify.score === d.score && published === Boolean(d.pub)) continue;
    await db.doc(`articles/${id}`).update({ verify, verified: published }).catch(() => {});
    done[id] = { ...d, score: verify.score, pub: published };
    refreshed += 1;
  }

  // Durum: eski kayıtlar budanır (en fazla 400)
  const entries = Object.entries(done).sort((a, b) => (b[1].at || 0) - (a[1].at || 0)).slice(0, 400);
  const written = out.filter((o) => o.status === 'yayında' || o.status === 'yazıldı').length;
  const published = out.filter((o) => o.status === 'yayında').length;
  if (!picks.length && !refreshed && !retried) return { status: count >= limit ? 'günlük sınır' : count >= pay ? 'saatlik pay' : 'yok', count };
  await stRef.set({
    day, count: count + used, written: (st.day === day ? st.written || 0 : 0) + written,
    published: (st.day === day ? st.published || 0 : 0) + published, refreshed, verify_min: min,
    done: Object.fromEntries(entries), recent_files: recentFiles.slice(-60),
    last_at: now, last: out.map((o) => `${o.status}${o.gorsel ? ` [${o.gorsel}]` : ''}${o.dropped && o.dropped.length ? ` (${o.dropped.join('; ')})` : ''}`).join(' | ').slice(0, 400),
  });
  return { status: 'tamam', out, refreshed };
}

module.exports = { beyanSahibi, acilHaber, SITE_MIN_DEFAULT, pickStories, buildPrompt, rewritePrompt, copiedPhrase, validate, verifyOf, runBriefs, SCHEMA, PER_TICK, DAILY_DEFAULT, VERIFY_DEFAULT, CATEGORY_KEYWORDS };
