'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { matchesTopic } = require('../src/topic-filter');

test('konu süzgeci: denetimde bulunan yanlış eşleşmeler elenir, doğrular kalır', () => {
  // Denetimde görülen yanlışlar
  assert.equal(matchesTopic('elektrikli-araclar', 'GTA 6\'daki 30 FPS kilidini modcular kırdı'), false);
  assert.equal(matchesTopic('elektrikli-araclar', 'OLED ekranlı MacBook Air ne zaman gelecek?'), false);
  assert.equal(matchesTopic('yapay-zeka', 'Samsung telefonlara akıllı şarj hatırlatıcı özelliği geliyor'), false);
  assert.equal(matchesTopic('moda-guzellik', 'MASTERCHEF ELEME ADAYI 28 KASIM 2026'), false);
  assert.equal(matchesTopic('muzik', 'Edebiyatın kalbi Kahramanmaraş\'ta attı'), false);
  assert.equal(matchesTopic('cevre-iklim', 'Düşünme ve Dil İlişkisi Nedir?'), false);
  // Doğrular
  assert.equal(matchesTopic('elektrikli-araclar', 'Batarya değişimi teknolojisinde devrim: 700 kilometre menzil'), true);
  assert.equal(matchesTopic('elektrikli-araclar', 'BYD\'den 900 km menzilli dev minivan'), true);
  assert.equal(matchesTopic('yapay-zeka', 'ChatGPT ve Gemini için tablet seçimi'), true);
  assert.equal(matchesTopic('muzik', 'MIKA İstanbul\'a geliyor', 'Ünlü şarkıcı konser verecek'), true);
  assert.equal(matchesTopic('sinema-tv', 'Yunanistan Sineması Günleri 1 Aralık\'ta başlıyor'), true);
  assert.equal(matchesTopic('cevre-iklim', 'COP31\'de iklim finansmanı görüşüldü'), true);
  // Süzgeç olmayan kategori her şeyi alır
  assert.equal(matchesTopic('gundem', 'Herhangi bir haber'), true);
});
