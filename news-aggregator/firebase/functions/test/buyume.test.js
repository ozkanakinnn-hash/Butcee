'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const xg = require('../src/x-gonder');
const pf = require('../src/performans');

test('linkToReply: bağlantı ana metinden çıkar, yanıta gider', () => {
  assert.equal(xg.linkToReply('Başlık https://aa.com.tr/x', {}), null, 'varsayılan kapalı');
  const d = xg.linkToReply('SON DAKİKA | Başlık\n\nKaynak: AA\nhttps://aa.com.tr/x', { x_link_yanit: true });
  assert.equal(d[0], 'SON DAKİKA | Başlık\n\nKaynak: AA');
  assert.equal(d[1], '🔗 Haberin devamı: https://aa.com.tr/x');
});

test('linkToReply: uygulama bağlantısı, kapatma ve bağlantısız metin', () => {
  const d = xg.linkToReply('Başlık https://a.b/c', { x_link_yanit: true, x_uygulama_link: 'https://app.link' });
  assert.match(d[1], /Haber Akışı https:\/\/app\.link$/);
  assert.equal(xg.linkToReply('Başlık https://a.b/c', { x_link_yanit: false }), null);
  assert.equal(xg.linkToReply('Gece Akışı | 8 Aralık\n- madde', { x_link_yanit: true }), null);
});

test('bufferPost: tek gönderi dizi olarak gider, mevcut dizi korunur', async () => {
  let sent;
  const fetchImpl = async (_u, o) => { sent = JSON.parse(o.body).variables.input; return { ok: true, json: async () => ({ data: { createPost: { __typename: 'PostActionSuccess', post: { id: '1' } } } }) }; };
  await xg.bufferPost({ metin: 'Başlık https://a.b/c' }, { key: 'k', fetchImpl, config: { x_link_yanit: true } });
  assert.equal(sent.text, 'Başlık');
  assert.equal(sent.metadata.twitter.thread.length, 2);
  await xg.bufferPost({ metin: 'A https://a.b', dizi: ['A https://a.b', 'B'] }, { key: 'k', fetchImpl });
  assert.equal(sent.metadata.twitter.thread[1].text, 'B');
});

test('gelirText: son 13 hafta toplanır, eşikler', () => {
  const hist = {};
  for (let i = 0; i < 15; i++) hist[`2026-${String(i + 1).padStart(2, '0')}-01`] = 400000;
  const t = pf.gelirText(hist, { x_onayli_takipci: 600 });
  assert.match(t, /5\.200\.000 \/ 5\.000\.000/);
  assert.match(t, /Eşikler tamam/);
  assert.match(pf.gelirText({ a: 1000 }, {}), /elle girin/);
});
