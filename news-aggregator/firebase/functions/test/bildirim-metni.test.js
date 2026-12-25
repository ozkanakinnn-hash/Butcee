const test = require('node:test');
const assert = require('node:assert/strict');
const bm = require('../src/bildirim-metni');
const gh = require('../src/gonderilen');

// 25 Aralık 2026: "⚡ ÖNEMLİ GELİŞME / Kupada son 16 turu kuraları çekildi / 4 kaynakta" bildirimi üzerine
const KUPA = { ai_title: 'Kupada son 16 turu kuraları çekildi', brief: { text: 'Kupa organizasyonunda bir üst turdaki eşleşmeler gerçekleştirilen kura çekimiyle netleşti. Futbol takımlarının rakipleri düzenlenen törenle belirlendi.' } };
const BOGAZ = { ai_title: "İstanbul Boğazı'nda gemi trafiği geçici olarak durduruldu", bildirim_baslik: "Boğaz'da gemi trafiği durduruldu",
  brief: { text: "Karadeniz açıklarında saldırıya uğrayan yük gemisinin geçişi sebebiyle İstanbul Boğazı'nda gemi trafiğine ara verildi. Geçiş akşam saatlerinde tamamlanacak. Üçüncü cümle bildirime girmez." } };
const mesaj = (etiket, id = 'a', o = {}) => ({ condition: "'news_son-dakika' in topics && 'calm' in topics", notification: { title: etiket, body: 'Yayıncı başlığı\nKaynak: AA' }, data: { type: 'article', article_id: id, title: 'Yayıncı başlığı' }, ...o });

test('bildirim: üstte haber, altta 1–2 cümle özet ve kaynak; emoji ve etiket yok', () => {
  const m = bm.bicimle(mesaj('ÖNEMLİ GELİŞME'), BOGAZ);
  assert.equal(m.notification.title, 'ÖNEMLİ GELİŞME', 'bildirimin adı üst satırda durur');
  assert.equal(m.notification.body, "Boğaz'da gemi trafiği durduruldu\nKaradeniz açıklarında saldırıya uğrayan yük gemisinin geçişi sebebiyle İstanbul Boğazı'nda gemi trafiğine ara verildi. Geçiş akşam saatlerinde tamamlanacak.\nKaynak: AA");
  assert.equal(m.haber.baslik, BOGAZ.ai_title, 'hafıza ve rapor uzun başlığı tutar');
  const sd = bm.bicimle(mesaj('SON DAKİKA'), BOGAZ).notification;
  assert.equal(sd.title, 'SON DAKİKA');
  assert.ok(sd.body.startsWith("Boğaz'da gemi trafiği durduruldu\nKaradeniz açıklarında"));
  const b = bm.bicimle(mesaj('Sabah Bülteni'), { ...BOGAZ, bildirim_baslik: '' }).notification;
  assert.equal(b.title, 'Sabah Bülteni');
  assert.ok(b.body.startsWith(`${BOGAZ.ai_title}\n`), 'kısa başlık yoksa tam başlık');
  assert.match(b.body, /\nKaynak: AA$/);
  // Son dakikada özet yoksa ya da belge okunamadıysa: başlık + kaynak, bildirim hemen gider
  for (const a of [null, {}]) assert.deepEqual(bm.bicimle(mesaj('SON DAKİKA'), a).notification, { title: 'SON DAKİKA', body: 'Yayıncı başlığı\nKaynak: AA' });
});

test('bütün bildirim başlıkları üst satırda aynen kalır (bültenlerin hepsi, son dakika, önemli gelişme, kategori)', () => {
  for (const ad of ['Sabah Bülteni', 'Öğle Bülteni', 'Akşam Bülteni', 'Gece Bülteni', 'SON DAKİKA', 'ÖNEMLİ GELİŞME', 'Ekonomi']) {
    const n = bm.bicimle(mesaj(ad), BOGAZ).notification;
    assert.equal(n.title, ad);
    assert.ok(n.body.startsWith("Boğaz'da gemi trafiği durduruldu\nKaradeniz"), ad);
  }
});

