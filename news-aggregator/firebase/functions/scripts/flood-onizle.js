'use strict';

/**
 * Günlük X dizisi — CANLI VERİYLE DENEME (yalnızca okur; Telegram'a göndermez, Firestore'a yazmaz).
 *   node scripts/flood-onizle.js            → canlı hikâyelerden dizi yazdırır, tüm kuralları denetler, kartları PNG üretir
 * Yapay zekâ: GEMINI_API_KEY varsa Gemini (sunucudaki ile aynı istem), yoksa GitHub Models (GITHUB_TOKEN, ücretsiz).
 * Kartlar: ./flood-onizle/kart-<n>.png (iş akışı bunları "flood-onizle" eki olarak yükler).
 * Çıkış kodu: herhangi bir kural ihlali → 1.
 */

const fs = require('node:fs');
const path = require('node:path');
const { getFirestore } = require('firebase-admin/firestore');
const { initAdmin } = require('./init-admin');
const f = require('../src/flood');

const MODELS = (process.env.GITHUB_MODEL || 'openai/gpt-4.1-mini,openai/gpt-4o-mini,meta/Llama-3.3-70B-Instruct').split(',');

async function githubModels(prompt) {
  let lastError = '';
  for (const model of MODELS) {
    try {
      const res = await fetch('https://models.github.ai/inference/chat/completions', {
        method: 'POST',
        headers: { 'content-type': 'application/json', accept: 'application/vnd.github+json', authorization: `Bearer ${process.env.GITHUB_TOKEN}` },
        body: JSON.stringify({ model, temperature: 0.3, max_tokens: 3000, messages: [{ role: 'user', content: prompt }] }),
        signal: AbortSignal.timeout(90_000),
      });
      const raw = await res.text();
      let body = {};
      try { body = JSON.parse(raw); } catch { console.log(`Ham yanıt (JSON değil, ilk 300): ${raw.slice(0, 300).replace(/\s+/g, ' ')}`); }
      const text = body.choices && body.choices[0] && body.choices[0].message && body.choices[0].message.content;
      if (res.ok && text) return { text, model, error: '' };
      const ch = body.choices && body.choices[0];
      lastError = `${model}: HTTP ${res.status} finish=${ch && ch.finish_reason} ${JSON.stringify(body.error || (ch && ch.content_filter_results) || '').slice(0, 300)}`;
      console.log(`Deneme başarısız → ${lastError}`);
    } catch (err) {
      lastError = `${model}: ${err.message}`;
    }
  }
  return { text: '', model: '', error: lastError || 'yanıt yok' };
}

