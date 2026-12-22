// Davet sayfası uçtan uca: firebase emulators:exec --only auth,firestore,hosting --project demo-tesrif "node web/test/page.test.mjs"   (SHOTS=klasör görüntü yazar)
import { createRequire } from 'node:module'
const { chromium } = createRequire(import.meta.url)('playwright')
const P = 'demo-tesrif', N = `projects/${P}/databases/(default)/documents`, DB = `http://127.0.0.1:8080/v1/${N}`, WEB = 'http://127.0.0.1:5000', J = { 'content-type': 'application/json' }
let ok = 0, bad = 0; const is = (n, g, w) => { if (g === w) ok++; else { bad++; console.log('KALDI', n, '→', g, '≠', w) } }
const u = await (await fetch('http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signUp?key=x', { method: 'POST', headers: J, body: '{"returnSecureToken":true}' })).json(), auth = { ...J, authorization: `Bearer ${u.idToken}` }
const put = async (path, f, at = true) => { const r = await fetch(`${DB}:commit`, { method: 'POST', headers: auth, body: JSON.stringify({ writes: [{ update: { name: `${N}/${path}`, fields: Object.fromEntries(Object.entries(f).map(([k, v]) => [k, typeof v === 'boolean' ? { booleanValue: v } : v.b ? { bytesValue: v.b } : { stringValue: v }])) }, ...(at && { updateTransforms: [{ fieldPath: 'at', setToServerValue: 'REQUEST_TIME' }] }) }] }) }); if (!r.ok) throw new Error(path + ' ' + await r.text()) }
const replies = async c => ((await (await fetch(`${DB}/invites/${c}/replies`, { headers: auth })).json()).documents || []).map(d => ({ name: d.fields.name.stringValue, ...JSON.parse(d.fields.json.stringValue) }))
const base = { v: 1, type: 'dugun', a: 'Zeynep', b: 'Mert', lead: 'Düğünümüze davetlisiniz', fam1: 'Ayşe & Ali\nYılmaz', fam2: 'Gül & Can\nÖztürk', msg: 'Birlikte çıktığımız bu yolun ilk gününde sizi de aramızda görmekten mutluluk duyarız.', design: 'nar', lang: 'tr', tz: 'Europe/Istanbul',
  cers: [{ id: 'c2', name: 'Düğün', start: '2027-06-12T19:30', end: '2027-06-12T23:30', venue: 'Boğaz Bahçe', addr: 'Sahil Yolu 12, Beykoz, İstanbul', map: 'javascript:alert(1)' }, { id: 'c1', name: 'Kına gecesi', start: '2027-06-10T20:00', venue: 'Yılmaz Ailesi Evi', addr: 'Üsküdar, İstanbul' }],
  main: 'c2', rsvp: true, kids: true, deadline: '2027-05-30', iban: { no: 'TR330006100519786457841326', name: 'Zeynep Yılmaz' }, album: 'https://photos.app.goo.gl/ornek', contact: { name: 'Mert', tel: '0532 000 00 00' } }
