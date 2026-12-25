'use strict';
const test = require('node:test');
const assert = require('node:assert');
const { ozetle, raporMetni, raporZamani, baslikKusuru, ortanca } = require('../src/kalite-rapor');

const now = Date.parse('2026-12-24T06:05:00Z'); // 09:05 TSİ
const dk = 60_000;

test('kalite: rapor zamanı 09:00 TSİ sonrası günde bir; elle bayrakla her an; kapatılabilir', () => {
  assert.equal(raporZamani({ now, state: {} }), true);
  assert.equal(raporZamani({ now, state: { gunluk_gun: '2026-12-24' } }), false);
  assert.equal(raporZamani({ now: Date.parse('2026-12-24T05:00:00Z'), state: {} }), false, '08:00 TSİ');
  assert.equal(raporZamani({ now, state: { gunluk_gun: '2026-12-24' }, config: { kalite_simdi: true } }), true);
  assert.equal(raporZamani({ now, state: {}, config: { kalite_rapor: false } }), false);
});

test('kalite: kusurlu başlık türleri', () => {
  assert.equal(baslikKusuru('Son dakika deprem mi oldu? Az önce deprem nerede oldu?'), 'tık tuzağı');
  assert.equal(baslikKusuru('En çok hangi ürünler denetimde takıldı?'), 'soru başlığı');
  assert.equal(baslikKusuru('Hayatımın en iyi doğum günüydü!'), 'ünlem');
  assert.equal(baslikKusuru('Asgari ücrette üçüncü toplantı bugün yapılıyor'), 'süreç başlığı');
  assert.equal(baslikKusuru('2027 asgari ücreti net 36.521 TL oldu'), '');
  assert.equal(baslikKusuru('Lisanslı Yediemin Depoları Ücret Tarifesi'), '', 'tarife tık tuzağı değil');
  assert.equal(require('../src/importance').isClickbait('Fırında mantı tarifi'), true);
  assert.equal(require('../src/sondakika-temizle').seviye({ ai_title: 'RTÜK Başkanı Gazze’de ölen gazetecileri andı', brief: { n: 3 } }), '');
  assert.equal(ortanca([10, 30, 20]), 20);
  assert.equal(ortanca([]), null);
});

test('kalite: özet ve puan — kusurlu X/bildirim, kaçan haber, görselsiz, gecikme', () => {
  const v = {
    sd: [
      { sd_at: now - 60 * dk, published_at: now - 75 * dk, sd_kademe: 'flas', ai_title: 'Konya’da bina çöktü' },
      { sd_at: now - 120 * dk, published_at: now - 200 * dk, sd_kademe: 'son_dakika', ai_title: 'Asgari ücret açıklandı' },
    ],
    dogrulanan: [{ visual: { url: 'u', kind: 'pixabay' } }, { visual: { url: 'u', kind: 'kart' } }, { visual: null }, { visual: { url: 'u', kind: 'kart' } }],
    bildirimler: [{ sent_at: now - 300 * dk, title: '⚡ ÖNEMLİ GELİŞME', body: 'Asgari ücrette üçüncü toplantı bugün yapılıyor' }, { sent_at: now - 30 * dk, title: '☀️ Sabah Bülteni', body: 'TCMB beklentiyi açıkladı' }],
    x: [{ at: now - 500 * dk, durum: 'yayinlandi', tur: 'son_dakika', baslik: 'Son dakika deprem mi oldu? Az önce deprem nerede oldu?' }, { at: now - 60 * dk, durum: 'yayinlandi', tur: 'akis', baslik: 'Sabah Akışı' }, { at: now - 50 * dk, durum: 'basarisiz', tur: 'gundem', baslik: 'x' }],
    hikayeler: [{ id: 'k1', srcs: Array.from({ length: 9 }, (_, i) => `y${i}`), first_ms: now - 5 * 3_600_000, title: 'Meclis bütçeyi kabul etti' }, { id: 'k2', srcs: Array.from({ length: 9 }, (_, i) => `y${i}`), first_ms: now - 3_600_000, title: 'Yayında olan' }],
    briefDone: { k2: { pub: true } },
    brief: { count: 130, published: 71 },
    aiUsage: { count: 60, errors: 0 },
    bulten: { title: 'Sabah gündemi', items: [{ title: 'Midilli merkezli deprem İzmir’de hissedildi' }, { title: 'Midilli merkezli deprem İzmir’de de hissedildi' }, { title: 'Paribu işlemleri durdurdu' }] },
  };
  const o = ozetle(v, now);
  assert.equal(o.sd.toplam, 2);
  assert.equal(o.sd.flas, 1);
  assert.equal(o.sd.gecikmeOrtanca, 48, '15 ve 80 dk');
  assert.equal(o.sd.gecikmeEnKotu, 80);
  assert.deepEqual(o.kacan.map((k) => k.baslik), ['Meclis bütçeyi kabul etti']);
  assert.equal(o.x.toplam, 2);
  assert.equal(o.x.kusurlu.length, 1);
  assert.equal(o.x.basarisiz, 1);
  assert.equal(o.bildirim.kusurlu.length, 1);
  assert.equal(o.yayin.gorselsizYuzde, 25);
  assert.equal(o.bulten.tekrar, 1);
  assert.ok(o.puan < 70 && o.puan > 0, `puan ${o.puan}`);
  const t = raporMetni(o, now);
  assert.match(t, /GÜNLÜK KALİTE RAPORU · 24\.12\.2026/);
  assert.match(t, /Kalite puanı: \d+\/100/);
  assert.match(t, /KAÇAN HABER/);
  assert.match(t, /Bugün düzeltilecekler/);
  assert.match(t, /tık tuzağı/);
  assert.ok(t.length < 4000);
});