test('özet cümle ortasından kesilmez; kısaltmalar cümle sonu sayılmaz', () => {
  assert.equal(bm.kisaOzet('Prof. Dr. Ali Kaya, 3. Lig maçında 2.500 kişiyi inceledi. İkinci cümle.'), 'Prof. Dr. Ali Kaya, 3. Lig maçında 2.500 kişiyi inceledi. İkinci cümle.');
  const uzun = `${'Merkez Bankası politika faizini değiştirmedi ve kararını '.repeat(3)}açıkladı.`;
  assert.equal(bm.kisaOzet(`${uzun} ${uzun}`), uzun, 'iki cümle sığmıyorsa yalnız ilki');
  assert.equal(bm.kisaOzet(''), '');
});

test('içi boş özet: somut bilgi yok ya da başlığın tekrarı', () => {
  const bos = (a) => bm.bosOzet(bm.kisaOzet(a.brief.text), a.ai_title);
  assert.equal(bos(KUPA), 'somut bilgi yok');
  assert.equal(bos(BOGAZ), '');
  assert.equal(bm.bosOzet('Apple, iPhone Duo modeli için resmi bakım kılavuzu yayımladı.', 'Apple, iPhone Duo için resmi bakım kılavuzu yayımladı'), 'başlığın tekrarı');
  assert.equal(bm.bosOzet("Galatasaray, son 16 turunda Trabzonspor ile eşleşti; maçlar 12 Ocak'ta başlayacak.", KUPA.ai_title), '');
  assert.equal(bm.bosOzet('', 'x'), 'özet yok');
  assert.equal(bm.bosOzet('Görevini bıraktığını duyuran isim Fenerbahçe yönetiminde yer alıyordu. İstifa kararı, kulüp içinde üst düzey bir makamın boşalmasına yol açtı.', "Fenerbahçe'de istifa kararı"), 'adını vermeden anlatıyor');
});

test('bekletme: özeti yok/boş haber döner; son dakika ve okunamayan belge engellenmez', async () => {
  const docs = { 'articles/k': KUPA, 'articles/b': BOGAZ, 'articles/y': { title: 'x' } };
  const db = { doc: (p) => ({ get: async () => { if (p === 'articles/hata') throw new Error('ağ'); return { data: () => docs[p] }; } }) };
  const r = await bm.bosHaberler(db, [mesaj('ÖNEMLİ GELİŞME', 'k'), mesaj('Gündem', 'b'), mesaj('Gündem', 'y'), mesaj('SON DAKİKA', 'k'), mesaj('Gündem', 'hata')]);
  assert.deepEqual(r.map((x) => [x.id, x.neden]), [['k', 'somut bilgi yok'], ['y', 'özet yok']]);
});

test('plan: atlanan haber seçilmez ve "gönderildi" sayılmaz; sıradaki haber gider, sonra yeniden aday olur', () => {
  const { planNotifications } = require('../src/notify');
  const { Timestamp } = require('firebase-admin/firestore');
  const NOW = Date.parse('2026-11-06T12:00:00Z');
  const cats = new Map([['gundem', { name: 'Gündem' }], ['spor', { name: 'Spor' }]]);
  const h = (id, cat, title) => ['AA', 'NTV', 'TRT', 'Dünya'].map((s, i) => ({ id: `${id}${i}`, data: { title, summary: '', original_url: `https://x.com/${id}${i}`, source_name: s, category_id: { id: cat }, published_at: Timestamp.fromMillis(NOW - 20 * 60_000) } }));
  const results = [{ addedArticles: [...h('k', 'spor', 'Ziraat Türkiye Kupası son 16 turu kuraları çekildi'), ...h('b', 'gundem', "Meclis'te yeni bütçe teklifi kabul edildi")] }];
  const ilk = planNotifications({ results, categories: cats, now: NOW });
  const idler = (p) => [...new Set(p.messages.map((m) => m.data.article_id))];
  const hepsi = idler(ilk);
  assert.ok(hepsi.length);
  const atla = new Set([hepsi[0]]);
  const iki = planNotifications({ results, categories: cats, now: NOW, atla });
  assert.ok(!idler(iki).includes(hepsi[0]));
  assert.ok(iki.messages.length, 'öteki haber gider');
  assert.equal(iki.nextState.stories.find((s) => s.id === hepsi[0]).notified_ms, undefined, 'özeti düzelince yeniden aday');
});

