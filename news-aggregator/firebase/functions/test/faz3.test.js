'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const k = require('../src/kart');
const an = require('../src/analiz');
const r = require('../src/rapor');

const NOW = Date.parse('2026-11-30T13:10:00Z'); // Pazartesi 16:10 TSİ

test('görsel kart: satır kaydırma, kaçış, PNG üretimi', () => {
  assert.deepEqual(k.wrap('bir iki üç dört beş altı yedi', 10, 2), ['bir iki üç', 'dört beş…']);
  const svg = k.cardSvg({ title: 'A & B <test>', kategori: 'Ekonomi', kaynak: 'AA', kaynakSayisi: 3 });
  assert.match(svg, /A &amp; B &lt;test&gt;/);
  assert.match(svg, /EKONOMİ/);
  const png = k.renderCard({ title: 'TCMB faiz oranını değiştirmedi', kategori: 'Ekonomi', kaynak: 'AA', kaynakSayisi: 3, tarih: '30 Kasım' });
  assert.equal(png.subarray(1, 4).toString(), 'PNG');
  assert.equal(k.categoryLabel('kultur-sanat'), 'Kültür Sanat');
});

test('kart yükleme hatasında boş döner (gönderi kartsız gider)', async () => {
  const url = await k.cardUrl({ id: 'x', title: 't', bucket: { name: 'b', file: () => ({ save: async () => { throw new Error('yok'); } }) } });
  assert.equal(url, '');
  const ok = await k.cardUrl({ id: 'x/1', title: 't', now: NOW, bucket: { name: 'kova', file: (n) => ({ save: async () => { assert.match(n, /^cards\/2026-11-30\/x1\.png$/); } }) } });
  assert.match(ok, /^https:\/\/firebasestorage\.googleapis\.com\/v0\/b\/kova\/o\/cards%2F2026-11-30%2Fx1\.png\?alt=media&token=/);
});

test('Gündem Analizi: hafta içi 16:00–17:40 bir kez; metin numaralı ve yayıncı sayılı', () => {
  assert.deepEqual(an.analizDue(NOW, {}), { day: '2026-11-30' });
  assert.equal(an.analizDue(NOW, { last_day: '2026-11-30' }), null);
  assert.equal(an.analizDue(Date.parse('2026-11-29T13:10:00Z'), {}), null, 'pazar yok');
  assert.equal(an.analizDue(Date.parse('2026-11-30T11:00:00Z'), {}), null, '14:00 erken');
  const st = (id, title, n) => ({ id, title, srcs: Array.from({ length: n }, (_, i) => `Y${i}`), last_ms: NOW - 3_600_000, cat: 'gundem', seen: [NOW - 60_000] });
  const items = an.topStories([st('a', 'Asgari ücret görüşmeleri başladı', 9), st('b', 'Bütçe Genel Kurul gündeminde', 7), st('c', 'Kış lastiği uygulaması başlıyor', 5), st('d', 'Tek kaynaklı haber', 1)], NOW);
  assert.deepEqual(items.map((x) => x.id), ['a', 'b', 'c']);
  const { metin, count } = an.composeAnaliz('30 Kasım', [{ id: 'a', metin: 'Asgari ücret masası kuruldu; görüşmeler dokuz yayında öne çıktı.' }, { id: 'b', metin: '2027 bütçesi Genel Kurul\'a geldi.' }, { id: 'c', metin: 'Kış lastiği zorunluluğu başlıyor!' }], items);
  assert.equal(count, 3);
  assert.match(metin, /^Gündem Analizi \| 30 Kasım\n1\. Asgari ücret masası kuruldu.*\(9 yayıncı\)\n2\. .*\(7 yayıncı\)\n3\. Kış lastiği zorunluluğu başlıyor\. \(5 yayıncı\)/);
});

test('patron raporu: pazartesi anket önerisi istenir ve gösterilir', () => {
  const p = r.assessmentPrompt({ a: 1 }, ['Asgari ücret görüşmeleri başladı']);
  assert.match(p, /HAFTALIK ANKET/);
  assert.match(p, /"anketler"/);
  assert.ok(!/HAFTALIK ANKET/.test(r.assessmentPrompt({ a: 1 })));
  const a = r.parseAssessment('{"degerlendirme":"ok","sorunlar":[],"oneriler":[],"anketler":[{"soru":"Asgari ücret beklentiniz?","secenekler":["%30 altı","%30-40","%40 üstü"]}]}');
  assert.equal(a.anketler.length, 1);
  const stats = { articles24h: 1, topCats: [], notif: { total: 0, news: 0, breaking: 0, bulletin: 0, other: 0 }, xPosts24h: 0, xAkis24h: 0, tgPosts24h: 0, aiCount: 0, aiLimit: 400, budget: null };
  const text = r.reportText({ now: NOW, stats, checks: [], note: { by: {}, initiative: 0, rejected: [] }, assessment: a });
  assert.match(text, /🗳 Haftalık X anket önerileri/);
  assert.match(text, /Asgari ücret beklentiniz\? — %30 altı \/ %30-40 \/ %40 üstü/);
});