test('kalite: temiz gün yüksek puan', () => {
  const o = ozetle({ sd: [{ sd_at: now - 60 * dk, published_at: now - 70 * dk, sd_kademe: 'son_dakika', ai_title: 'X' }], dogrulanan: [{ visual: { url: 'u', kind: 'wikimedia' } }] }, now);
  assert.equal(o.puan, 100);
  assert.match(raporMetni(o, now), /Düzeltilecek bir şey görünmüyor/);
});

test('kalite 25 Aralık: tekrar bildirim, boş saat, yanlış FLAŞ, başı kesik madde', () => {
  const kr = require('../src/kalite-rapor');
  assert.equal(kr.kesikMadde('bin 7 kişi başvurdu'), true);
  assert.equal(kr.kesikMadde('skorla kazandı'), true);
  assert.equal(kr.kesikMadde('5G ihalesi yapıldı'), false);
  assert.equal(kr.kesikMadde('iPhone satışları arttı'), false);
  const b = (dkOnce, body, kime) => ({ type: 'article', sent_at: now - dkOnce * dk, body: `${body}\nKaynak: AA`, title: 'X', kime });
  const t = kr.tekrarBildirim([b(10, 'Solunum yolu artışı mevsimsel', ['onemli', 'dengeli']), b(100, 'Solunum yolu artışı mevsimsel', ['onemli', 'dengeli']), b(70, 'Solunum yolu artışı mevsimsel', ['tumu']), b(60, 'Eski kayıt', undefined)]);
  assert.equal(t.length, 1, '"Tümü" ayrı kitledir, tekrar sayılmaz');
  // 24 Aralık'taki gibi 21–24 arası haber yok
  const saatler = Array.from({ length: 24 }, (_, i) => now - (i + 1) * 3_600_000);
  const yerel = (m) => new Date(m + 3 * 3_600_000).getUTCHours();
  const dog = saatler.filter((m) => yerel(m) < 21).map((m) => ({ verified_at: m, visual: { url: 'u', kind: 'kart' } }));
  dog[0].brief = { points: ['bin 7 kişi başvurdu'] };
  assert.deepEqual(kr.bosSaatler(dog, now), ['21.00', '22.00', '23.00']);
  const o = ozetle({ dogrulanan: dog, sd: [{ sd_at: now - 60 * dk, published_at: now - 65 * dk, sd_kademe: 'flas', ai_title: 'İdlib’de savaşta zarar gören mozaik onarıldı', brief: { n: 2 } }] }, now);
  assert.equal(o.sd.yanlisFlas.length, 1);
  assert.equal(o.yayin.kesikMadde, 1);
  assert.match(raporMetni(o, now), /Haber çıkmayan saatler: 21\.00, 22\.00, 23\.00/);
  assert.match(raporMetni(o, now), /yanlış FLAŞ: İdlib/);
});
