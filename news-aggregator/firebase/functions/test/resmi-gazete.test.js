'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const rg = require('../src/resmi-gazete');

const HTML = `<html><body>
<div class="html-subtitle">YÜRÜTME VE İDARE BÖLÜMÜ</div>
<div class="html-subtitle">CUMHURBAŞKANI KARARLARI</div>
<div class="fihrist-item"><a href="20261221-1.htm">–– Değerli Maden Alımlarında Nakit Ödeme Sınırına İlişkin Karar (Karar Sayısı: 1234)</a></div>
<div class="html-subtitle">YÖNETMELİKLER</div>
<div class="fihrist-item"><a href="20261221-2.htm">–– Ankara Üniversitesi Lisansüstü Eğitim ve Öğretim Yönetmeliğinde Değişiklik Yapılmasına Dair Yönetmelik</a></div>
<div class="fihrist-item"><a href="20261221-3.htm">–– Değerli Konut Vergisi Tebliğinde Değişiklik</a></div>
<div class="html-subtitle">İLAN BÖLÜMÜ</div>
<div class="fihrist-item"><a href="20261221-4.htm">a - Yargı İlanları ve diğer uzun ilan başlığı</a></div>
</body></html>`;

test('Resmi Gazete: fihrist ayrıştırılır, ilan bölümü atlanır; kural seçimi ve X metni', () => {
  assert.equal(rg.fihristUrl(Date.parse('2026-12-21T06:00:00Z')), 'https://www.resmigazete.gov.tr/eskiler/2026/12/20261221.htm');
  const items = rg.parseFihrist(HTML, 'https://www.resmigazete.gov.tr/eskiler/2026/12/20261221.htm');
  assert.equal(items.length, 3, 'ilan yok');
  assert.equal(items[0].bolum, 'CUMHURBAŞKANI KARARLARI');
  assert.match(items[0].baslik, /^Değerli Maden Alımlarında Nakit/);
  assert.equal(items[0].url, 'https://www.resmigazete.gov.tr/eskiler/2026/12/20261221-1.htm');
  const k = rg.kuralSec(items);
  assert.ok(k.some((x) => x.i === 2), 'vergi kararı seçilir');
  assert.ok(!k.some((x) => x.i === 1), 'üniversite iç yönetmeliği seçilmez');
  const p = rg.parseSecim('{"secilenler":[{"i":0,"baslik":"Altın alımında nakit sınırı getirildi","ozet":"Değerli maden alımlarında nakit ödemeye sınır geldi.","etiket":"#altın","gorsel":"gold bars"}]}', items);
  const t = rg.rgXText(p[0]);
  assert.match(t, /^Resmi Gazete \| Altın alımında nakit sınırı getirildi/);
  assert.match(t, /#ResmiGazete #altın$/);
  assert.ok(t.length <= 280);
  assert.equal(rg.parseSecim('bozuk', items), null);
});
