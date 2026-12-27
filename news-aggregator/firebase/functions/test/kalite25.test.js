'use strict';

/** 25 Aralık 2026: yayındaki 50 haberin incelemesinde görülen gerçek kusurlar. */
const test = require('node:test');
const assert = require('node:assert/strict');
const { storyTokens, sameStory, haberDegil } = require('../src/importance');
const { sentenceCaseTr } = require('../src/text');
const g = require('../src/gorsel');
const e = require('../src/editor-ozet');

test('eşleştirme: kesme ekleri ("nda") ortak kelime sayılmaz; farklı kupa haberleri birleşmez', () => {
  const kura = storyTokens("Son dakika... Türkiye Kupası'nda kura çekimi! Fenerbahçe, Galatasaray, Beşiktaş ve Trabzonspor'un rakipleri belli oldu");
  assert.ok(!sameStory(kura, storyTokens("Galatasaray Çağdaş Faktoring Türkiye Kupası'nda finalde")));
  assert.ok(sameStory(kura, storyTokens("Türkiye Kupası'nda eşleşmeler: Fenerbahçe, Galatasaray ve Beşiktaş'ın rakipleri belli oldu")));
  assert.ok(!sameStory(storyTokens("Saraybosna'daki restoran yangınında 3 kişi hayatını kaybetti"), storyTokens("Konya'daki faciada 3 kişi hayatını kaybetmişti! Güçlendirme yapan firma sahibinin ifadesi ortaya çıktı")));
  assert.ok(!sameStory(storyTokens('Trafik kazasında 3 kişi hayatını kaybetti'), storyTokens('Yangında 3 kişi hayatını kaybetti')));
  assert.ok(!storyTokens('Konya’da bina').includes('da'));
  assert.ok(sameStory(storyTokens("Konya'da çöken binaya ilişkin 1 tutuklama"), storyTokens("Konya'daki çöken binada firma sahibi tutuklandı")));
});

test('başlık düzeni: özel adın ilk kelimesi küçülmez, tek kalan cins isim küçülür', () => {
  const src = ['Dünya Etnospor Birliği Başkanı Necmeddin Bilal Erdoğan, Rusya Devlet Başkanı Putin ile görüştü'];
  assert.equal(sentenceCaseTr("Putin ile Dünya Etnospor Birliği Başkanı Moskova'da görüştü", src), "Putin ile Dünya Etnospor Birliği Başkanı Moskova'da görüştü");
  assert.equal(sentenceCaseTr("Trabzonspor'un süper Lig karnesi açıklandı", ["İşte Trabzonspor'un karnesi"]), "Trabzonspor'un Süper Lig karnesi açıklandı");
  assert.equal(sentenceCaseTr('Kartepe’de Otomobil aydınlatma direğine çarptı', ['Satın aldığı otomobili mezarı oldu']), 'Kartepe’de otomobil aydınlatma direğine çarptı');
  assert.equal(sentenceCaseTr('IEA Başkanı Birol, Elektrik çağında bakırın kritik rolüne dikkat çekti', ["UIEA Başkanı Birol'dan elektrik çağında bakır vurgusu"]), 'IEA Başkanı Birol, elektrik çağında bakırın kritik rolüne dikkat çekti');
  assert.equal(sentenceCaseTr('Merkez Bankası faizi sabit tuttu', ['merkez bankası faizi']), 'Merkez Bankası faizi sabit tuttu');
});

test('haber olmayan içerik elenir; "Burcu" adı ve gerçek haber kalır', () => {
  for (const t of ['Burcuna göre hangi Harry Potter karakterisin?', "Ekonominin gündemi Ekonomi Masası'nda", '26 Aralık günlük burç yorumları']) assert.ok(haberDegil(t), t);
  for (const t of ['Burcu Esmersoy evlendi', 'Bakanlık yeni programı açıkladı', 'Merkez Bankası faiz kararını açıkladı', 'Fenerbahçe hangi takımla eşleşti?']) assert.ok(!haberDegil(t), t);
});