const inv = (c, i, rsvp = true, open = true) => put(`invites/${c}`, { owner: u.localId, json: JSON.stringify(i), open, rsvp })
const G = 'Misafir1234567890abc'
await Promise.all([inv('AAAAAAAAA1', base), inv('AAAAAAAAA2', { ...base, a: '<img src=x onerror=window.__xss=1>', b: '', lang: 'en', design: 'foto-krem', cover: true, cers: [base.cers[0]], kids: false }), inv('AAAAAAAAA3', base, false), inv('AAAAAAAAA4', base, true, false), inv('AAAAAAAAA5', { ...base, a: 'Muhammed Abdurrahman', b: 'Fatmanur Şerife Gülümser', msg: base.msg.repeat(4), design: 'kemer-gul' })])
await put(`invites/AAAAAAAAA1/links/${G}`, { name: 'Ahmet Bey ve Ailesi' }, false)
const b = await chromium.launch(), shots = process.env.SHOTS
{ const c = await b.newPage({ viewport: { width: 600, height: 700 } }); await c.setContent('<canvas width=600 height=700></canvas>'); const jpg = await c.evaluate(() => { const x = document.querySelector('canvas').getContext('2d'), g = x.createLinearGradient(0, 0, 600, 700); g.addColorStop(0, '#c9a48a'); g.addColorStop(1, '#5a3b46'); x.fillStyle = g; x.fillRect(0, 0, 600, 700); return document.querySelector('canvas').toDataURL('image/jpeg', .8).split(',')[1] }); await put('invites/AAAAAAAAA2/media/cover', { jpg: { b: jpg } }, false); await c.close() }
const open = async (path, o = {}) => { const x = await b.newContext({ viewport: { width: 390, height: 844 }, deviceScaleFactor: 1.5, locale: 'tr-TR', timezoneId: 'America/New_York', acceptDownloads: true, ...o }), p = await x.newPage(); p.errs = []; p.on('pageerror', e => p.errs.push(String(e))); p.on('console', m => m.type() === 'error' && p.errs.push(m.text())); await p.goto(WEB + path); return p }
const enter = async p => { await p.getByRole('button', { name: /Daveti aç|Open invitation/ }).last().click(); await p.locator('.page.in').waitFor(); await p.locator('.cover').waitFor({ state: 'detached' }) }
const wide = p => p.evaluate(() => document.documentElement.scrollWidth <= innerWidth)