(async () => {
  initAdmin();
  const db = getFirestore();
  const now = Date.now();
  const stories = ((await db.doc('notify_state/news').get()).data() || {}).stories || [];
  const topics = f.pickTopics(stories, { now });
  console.log(`\n══ 1) Konu seçimi: ${stories.length} hikâyeden ${topics.length} konu ══`);
  topics.forEach((t, i) => console.log(`${i + 1}. [önem ${t.onem} · doğruluk ${t.dogruluk} · ${t.srcs.length} yayıncı${t.br ? ' · SON DAKİKA' : ''}] ${t.title}`));
  if (topics.length < 2) { console.log('Diziye değer en az 2 popüler konu yok — deneme burada biter (hata değil).'); return; }

  const prompt = f.buildPrompt(topics, { now });
  let r;
  if (process.env.GEMINI_API_KEY) {
    const gem = require('../src/gemini');
    r = await gem.generate(prompt, { maxOutputTokens: 4096, timeoutMs: 60_000, json: true, schema: f.SCHEMA, temperature: 0.3 });
  } else {
    r = await githubModels(prompt);
  }
  console.log(`\n══ 2) Yapay zekâ: ${r.model || '-'} ${r.error ? `(hata: ${r.error})` : ''} ══`);
  if (!r.text) console.log(`İstem uzunluğu: ${prompt.length} karakter`);
  else console.log(`Ham yanıt (ilk 400): ${String(r.text).slice(0, 400).replace(/\s+/g, ' ')}`);
  let ai = null;
  try { ai = JSON.parse(String(r.text || '').replace(/```(?:json)?/gi, '').trim()); } catch { ai = null; }
  if (!ai) { console.log('Yapay zekâ geçerli JSON döndürmedi → sunucu bu durumda SAHTE dizi üretmez, sahibe "üretilemedi" yazar.'); process.exit(1); }

  const { tweets, dropped } = f.finalizeThread(ai, topics, { now });
  const cards = f.pickCards(tweets);
  console.log(`\n══ 3) Dizi (${tweets.length} gönderi) ══`);
  for (const t of tweets) {
    const c = cards.find((x) => x.n === t.n);
    console.log(`\n── ${t.n}. gönderi · ${t.len}/280${t.shortened ? ' · kısaltıldı' : ''}${t.n === 1 ? ' · KAPAK GÖRSELİ' : ''}${c ? ` · KART: ${c.variant}` : ''} ──\n${t.text}`);
  }
  if (dropped.length) console.log(`\nAtılanlar: ${dropped.join(' | ')}`);

  const out = path.join(process.cwd(), 'flood-onizle');
  fs.mkdirSync(out, { recursive: true });
  fs.writeFileSync(path.join(out, 'kapak-1.png'), f.renderThreadCover(tweets, now));
  for (const c of cards) fs.writeFileSync(path.join(out, `kart-${c.n}-${c.variant}.png`), f.renderThreadCard(tweets.find((t) => t.n === c.n), c.variant, now));
  fs.writeFileSync(path.join(out, 'dizi.txt'), tweets.map((t) => t.text).join('\n\n────────\n\n'));

  // ── 4) Kural denetimi ──
  const checks = [
    ['En az 3 gönderi', tweets.length >= 3],
    ['Her gönderi ≤ 280 karakter (X ağırlıklı sayım)', tweets.every((t) => t.len <= 280)],
    ['Bağlantı / uygulama adresi yok', tweets.every((t) => !/https?:|web\.app|www\.|\.com\b/i.test(t.text))],
    ['Emoji yok', tweets.every((t) => !/\p{Extended_Pictographic}/u.test(t.text))],
    ['Giriş gönderisinde #gündem', tweets[0].tags.some((x) => x.toLocaleLowerCase('tr-TR') === '#gündem')],
    ['Son dakika haberinde #sondakika', tweets.filter((t) => t.topic && t.topic.br).every((t) => t.tags.includes('#sondakika'))],
    ['Etiketler geçerli ve habere ait (≤3)', tweets.every((t) => t.tags.length <= 3 && t.tags.every((x) => /^#[\p{L}\p{N}_]+$/u.test(x)) && (!t.topic || t.tags.every((x) => f.tagRelevant(x, t.topic) || x === '#sondakika')))],
    ['Kart ≤ 2 ve yalnız son dakika / çok önemli', cards.length <= 2 && cards.every((c) => { const t = tweets.find((x) => x.n === c.n); return t.topic.br || (t.topic.onem >= f.CARD_MIN_ONEM && t.topic.srcs.length >= f.CARD_MIN_SOURCES); })],
    ['Kapak görseli: her konuya simge', f.coverItems(tweets).every((i) => require('../src/kart').ICONS[i.icon])],
    ['Numaralandırma 1/N … N/N', tweets.every((t) => t.text.startsWith(`${t.n}/${tweets.length} `))],
  ];
  console.log('\n══ 4) Kural denetimi ══');
  for (const [name, ok] of checks) console.log(`${ok ? 'GEÇTİ ' : 'KALDI '} ${name}`);
  console.log(`\nKapak simgeleri: ${f.coverItems(tweets).map((i) => i.icon).join(', ')}`);
  console.log(`Kartlar: ${cards.length ? cards.map((c) => `${c.n}. gönderi (${c.variant})`).join(', ') : 'yok'} → ${out}`);
  if (checks.some(([, ok]) => !ok)) process.exit(1);
})().catch((err) => { console.error(err.message || err); process.exit(1); });