test('bozuk Türkçe başlık ve özet yayına girmez', () => {
  assert.ok(e.bozukDil('Konya’da bina çöküşüyle 1 tanesi tutuklandı'));
  assert.ok(e.bozukDil('Sürücü hastanede kaldırıldıktan sonra öldü'));
  assert.equal(e.bozukDil('Sürücü hastaneye kaldırıldı, adım adım inceleme başladı'), '');
  const story = { id: 'a', title: "Konya'da çöken binaya ilişkin 1 tutuklama", srcs: ['A', 'B'], more: [] };
  const v = e.validate({ ozet: "Konya'nın Karatay ilçesinde kısmen çöken binayla ilgili soruşturmada bir şüpheli tutuklandı.", noktalar: [], neden: '', baslik: 'Konya’da bina çöküşüyle 1 tanesi tutuklandı', kisa: '', konu: 'Gündem', haber_degil: false }, story);
  assert.ok(v.brief);
  assert.equal(v.title, '');
  assert.equal(v.konu, 'gundem');
  assert.equal(v.haberDegil, false);
  assert.equal(e.validate({ ozet: 'x' }, story).brief, null);
});

test('görsel: boş oda ve yalnız genel kelimesi tutan fotoğraf alınmaz; ilçe haberine belediye binası konmaz', async () => {
  assert.ok(!g.pixabayRelevant('tracks, steel, rails, journey, travel', 'travel tourist'));
  assert.ok(!g.pixabayRelevant('chairs, table, meeting', 'press meeting'));
  assert.ok(g.pixabayRelevant('chess, pieces, board', 'chess board'));
  const f = async (url) => ({ ok: true, json: async () => ({ query: { pages: [/wikipedia/.test(url) ? { pageimage: 'Kartepe_Belediyesi.jpg' }
    : { title: 'File:Kartepe Belediyesi.jpg', imageinfo: [{ mime: 'image/jpeg', width: 1600, height: 900, url: 'u', extmetadata: { LicenseShortName: { value: 'CC BY-SA 4.0' } } }] }] } }) });
  assert.equal(await g.entityImage(f, 'Kartepe'), null);
  assert.ok(await g.entityImage(f, 'Kartepe Belediyesi'));
});

test('konu düzeltme: yalnız genel sekmeler arasında taşır; son dakikada dönüş sekmesini değiştirir', async () => {
  const db = (a) => ({ yazilan: null, doc(p) { const o = this; return { path: p, id: p.split('/').pop(), get: async () => ({ data: () => a }), update: async (u) => { o.yazilan = u; } }; } });
  const kat = (id) => ({ id });
  let d = db({ category_id: kat('ekonomi') });
  assert.equal(await e.konuUygula(d, 'x', 'dunya'), 'taşındı');
  assert.equal(d.yazilan.category_id.path, 'categories/dunya');
  d = db({ category_id: kat('besiktas') });
  await e.konuUygula(d, 'x', 'gundem');
  assert.equal(d.yazilan, null);
  d = db({ category_id: kat('son-dakika'), kategori_once: 'gundem' });
  await e.konuUygula(d, 'x', 'dunya');
  assert.deepEqual(d.yazilan, { kategori_once: 'dunya' });
});

test('haber yazımında gpt-oss modelleri en son denenir', async () => {
  const cagri = [];
  const fetchImpl = async (url, o) => { cagri.push(/groq/.test(url) ? JSON.parse(o.body).model : 'gemini'); return { ok: false, status: 500, text: async () => 'x', headers: { get: () => null }, json: async () => ({}) }; };
  await require('../src/gemini').generate('deneme', { config: { enabled: true, groq_models: ['openai/gpt-oss-120b', 'qwen/qwen3.8-27b', 'openai/gpt-oss-20b'] }, groqKey: 'k', apiKey: 'g', fetchImpl, role: 'dosya', retryDelayMs: 1 });
  assert.equal(cagri[0], 'qwen/qwen3.8-27b');
  assert.ok(cagri.indexOf('gemini') < cagri.indexOf('openai/gpt-oss-120b'));
  assert.equal(cagri.at(-1), 'openai/gpt-oss-20b');
  assert.ok(cagri.indexOf('gemini') < cagri.indexOf('openai/gpt-oss-20b'));
});