{ // kişiye özel bağlantı, iki tören, ayrı yanıt
  const p = await open(`/AAAAAAAAA1?g=${G}`); await p.locator('.envbtn').waitFor(); if (shots) { await p.waitForTimeout(400); await p.screenshot({ path: `${shots}/zarf.png` }) }
  is('zarfta ad', await p.locator('.dear').textContent(), 'Sayın Ahmet Bey ve Ailesi'); if (shots) { await p.locator('.envbtn').click(); await p.waitForTimeout(1050); await p.screenshot({ path: `${shots}/zarf2.png` }); await p.locator('.cover').waitFor({ state: 'detached' }) } else await enter(p)
  is('kartta ana tören', await p.locator('.when').textContent(), '12 Haziran 2027 Cumartesi, 19.30')
  is('törenler sıralı', (await p.locator('.cer h3').allTextContents()).join(), 'Kına gecesi,Düğün')
  is('saat etkinlik yerinde', (await p.locator('.cer').nth(1).textContent()).includes('12 Haziran 2027 Cumartesi, 19.30'), true)
  is('javascript bağlantısı kullanılmaz', (await p.locator('.cer').nth(1).getByText('Yol tarifi').getAttribute('href')).startsWith('https://www.google.com/maps/'), true)
  is('google takvim UTC', (await p.locator('.cer').nth(1).getByText('Google Takvim').getAttribute('href')).includes('20270612T163000Z%2F20270612T203000Z'), true)
  const [dl] = await Promise.all([p.waitForEvent('download'), p.locator('.cer').nth(1).getByText('Takvime ekle').click()]); const s = (await (await dl.createReadStream()).toArray()).join(''); is('ics başlangıç', s.includes('DTSTART:20270612T163000Z\r\n'), true); is('ics satır ≤75', s.split('\r\n').every(l => Buffer.byteLength(l) <= 75), true)
  is('ad dolu gelir', await p.locator('#ad').inputValue(), 'Ahmet Bey ve Ailesi')
  await p.getByRole('button', { name: 'Yanıtı gönder' }).click(); is('seçim istenir', await p.locator('.rsvp .err').textContent(), 'Her tören için bir seçim yapın.')
  await p.locator('fieldset').nth(0).getByRole('radio', { name: 'Gelemiyorum' }).check(); is('gelmeyene kişi sorulmaz', await p.locator('.people').isVisible(), false)
  await p.locator('fieldset').nth(1).getByRole('radio', { name: 'Geliyorum' }).check(); await p.getByRole('button', { name: 'Yetişkin: Artır' }).click(); await p.getByRole('button', { name: 'Çocuk: Artır' }).click(); await p.locator('#not').fill('Tebrikler!')
  if (shots) { await p.setViewportSize({ width: 390, height: 844 }); await p.screenshot({ path: `${shots}/sayfa.png`, fullPage: true }) }
  await p.getByRole('button', { name: 'Yanıtı gönder' }).click(); await p.getByText('Yanıtınız iletildi.').waitFor()
  is('yanıt ev sahibinde', JSON.stringify(await replies('AAAAAAAAA1')), JSON.stringify([{ name: 'Ahmet Bey ve Ailesi', a: { c1: false, c2: true }, n: 2, k: 1, note: 'Tebrikler!', g: G }]))
  await p.reload(); await enter(p); await p.getByRole('button', { name: 'Yanıtımı değiştir' }).click(); await p.locator('fieldset').nth(1).getByRole('radio', { name: 'Gelemiyorum' }).check(); await p.getByRole('button', { name: 'Yanıtı güncelle' }).click(); await p.getByText('Haber verdiğiniz için').waitFor()
  const r = await replies('AAAAAAAAA1'); is('yanıt güncellenir, çoğalmaz', `${r.length} ${r[0].n} ${r[0].a.c2}`, '1 0 false')
  await p.getByRole('button', { name: 'Bu daveti bildir' }).click(); await p.locator('#neden').fill('deneme'); await p.getByRole('button', { name: 'Bildir', exact: true }).click(); await p.getByText('Bildiriminiz alındı.').waitFor()
  is('taşma yok', await wide(p), true); is('hata yok', p.errs.join(), '')
}
{ // html içerik, İngilizce, kapak fotoğrafı, küçük ekran, hareket azaltma
  const p = await open('/AAAAAAAAA2', { viewport: { width: 320, height: 640 }, reducedMotion: 'reduce' }); await enter(p)
  is('html basılmaz', await p.evaluate(() => window.__xss), undefined); is('ad metin olarak', await p.locator('.card .nm').textContent(), '<img src=x onerror=window.__xss=1>')
  is('İngilizce', await p.getByRole('heading', { name: 'Will you join us?' }).isVisible(), true); is('çocuk sorulmaz', await p.getByText('Children').count(), 0); is('kapak görünür', await p.locator('.slot img').evaluate(e => e.complete && e.naturalWidth > 0), true); is('320 taşma yok', await wide(p), true); is('hata yok 2', p.errs.join(), '')
  if (shots) await p.screenshot({ path: `${shots}/kucuk.png`, fullPage: true })
}
{ const p = await open('/AAAAAAAAA3'); await enter(p); is('kapalı yanıt', await p.getByText('Yanıt alımı kapandı.').isVisible(), true) }
{ const p = await open('/AAAAAAAAA4'); await p.getByRole('heading', { name: 'Bu davet bulunamadı' }).waitFor(); ok++ }
{ const p = await open('/AAAAAAAAA5', { viewport: { width: 320, height: 640 } }); await enter(p); await p.waitForTimeout(300); is('uzun ad sığar', await p.evaluate(() => { const f = document.querySelector('.fit'), a = f.parentElement; return f.scrollHeight <= a.clientHeight + 1 && f.scrollWidth <= a.clientWidth + 1 }), true); if (shots) await p.screenshot({ path: `${shots}/uzun.png` }) }
{ const p = await open('/'); await p.locator('#kod').fill('AAAAAAAAA3'); await p.getByRole('button', { name: 'Aç' }).click(); await p.locator('.envbtn').waitFor(); ok++; if (shots) { await p.goto(WEB + '/'); await p.waitForTimeout(400); await p.screenshot({ path: `${shots}/ana.png` }) } }
for (const x of ['gizlilik', 'kosullar', 'destek', 'hesap-silme']) { const p = await open('/' + x, { viewport: { width: 320, height: 640 } }); is(x, await p.locator('article').count(), 2); is(x + ' taşma', await wide(p), true); if (shots && x === 'gizlilik') await p.screenshot({ path: `${shots}/gizlilik.png` }) }
await b.close(); console.log(`${ok} geçti, ${bad} kaldı`); process.exit(bad ? 1 : 0)