test('tekrar: aynı olayın gelişmesi ancak yeni rakam/ad taşıyorsa; özeti aynı olayı anlatan farklı başlık da tekrardır', () => {
  const now = Date.now();
  const k = (id, baslik, ozet, tur = 'onemli') => gh.kayit({ ...mesaj('x', id), haber: { baslik, ozet } }, { now, tur });
  const a = k('s1', 'Konya’da bina çöktü', "Konya'nın Selçuklu ilçesinde 5 katlı bina çöktü, 2 kişi hayatını kaybetti.");
  assert.equal(gh.engel([a], k('s1', 'Çöken binada arama sürüyor', "Konya'nın Selçuklu ilçesinde çöken 5 katlı binada arama sürüyor, 2 kişi hayatını kaybetti.", 'gelisme'), now), 'yeni bilgi yok');
  assert.equal(gh.engel([a], k('s1', 'Çöken binada can kaybı arttı', "Konya'nın Selçuklu ilçesindeki binada can kaybı 7 oldu.", 'gelisme'), now), '');
  const x = k('s2', 'Türkiye Hava Kuvvetleri: KAAN P1 ilk uçuşunu yaptı', "Milli savaş uçağı KAAN'ın P1 prototipi ilk test uçuşunu Ankara'da başarıyla tamamladı.");
  const y = k('s3', 'Türk mühendisliğinin gurur anı', "Milli savaş uçağı KAAN'ın P1 prototipi Ankara'da ilk test uçuşunu tamamladı.");
  assert.equal(gh.engel([x], y, now), 'aynı olay 24 saat içinde gitti (özet)');
});

test('bildirim metinlerinde emoji yok (deprem, maç, fiyat alarmı, bülten adı)', () => {
  const E = /\p{Extended_Pictographic}/u;
  const fb = require('../src/football');
  const mac = { fixture_id: 1, home: { id: 'a', name: 'A' }, away: { id: 'b', name: 'B' }, goals: { home: 1, away: 0 }, status: {} };
  for (const type of ['goal', 'goal_cancelled', 'red_card', 'kickoff', 'halftime', 'second_half', 'fulltime']) {
    const n = fb.buildMatchMessage({ type, side: 'home' }, mac).notification;
    assert.ok(!E.test(n.title + n.body), n.title);
  }
  const q = require('../src/earthquake').buildQuakeMessage({ id: 'q', mag: 5.2, depth: 7, place: 'Malatya', time_ms: Date.now(), source: 'AFAD', lat: 38, lon: 38 });
  assert.ok(!E.test(q.notification.title), q.notification.title);
  for (let s = 0; s < 24; s += 1) assert.ok(!E.test(require('../src/notify').bultenAdi(Date.UTC(2026, 11, 25, s))));
});

test('yanlış yazılmış özel ad yakalanır; ekli hâller ve kaynakta geçen adlar sorun değil', () => {
  const { yanlisAd } = require('../src/editor-ozet');
  const s = ['Eski Eyüpsultan Belediye Başkanı Mithat Bülent Özmen tahliye edildi', 'Sağlık Bakanlığı açıkladı'];
  assert.equal(yanlisAd('Eyüpsultan Belediye Başkanı Mithat Bülten Özmen tahliye edildi.', s), 'Bülten ≠ Bülent');
  assert.equal(yanlisAd("Mithat Bülent Özmen'in tahliyesini Bakanlık doğruladı; Belediyesi ve Başkanlar.", s), '');
});
