'use strict';

/**
 * Konu kategorisi süzgeci. Bazı konu kategorilerine (Elektrikli Araçlar, Yapay Zeka, Müzik, Sinema & TV, Moda & Güzellik,
 * Çevre & İklim) konuya özel besleme olmadığı için sitenin GENEL beslemesi bağlı; süzgeç olmadan bu kategorilere ilgisiz
 * haberler doluyordu (ör. Elektrikli Araçlar'da "GTA 6", Moda'da "MasterChef"). Bu kategorilere yalnızca başlık/özeti
 * konuyla eşleşen haberler yazılır; diğerleri zaten kendi doğru kategorisinden (Teknoloji, Magazin…) gelir.
 * Kategori kimliği burada yoksa süzgeç uygulanmaz. Yeni kalıp eklemek için TOPIC_FILTERS'a ekleyin.
 */

const { fold } = require('./quiet-hours');

const TOPIC_FILTERS = {
  'elektrikli-araclar': /elektrikli|\bev\b|hibrit|batarya|sarj (istasyon|agi|cihaz)|sarj sure|menzil|\btogg\b|tesla|\bbyd\b|ioniq|\bid\.\d|plug-in|hidrojen (arac|otomobil)/,
  'yapay-zeka': /yapay zeka|\bai\b|chatgpt|openai|gemini|claude|copilot|llm|dil modeli|makine ogrenme|derin ogrenme|nvidia|robot|otonom|deepseek|grok|anthropic|mistral/,
  muzik: /muzik|konser|album|sarki|sanatci|bestekar|sarkici|grup |festival|orkestra|opera|rap|rock|caz|turku|klip|spotify|grammy|eurovision/,
  'sinema-tv': /film|sinema|dizi|vizyon|oyuncu|yonetmen|festival|netflix|disney|prime video|bolum|sezon|gise|oscar|altin portakal|senaryo|belgesel|reyting/,
  'moda-guzellik': /moda|guzellik|makyaj|cilt bakim|sac bakim|stil|koleksiyon|tasarimci|defile|parfum|kozmetik|trend|kombin|giyim|aksesuar/,
  'cevre-iklim': /iklim|cevre|karbon|emisyon|kuresel isinma|orman|kurak|sera gazi|yenilenebilir|gunes enerji|ruzgar enerji|biyocesitlilik|kirlilik|atik|geri donusum|cop31|dogal yasam|su kaynak/,
};

/** Bu kategoriye girmeli mi? (süzgeç yoksa her zaman true) */
function matchesTopic(categoryId, title, summary = '') {
  const re = TOPIC_FILTERS[categoryId];
  if (!re) return true;
  if (re.test(fold(title || ''))) return true;
  // Başlık eşleşmiyorsa özette konuyla ilgili en az 2 FARKLI terim aranır (30 Aralık: genel beslemeden gelen
  // "Android 18'e kuantum şifreleme" özetinde tek bir "şarj" geçtiği için Elektrikli Araçlar'a giriyordu)
  const g = new RegExp(re.source, 'g');
  const terimler = new Set((fold(summary || '').match(g) || []).map((x) => x.trim()));
  return terimler.size >= 2;
}

module.exports = { TOPIC_FILTERS, matchesTopic };
