'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { detectCities, citiesFor } = require('../src/cities');
const { mergeStories, storyItems } = require('../src/importance');

test('il tespiti: ekli hâller, belirsiz iller yalnız kesin kalıpla', () => {
  assert.deepEqual(detectCities("İzmir'de fırtına: okullar tatil"), ['izmir']);
  assert.deepEqual(detectCities('Kahramanmaraş ve Hatay\'da deprem tatbikatı'), ['kahramanmaras', 'hatay']);
  assert.deepEqual(detectCities('Ordu komutanı açıklama yaptı'), []);
  assert.deepEqual(detectCities("Ordu'da sel uyarısı"), ['ordu']);
  assert.deepEqual(detectCities('Batman filmi vizyonda'), []);
  assert.deepEqual(detectCities("Van Gölü'nde inci kefali"), ['van']);
  assert.deepEqual(detectCities('aydın bir gelecek için'), []);
});

test('kaynağın ili başa yazılır, en fazla 3 il', () => {
  assert.deepEqual(citiesFor({ title: 'Ankara ve Konya yolu kapandı', sourceCity: 'manisa' }), ['manisa', 'ankara', 'konya']);
  assert.deepEqual(citiesFor({ title: 'Faiz kararı açıklandı' }), []);
});

const art = (id, title, src, iso) => ({
  id,
  data: { title, summary: '', source_name: src, original_url: `https://x/${id}`, published_at: { toMillis: () => Date.parse(iso) } },
});

test('olay dosyası: yayıncı başlıkları, zayıf eşleşme ve 36 saat penceresi', () => {
  const now = Date.parse('2026-12-02T09:00:00Z');
  const { stories } = mergeStories([], [
    art('a', "İzmir'de fırtına okullar iki gün tatil edildi", 'AA', '2026-12-02T05:12:00Z'),
    art('b', "Fırtına İzmir'i vurdu okullar tatil edildi 14 yaralı", 'NTV', '2026-12-02T05:20:00Z'),
    art('c', 'İzmir okullar tatil', 'Ege Postası', '2026-12-02T05:31:00Z'),
  ], { now });
  assert.equal(stories.length, 1);
  const items = storyItems(stories[0]);
  assert.deepEqual(items.map((i) => i.s), ['AA', 'NTV', 'Ege Postası']);
  assert.equal(items[0].t, "İzmir'de fırtına okullar iki gün tatil edildi");
  assert.ok(items.every((i) => typeof i.ms === 'number'));

  // 36 saatten eski bir haber aynı hikâyeye düşse de karşılaştırmaya girmez
  const old = mergeStories(stories, [art('d', "İzmir'de fırtına okullar tatil edildi", 'Habertürk', '2026-12-04T05:00:00Z')], { now: Date.parse('2026-12-04T06:00:00Z') });
  assert.ok(!storyItems(old.stories[0]).some((i) => i.id === 'd'));
});
