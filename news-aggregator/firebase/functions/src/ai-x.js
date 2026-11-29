'use strict';

/**
 * X (Make → Buffer) için yapay zekâ editörü: kurallar (make.js pickStories) aday seçer, Gemini "X'e gitsin mi"
 * kararını verir. Gemini'ye Make kredi durumu da söylenir (aylık limit, kalan, sıfırlanma tarihi, bugünkü hak),
 * böylece kredi azaldıkça daha seçici olur. Bütçe sınırını kod ayrıca kesin olarak uygular.
 * Gemini yanıt vermezse kurallarla devam edilir (aday gider).
 */

function buildXPrompt(picks, sentToday, budget, { now = Date.now(), trends = [] } = {}) {
  const saat = new Intl.DateTimeFormat('tr-TR', { timeZone: 'Europe/Istanbul', weekday: 'long', hour: '2-digit', minute: '2-digit' }).format(new Date(now));
  return [
    require('./editor').preamble({ formal: true }),
    'GÖREV: X HESABI. Amaç hesabın tanınırlığını artırmak: ilgi çekici, güvenilir, profesyonel haber kanalı gibi paylaşım.',
    'Her gönderi ücretsiz Make planından kredi harcar; kredi biterse ay sonuna kadar HİÇ paylaşım yapılamaz.',
    '',
    'KREDİ DURUMU:',
    `- Aylık limit: ${budget.limit} işlem (her gönderi ${budget.perPost} işlem)`,
    `- Kullanılan: ${budget.used}, kalan: ${budget.remaining} işlem`,
    `- Yenilenme: ${budget.resetDate} (${budget.daysLeft} gün sonra)`,
    `- Günlük akış özetleri için ayrılan: ${budget.akisReserve} işlem`,
    `- Bugün son dakika/gündem için hak: ${budget.todayLeft} gönderi`,
    `- Son X paylaşımından bu yana: ${budget.minutesSinceLast == null ? 'bugün paylaşım yok' : `${budget.minutesSinceLast} dk`}`,
    'Kredi azsa yalnızca gerçekten önemli olanı seç. Hak 1 ise yalnızca günün en önemli haberini gönder.',
    'ZAMANLAMA da senin kararın: kalan hakkı günün kalan saatlerine yay (gün 23:59\'da biter, gece 00–08 paylaşım yok).',
    'Okurun en yoğun olduğu 12:00–18:00 arası daha sık (≈30 dk), diğer saatler daha seyrek (≈45 dk+) paylaşılabilir.',
    'Son paylaşım çok yeniyse ve haber acil değilse ok=false ver (bekletmek sonradan daha önemli habere yer açar);',
    'gerçekten acil/büyük haber ise aralığa bakmadan gönder.',
    '"anlik": true olan aday birden çok yayıncının aynı anda verdiği son dakikadır: zamanlama/aralık nedeniyle ASLA',
    'bekletme; yalnızca içerik açıkça önemsizse (magazin, sıradan spor, belirsiz başlık) ok=false ver.',
    '',
    'GÖNDER (ok=true): çok kaynaklı son dakika; ülke gündemini değiştiren karar/olay; can güvenliği (gerçekleşmiş deprem,',
    'büyük kaza, saldırı); geniş kesimi ilgilendiren ekonomi (emekli/memur zammı, asgari ücret, akaryakıt, faiz, vergi, kira,',
    'enflasyon); Türkiye\'de çok konuşulan konularla ilgili haberler.',
    'GÖNDERME: belirsiz/duygusal başlıklar ("Çaresizlere ilham verdi"), magazin, maç önü/sonu sıradan spor haberi,',
    'yorum ve demeçler, yerel adli olaylar, rutin istatistik, bugün paylaşılanın yeni bilgi içermeyen tekrarı.',
    '',
    `Şu an: ${saat}`,
    'TÜRKİYE\'DE ŞU AN ÇOK ARANANLAR (yalnızca sinyal):',
    trends.length ? trends.join(', ') : '(bilgi yok)',
    '',
    'BUGÜN KANALLARDA PAYLAŞILANLAR:',
    sentToday.length ? sentToday.map((t) => `- ${t}`).join('\n') : '(yok)',
    '',
    'ADAYLAR (JSON):',
    JSON.stringify(picks.map(({ tur, story, instant }) => ({ id: story.id, tur, baslik: require('./guard').sanitize(story.title, 200), kaynak_sayisi: (story.srcs || []).length, kategori: story.cat || '', ...(instant ? { anlik: true } : {}) }))),
    '',
    'Yalnızca JSON döndür: {"kararlar":[{"id":"...","ok":true,"neden":"kısa gerekçe"}]}',
  ].join('\n');
}

function parseXDecisions(text) {
  const s = String(text || '').replace(/```(?:json)?/gi, '');
  const o = JSON.parse(s.slice(s.indexOf('{'), s.lastIndexOf('}') + 1));
  const out = {};
  for (const k of Array.isArray(o.kararlar) ? o.kararlar : []) {
    if (k && k.id) out[String(k.id)] = { ok: k.ok === true, neden: String(k.neden || '').slice(0, 120) };
  }
  return out;
}

/** @returns {Promise<{decisions: object, error: string}>} Hata durumunda boş karar (çağıran kurallarla devam eder). */
async function judgeXPicks(picks, sentToday, budget, { db = null, now = Date.now(), generate } = {}) {
  if (!picks.length) return { decisions: {}, error: '' };
  try {
    const gem = require('./gemini');
    const ed = require('./editor');
    const gen = generate || (async (p) => gem.generate(p, { config: await gem.loadAiConfig(db), maxOutputTokens: 4096, timeoutMs: 45_000, json: true, db, role: 'x', now }));
    let brief = sentToday;
    let trends = [];
    if (db && !generate) {
      brief = [...new Set([...sentToday, ...(await ed.channelBrief(db, now))])];
      trends = await ed.trendSignals(db, { now });
    }
    const r = await gen(buildXPrompt(picks, brief, budget, { now, trends }));
    if (r.text) {
      const decisions = parseXDecisions(r.text);
      if (db) {
        for (const { story } of picks) {
          const d = decisions[story.id];
          if (d) await ed.logDecision(db, { kanal: 'X', karar: d.ok ? 'gönder' : 'reddet', baslik: story.title, neden: d.neden, now });
        }
      }
      return { decisions, error: '' };
    }
    return { decisions: {}, error: r.error || 'boş yanıt' };
  } catch (err) {
    return { decisions: {}, error: err.message };
  }
}

module.exports = { buildXPrompt, parseXDecisions, judgeXPicks };