test('başka olayı anlatan yayıncı: yalnız gerçek yayıncı adı alınır, haberin kendi kaynağı sayılmaz', () => {
  const story = { id: 'k', title: 'Satın aldığı otomobili mezarı oldu', source: 'Habertürk', srcs: ['Habertürk', 'NTV'], more: [] };
  const v = e.validate({ ozet: "Kocaeli'nin Kartepe ilçesinde aydınlatma direğine çarpan otomobilin sürücüsü yaşamını yitirdi.", noktalar: [], neden: '', baslik: "Kartepe'de otomobil direğe çarptı", kisa: '', farkli: ['ntv', 'Habertürk', 'Uydurma'] }, story);
  assert.deepEqual(v.farkli, ['NTV']);
});

test('26 Aralık: genel kalıplar iki ayrı olayı birleştirmez', () => {
  const ayni = (a, b) => sameStory(storyTokens(a), storyTokens(b));
  assert.ok(!ayni("Faciada acı bilanço ağırlaşıyor: Hayatını kaybedenlerin sayısı 5'e yükseldi", "Gazze'de katil İsrail saldırılarında hayatını kaybedenlerin sayısı 74 bin 982'ye yükseldi"));
  assert.ok(!ayni('İBB soruşturmasında yeni aşama: 27 şüpheli adliyeye sevk edildi', "Konya'da yıkılan bina: Gözaltına alınan şüpheliler adliyeye sevk edildi"));
  assert.ok(ayni("Ankara'da 'sanal tetik' operasyonlarında 11 kişi gözaltına alındı", 'Başkentte "sanal tetik" operasyonlarında 11 şüpheli gözaltına alındı'));
});

test('26 Aralık: modelin bize yazdığı not yayına girmez', () => {
  assert.ok(e.icNot('Farklı olayları bildiren başlıklar tespit edilmiştir. Gazze’de can kaybı arttı.'));
  assert.ok(e.icNot('Verilen metinlerde ayrıntı yok.'));
  for (const t of ['Zirvede enerji ve ticaret başlıkları ele alındı.', 'Fed kararının ardından piyasalar farklı yönlere hareket etti.', 'Bakan, konunun ayrıntılarını yarın açıklayacak.']) assert.ok(!e.icNot(t), t);
  assert.ok(e.bozukDil('Erdoğan ile Guterres telefonda bir araya geldi'));
});

test('26 Aralık: "Ad:" öneki yalnız gerektiğinde', () => {
  assert.ok(!e.onekGerekir('Uğur Fora', "Beşiktaş'ın kupa rakibi Kasımpaşa oldu", ['Uğur Fora: Takımımız üç kulvarda da emin adımlarla ilerliyor']));
  assert.ok(!e.onekGerekir('Mehmet Burak Kutluğ', 'Galatasaray yöneticisinden kura değerlendirmesi', []));
  assert.ok(!e.onekGerekir('İran Dışişleri Bakanı Erakçi', "Arakçi, ABD'den ateşkes için ciddi girişim yok", []));
  assert.ok(e.onekGerekir('Sağlık Bakanlığı', 'Solunum yolu artışı mevsimsel, salgın durumu yok', ['Sağlık Bakanlığı: Salgın yok']));
  assert.ok(e.onekGerekir('Özgür Özel', 'Erken seçim için imza toplanacak', ['Özgür Özel: Erken seçim için imza toplayacağız']));
});

test('26 Aralık: "gundem" işareti spor, magazin ve dış haberi bozmaz', () => {
  assert.ok(!e.konuGecerli('spor', 'gundem', "Bahçeşehir Koleji, Trabzonspor'u yendi"));
  assert.ok(!e.konuGecerli('dunya', 'gundem', 'Kuveyt İHA saldırısını açıkladı'));
  assert.ok(!e.konuGecerli('magazin', 'gundem', 'Oyuncu vefat etti'));
  assert.ok(!e.konuGecerli('ekonomi', 'gundem', "Kacır: 'Made in Europe' eksik kalır"));
  assert.ok(e.konuGecerli('ekonomi', 'gundem', "Uludağ'da telesiyej arızası"));
  assert.ok(e.konuGecerli('gundem', 'dunya', "Gazze'de can kaybı arttı"));
});
