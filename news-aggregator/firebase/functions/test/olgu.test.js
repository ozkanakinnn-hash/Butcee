'use strict';

// 27 Aralık 2026: yayındaki 84 haberin 5'i yanlış bilgi taşıyordu. Örnekler o günün gerçek metinleri.
const test = require('node:test');
const assert = require('node:assert/strict');
const o = require('../src/olgu');
const im = require('../src/importance');
const e = require('../src/editor-ozet');

test('olgu kuralları: gerçek hatalar yakalanır', () => {
  assert.match(o.kuralHatasi("TBMM Başkanı Mehmet Kurtulmuş, Mehmet Akif Ersoy'u andı.", ['Bir dava adamı: Mehmet Akif Ersoy', "TBMM Başkanı Kurtulmuş, milli şair Mehmet Akif Ersoy'u andı"]), /kişi adı \(Mehmet Kurtulmuş\)/);
  assert.match(o.kuralHatasi("Rusya'dan 30 milyon liralık teklif geldi", ['Yunus Akgün için 30 milyonluk teklif!']), /para birimi/);
  assert.match(o.kuralHatasi('Operasyonda 11 uzman doktor ve 21 kişi gözaltına alındı.', ['6 ilde operasyon: 11’i uzman doktor 21 gözaltı']), /parça ile toplam/);
  assert.match(o.kuralHatasi("Erdoğan, İzmir'in yerel yöneticisi Cemil Tugay ile görüştü", ["Erdoğan, Cemil Tugay'ı kabul etti"]), /belirsiz unvan/);
});

test('olgu kuralları: doğru metin takılmaz', () => {
  const temiz = (t, ...s) => assert.equal(o.kuralHatasi(t, s), '', t);
  temiz('Cumhurbaşkanı Recep Tayyip Erdoğan açıklama yaptı', 'Erdoğan: Yeni dönem başlıyor');
  temiz('Ticaret Bakanı Ömer Bolat rakamı açıkladı', 'Bakan Bolat esnaf kredisini açıkladı');
  temiz('Fatura 60 bin lirayı aştı', '30 metrekarelik eve 60 bin TL su faturası');
  temiz("Teklif 30 milyon euro", "30 milyon avroluk teklif");
  temiz('Kazada 2 kişi öldü ve 5 kişi yaralandı', 'Kazada 2 ölü, 5 yaralı');
  temiz('Kayserispor, Ömer Erdoğan ile anlaştı', "Kayserispor'da teknik direktör Ömer Erdoğan");
  temiz('Melissa Vargas yılın oyuncusu seçildi', 'Vargas zirvede');
});

test('sabit düzeltme: unvan ve il adı', () => {
  assert.equal(o.sabitDuzelt('Devlet Başkanı Recep Tayyip Erdoğan'), 'Cumhurbaşkanı Recep Tayyip Erdoğan');
  assert.equal(o.sabitDuzelt('Rusya Devlet Başkanı Putin'), 'Rusya Devlet Başkanı Putin');
  assert.equal(o.sabitDuzelt("İsparta'da operasyon"), "Isparta'da operasyon");
});

const KAYNAK = ["Finlandiya'da Rusya'ya ait olduğu şüphelenilen askeri uçak hava sahasını ihlal etti"];
const V = { title: 'Finlandiya, Rus askeri uçağının hava sahasını ihlal etti', brief: { text: "Finlandiya, askeri bir uçağın hava sahasını ihlal etti. Zirve, Cumhurbaşkanlığı'nda gerçekleşti.", points: ['İhlal hafta içinde oldu', 'Uçak Norveç üzerinden geldi'], why: '' } };

test('ikinci model: itiraz ancak metinde kanıtlanırsa sayılır', async () => {
  const gen = (hatalar) => async () => ({ text: JSON.stringify({ hatalar }) });
  const ters = { yazilan: 'Finlandiya, Rus askeri uçağının hava sahasını ihlal etti', kaynakta: "Rusya'ya ait olduğu şüphelenilen askeri uçak hava sahasını ihlal etti", neden: 'özne ters' };
  assert.deepEqual((await o.denetle(gen([ters]), V, KAYNAK)).map((h) => h.alan), ['baslik']);
  assert.equal((await o.denetle(gen([{ ...ters, kaynakta: 'uydurma alıntı' }]), V, KAYNAK)).length, 0);
  assert.equal((await o.denetle(gen([{ ...ters, yazilan: 'haberde olmayan söz' }]), V, KAYNAK)).length, 0);
  assert.equal((await o.denetle(gen([{ yazilan: 'hava sahasını', kaynakta: '' }]), V, KAYNAK)).length, 0, 'kaynakta olan söz');
  assert.deepEqual((await o.denetle(gen([{ yazilan: "Cumhurbaşkanlığı'nda", kaynakta: '' }]), V, KAYNAK)).map((h) => h.alan), ['ozet']);
  assert.equal(await o.denetle(async () => ({ text: '' }), V, KAYNAK), null, 'yanıt yok');
  const h = await o.denetle(gen([{ yazilan: 'Uçak Norveç üzerinden geldi', kaynakta: '' }]), V, KAYNAK);
  const a = o.ayikla(V, h);
  assert.equal(a.agir, false);
  assert.deepEqual(a.v.brief.points, ['İhlal hafta içinde oldu'], 'yalnız hatalı madde çıkar');
});

test('özet doğrulayıcı olgu hatasını reddeder', () => {
  const story = { id: 'x', title: '30 milyonluk teklif! Karar çıktı', source: 'NTV', srcs: ['NTV', 'A Spor'], more: [] };
  const r = e.validate({ ozet: "Galatasaray, Rusya'dan gelen 30 milyon liralık teklifi değerlendirdi ve kararını kamuoyuyla paylaştı.", noktalar: [], neden: '', baslik: 'Galatasaray gelen teklife yanıt verdi', kisa: '' }, story);
  assert.equal(r.brief, null);
  assert.match(r.dropped[0], /para birimi/);
});

test('aynı yerde aynı büyük olay tek haberde birleşir (Pendik)', () => {
  const now = Date.parse('2026-12-27T08:00:00Z');
  const h = (id, t, s, dk, ozet = '') => ({ id, breaking: false, data: { title: t, source_name: s, summary: ozet, original_url: id, category_id: { id: 'ekonomi' }, published_at: { toMillis: () => now - dk * 60_000 } } });
  const { stories } = (() => { const r = im.mergeStories([], [
    h('a', 'İstanbul’da faciadan dönüldü: Doğalgaz patlamasında dört yaralı', 'Yeni Şafak', 600, "İstanbul'un Pendik ilçesinde bir binada patlama oldu."),
    h('b', "Pendik'teki doğalgaz patlaması. Camlar kırıldı, araçlar zarar gördü", 'NTV', 590),
    h('c', "Pendik'te bir binanın girişinde meydana gelen patlamada 1'i ağır 4 kişi yaralandı", 'Anadolu Ajansı', 500),
    h('d', "Pendik'teki doğalgaz patlamasının bilançosu gün ağarınca ortaya çıktı", 'Dünya', 30),
  ], { now }); return Array.isArray(r) ? { stories: r } : r; })();
  assert.equal(stories.length, 1);
  assert.equal(stories[0].srcs.length, 4);
  assert.equal(stories[0].cat, 'gundem', 'patlama "Ekonomi" başlığıyla bildirilmez');
});

test('aynı yer kuralı: farklı tür, yer, il geneli ve taziye birleşmez', () => {
  assert.equal(im.olayYeri("Pendik'te binada patlama"), 'patlama:pendik');
  assert.notEqual(im.olayYeri("Kartal'da binada patlama"), im.olayYeri("Pendik'te binada patlama"));
  assert.equal(im.olayYeri("İstanbul'da yangın"), '', 'büyükşehirde ilçe şart');
  assert.equal(im.olayYeri("Bolu'da otelde yangın"), 'yangin:bolu');
  assert.equal(im.olayYeri("Ömer Çelik’ten Konya'daki bina çökmesine ilişkin taziye mesajı"), '');
  assert.equal(im.olayYeri("Merkez Bankası faizi indirdi"), '');
});

test('SON DAKİKA başlığı: 8 yayıncılı kampanya haberi acil değildir', () => {
  const { buildMajorMessage } = require('../src/notify');
  const now = Date.parse('2026-12-26T13:43:00Z');
  const s = (title) => ({ id: 'a', title, url: '', source: 'AA', image: '', br: false, srcs: ['AA', 'NTV', 'Sözcü', 'TRT Haber', 'Dünya', 'Hürriyet', 'CNN Türk', 'Habertürk'], first_ms: now - 30 * 60_000, last_ms: now });
  const baslik = (t) => buildMajorMessage(s(t), now, { level: 1 }).notification.title;
  assert.equal(baslik("Cumhurbaşkanı Erdoğan: Yarısı Bizden kampanyamızı İzmir'de de başlatıyoruz"), 'ÖNEMLİ GELİŞME');
  for (const t of ["Pendik'te binada doğal gaz patlaması: Yaralılar var", "Merkez Bankası faizi yüzde 35'e indirdi", 'İçişleri Bakanı istifa etti', "İstanbul Boğazı'nda gemi trafiği askıya alındı", "Van'da 5,4 büyüklüğünde deprem"]) assert.equal(baslik(t), 'SON DAKİKA', t);
});
