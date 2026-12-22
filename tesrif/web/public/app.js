// Davetli sayfası. Davet içeriği başkasının yazdığı veridir: yalnızca textContent ile basılır, yalnızca https bağlantı açılır.
const $app = document.getElementById('app'), LOCAL = ['127.0.0.1', 'localhost'].includes(location.hostname)
const h = (tag, props = {}, ...kids) => {
  const e = document.createElement(tag)
  for (const [k, v] of Object.entries(props)) if (v != null && v !== false) k === 'text' ? e.textContent = v : k.startsWith('on') ? e.addEventListener(k.slice(2), v) : k === 'style' ? Object.entries(v).forEach(([a, b]) => e.style.setProperty(a, b)) : e.setAttribute(k, v === true ? '' : v)
  e.append(...kids.flat().filter(Boolean)); return e
}
const T = {
  tr: { and: 've', open: 'Daveti aç', to: 'Sayın', envelope: 'Bir davetiyeniz var', days: 'gün', hours: 'saat', mins: 'dakika', today: 'Bugün!', past: 'Bu güzel gün geride kaldı. Teşekkürler!', prog: 'Program', dir: 'Yol tarifi', cal: 'Takvime ekle', gcal: 'Google Takvim',
    rsvp: 'Katılımınızı bildirin', until: d => `Son yanıt tarihi: ${d}`, name: 'Adınız soyadınız', yes: 'Geliyorum', no: 'Gelemiyorum', adults: 'Yetişkin', kids: 'Çocuk', note: 'Notunuz (isteğe bağlı)', send: 'Yanıtı gönder', update: 'Yanıtı güncelle', sending: 'Gönderiliyor…',
    ok: 'Yanıtınız iletildi.', okYes: 'Sizi görmek için sabırsızlanıyoruz.', okNo: 'Haber verdiğiniz için teşekkürler.', edit: 'Yanıtımı değiştir', needName: 'Adınızı yazın.', needAns: 'Her tören için bir seçim yapın.', fail: 'Gönderilemedi. Bağlantınızı kontrol edip yeniden deneyin.', closed: 'Yanıt alımı kapandı.',
    gift: 'Hediye için', copy: 'IBAN’ı kopyala', copied: 'Kopyalandı', holder: 'Hesap sahibi', album: 'Ortak fotoğraf albümü', albumText: 'Çektiğiniz fotoğrafları bu albüme ekleyebilirsiniz.', albumGo: 'Albümü aç', contact: 'Sorularınız için', call: 'Ara', wa: 'WhatsApp',
    made: 'Teşrif ile hazırlandı', privacy: 'Gizlilik', report: 'Bu daveti bildir', reportQ: 'Neyi bildirmek istiyorsunuz?', reportSend: 'Bildir', reportOk: 'Bildiriminiz alındı.', cancel: 'Vazgeç',
    missing: 'Bu davet bulunamadı', missingText: 'Bağlantı eksik kopyalanmış ya da davet yayından kaldırılmış olabilir.', offline: 'Davet açılamadı', offlineText: 'İnternet bağlantınızı kontrol edin.', retry: 'Yeniden dene', less: 'Azalt', more: 'Artır',
    home: 'Davetiyeniz telefonunuzdan kapıya kadar', homeText: 'Teşrif ile davetiye hazırlanır, bağlantısı WhatsApp’tan gönderilir, kimin geleceği tek listede toplanır.', code: 'Davet kodunuz varsa yazın', go: 'Aç', support: 'Destek' },
  en: { and: '&', open: 'Open invitation', to: 'Dear', envelope: 'You have an invitation', days: 'days', hours: 'hours', mins: 'minutes', today: 'Today!', past: 'This lovely day has passed. Thank you!', prog: 'Schedule', dir: 'Directions', cal: 'Add to calendar', gcal: 'Google Calendar',
    rsvp: 'Will you join us?', until: d => `Please reply by ${d}`, name: 'Your full name', yes: 'I’m coming', no: 'I can’t come', adults: 'Adults', kids: 'Children', note: 'Your note (optional)', send: 'Send reply', update: 'Update reply', sending: 'Sending…',
    ok: 'Your reply has been sent.', okYes: 'We can’t wait to see you.', okNo: 'Thank you for letting us know.', edit: 'Change my reply', needName: 'Please enter your name.', needAns: 'Please choose an answer for each event.', fail: 'Could not send. Check your connection and try again.', closed: 'Replies are closed.',
    gift: 'For gifts', copy: 'Copy IBAN', copied: 'Copied', holder: 'Account holder', album: 'Shared photo album', albumText: 'You can add the photos you take to this album.', albumGo: 'Open album', contact: 'Questions?', call: 'Call', wa: 'WhatsApp',
    made: 'Made with Teşrif', privacy: 'Privacy', report: 'Report this invitation', reportQ: 'What would you like to report?', reportSend: 'Report', reportOk: 'Your report has been received.', cancel: 'Cancel',
    missing: 'Invitation not found', missingText: 'The link may be incomplete, or the invitation may have been taken down.', offline: 'Could not open the invitation', offlineText: 'Check your internet connection.', retry: 'Try again', less: 'Decrease', more: 'Increase',
    home: 'Your invitation, from phone to front door', homeText: 'Teşrif creates your invitation, you send the link on WhatsApp, and replies gather in one list.', code: 'Have an invitation code? Enter it', go: 'Open', support: 'Support' }
}
let L = (navigator.language || 'tr').toLowerCase().startsWith('tr') ? 'tr' : 'en', t = T[L]
const setLang = l => { L = l === 'en' ? 'en' : 'tr'; t = T[L]; document.documentElement.lang = L }

// --- Firestore (REST, hesapsız) ---
let base, project
async function connect() {
  if (base) return
  project = LOCAL ? 'demo-tesrif' : (await (await fetch('/__/firebase/init.json')).json()).projectId
  base = `${LOCAL ? 'http://127.0.0.1:8080' : 'https://firestore.googleapis.com'}/v1/projects/${project}/databases/(default)/documents`
}
async function read(path) {
  await connect(); const r = await fetch(`${base}/${path}`)
  if (r.status === 404 || r.status === 403) return null
  if (!r.ok) throw new Error(r.status)
  return Object.fromEntries(Object.entries((await r.json()).fields || {}).map(([k, v]) => [k, Object.values(v)[0]]))
}
async function write(path, fields) {
  await connect()
  const r = await fetch(`${base}:commit`, { method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ writes: [{
    update: { name: `projects/${project}/databases/(default)/documents/${path}`, fields: Object.fromEntries(Object.entries(fields).map(([k, v]) => [k, { stringValue: v }])) }, updateTransforms: [{ fieldPath: 'at', setToServerValue: 'REQUEST_TIME' }] }] }) })
  if (!r.ok) throw Object.assign(new Error('yazılamadı'), { status: r.status })
}
const rid = () => { const a = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789', out = []; while (out.length < 20) for (const b of crypto.getRandomValues(new Uint8Array(32))) if (b < 224 && out.length < 20) out.push(a[b % 56]); return out.join('') }
const store = { get: k => { try { return JSON.parse(localStorage.getItem(k)) } catch { return null } }, set: (k, v) => { try { localStorage.setItem(k, JSON.stringify(v)) } catch { } } }

// --- Zaman: saatler etkinliğin kendi saat dilimindedir ---
function instant(local, tz) {
  const m = /^(\d{4})-(\d\d)-(\d\d)T(\d\d):(\d\d)$/.exec(local || ''); if (!m) return null
  const utc = Date.UTC(m[1], m[2] - 1, m[3], m[4], m[5])
  const off = at => { const p = Object.fromEntries(new Intl.DateTimeFormat('en-US', { timeZone: tz, hourCycle: 'h23', year: 'numeric', month: 'numeric', day: 'numeric', hour: 'numeric', minute: 'numeric' }).formatToParts(at).map(x => [x.type, +x.value])); return Date.UTC(p.year, p.month - 1, p.day, p.hour, p.minute) - at }
  try { return new Date(utc - off(utc - off(utc))) } catch { return new Date(utc - 108e5) }
}
const day = (local, o = { day: 'numeric', month: 'long', year: 'numeric', weekday: 'long' }) => new Intl.DateTimeFormat(L === 'tr' ? 'tr-TR' : 'en-GB', { ...o, timeZone: 'UTC' }).format(new Date(local.slice(0, 10) + 'T12:00:00Z'))
const hour = local => L === 'tr' ? local.slice(11, 16).replace(':', '.') : local.slice(11, 16)
const https = u => { try { return new URL(u).protocol === 'https:' ? u : null } catch { return null } }
const stamp = d => d.toISOString().replace(/[-:]|\.\d{3}/g, '')
const mainOf = i => i.cers.find(c => c.id === i.main) || i.cers[0]
const titleOf = i => i.b ? `${i.a} ${t.and} ${i.b}` : i.a

function ics(i, c, tz) {
  const s = instant(c.start, tz), e = instant(c.end, tz) || new Date(+s + 4 * 36e5), esc = v => String(v || '').replace(/[\\;,]/g, '\\$&').replace(/\r?\n/g, '\\n')
  const fold = l => { const out = []; let cur = '', n = 0; for (const ch of l) { const b = new TextEncoder().encode(ch).length; if (n + b > 73) { out.push(cur); cur = ' '; n = 1 } cur += ch; n += b } return [...out, cur].join('\r\n') }
  return ['BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//Tesrif//TR', 'BEGIN:VEVENT', `UID:${code}-${c.id}@tesrif`, `DTSTAMP:${stamp(new Date())}`, `DTSTART:${stamp(s)}`, `DTEND:${stamp(e)}`, `SUMMARY:${esc(`${c.name}: ${titleOf(i)}`)}`, `LOCATION:${esc([c.venue, c.addr].filter(Boolean).join(', '))}`, `URL:${location.origin}/${code}`, 'END:VEVENT', 'END:VCALENDAR'].map(fold).join('\r\n') + '\r\n'
}

const ICON = { pin: 'M12 21s7-6.2 7-11.5A7 7 0 0 0 5 9.500C5 14.800 12 21 12 21zM12 12a2.500 2.500 0 1 0 0-5 2.500 2.500 0 0 0 0 5z', cal: 'M5 6h14v14H5zM5 10h14M9 3v5M15 3v5', clock: 'M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7v5l3 2' }
const icon = n => { const s = document.createElementNS('http://www.w3.org/2000/svg', 'svg'), p = document.createElementNS('http://www.w3.org/2000/svg', 'path'); s.setAttribute('viewBox', '0 0 24 24'); s.setAttribute('aria-hidden', 'true'); s.classList.add('ic'); p.setAttribute('d', ICON[n]); s.append(p); return s }

let code, token
function cardView(i, d, cover) {
  const [x, y, w, hh] = d.box, first = mainOf(i), pct = v => v * 100 + '%'
  const names = [h('p', { class: 'nm', text: i.a }), i.b && h('p', { class: 'amp', text: t.and }), i.b && h('p', { class: 'nm', text: i.b })]
  const inner = h('div', { class: 'fit' }, i.lead && h('p', { class: 'lead', text: i.lead }), h('h1', {}, names), i.msg && h('p', { class: 'msg', text: i.msg }), (i.fam1 || i.fam2) && h('p', { class: 'fam' }, i.fam1 && h('span', { text: i.fam1 }), i.fam2 && h('span', { text: i.fam2 })),
    first && h('p', { class: 'when', text: `${day(first.start)}, ${hour(first.start)}` }), first?.venue && h('p', { class: 'where', text: first.venue }))
  const area = h('div', { class: 'text', style: { left: pct(x), top: pct(y), width: pct(w), height: pct(hh) } }, inner)
  const slot = d.slot && h('div', { class: 'slot', style: { left: pct(d.slot[0]), top: pct(d.slot[1]), width: pct(d.slot[2]), height: pct(d.slot[3]) } }, cover ? h('img', { src: cover, alt: '' }) : h('span', { text: [i.a, i.b].filter(Boolean).map(s => [...s.trim()][0]).join(' ') }))
  const card = h('section', { class: `card f-${d.font}`, style: { 'background-image': `url(/art/${d.id}.webp)` } }, slot, area)
  const fit = () => { let k = 1; for (let n = 0; n < 14; n++) { inner.style.setProperty('--k', k); if (inner.scrollHeight <= area.clientHeight && inner.scrollWidth <= area.clientWidth + 1) break; k *= .93 } }
  new ResizeObserver(fit).observe(area); document.fonts?.ready.then(fit); document.fonts?.load(`40px ${d.font}`).then(fit)
  return card
}
function countdown(i, tz) {
  const at = instant(mainOf(i).start, tz), last = instant(i.cers.at(-1).end || i.cers.at(-1).start, tz), box = h('section', { class: 'count' })
  const draw = () => {
    const ms = at - Date.now(); box.replaceChildren()
    if (Date.now() > +last + 432e5) return box.append(h('p', { class: 'big', text: t.past }))
    if (ms <= 0) return box.append(h('p', { class: 'big', text: t.today }))
    for (const [v, n] of [[Math.floor(ms / 864e5), t.days], [Math.floor(ms / 36e5) % 24, t.hours], [Math.floor(ms / 6e4) % 60, t.mins]]) box.append(h('div', {}, h('b', { text: v }), h('span', { text: n })))
  }
  draw(); setInterval(draw, 2e4); return box
}
function ceremonies(i, tz) {
  return h('section', {}, h('h2', { text: t.prog }), i.cers.map(c => {
    const place = [c.venue, c.addr].filter(Boolean).join(', '), map = https(c.map) || (place && `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(place)}`), s = instant(c.start, tz), e = instant(c.end, tz) || new Date(+s + 4 * 36e5)
    const file = URL.createObjectURL(new Blob([ics(i, c, tz)], { type: 'text/calendar' }))
    return h('article', { class: 'cer' }, h('h3', { text: c.name }), h('p', {}, icon('clock'), h('span', { text: `${day(c.start)}, ${hour(c.start)}${c.end ? ' – ' + hour(c.end) : ''}` })), place && h('p', {}, icon('pin'), h('span', {}, c.venue && h('b', { text: c.venue }), c.addr && h('span', { class: 'addr', text: c.addr }))),
      h('div', { class: 'acts' }, map && h('a', { class: 'btn', href: map, target: '_blank', rel: 'noopener', text: t.dir }), h('a', { class: 'btn ghost', href: file, download: 'davet.ics', text: t.cal }),
        h('a', { class: 'btn ghost', target: '_blank', rel: 'noopener', href: `https://calendar.google.com/calendar/render?${new URLSearchParams({ action: 'TEMPLATE', text: `${c.name}: ${titleOf(i)}`, dates: `${stamp(s)}/${stamp(e)}`, location: place })}`, text: t.gcal })))
  }))
}
function rsvp(i, open, guest) {
  const key = `tesrif:${code}${token ? ':' + token : ''}`, box = h('section', { class: 'rsvp', id: 'yanit' }), today = new Date().toLocaleDateString('sv-SE')
  let saved = store.get(key)
  const closed = !open || (i.deadline && today > i.deadline)
  const done = () => { const yes = Object.values(saved.d.a).some(Boolean); box.replaceChildren(h('h2', { text: t.ok }), h('p', { text: yes ? t.okYes : t.okNo }), h('ul', {}, i.cers.map(c => h('li', { text: `${c.name}: ${saved.d.a[c.id] ? t.yes : t.no}` }))), !closed && h('button', { class: 'btn ghost', type: 'button', text: t.edit, onclick: form })) }
  const form = () => {
    const d = saved?.d || { a: {}, n: 1, k: 0, note: '' }, a = { ...d.a }, num = { n: Math.max(1, d.n || 1), k: d.k || 0 }
    const name = h('input', { type: 'text', name: 'ad', maxlength: 80, autocomplete: 'name', required: true, id: 'ad' }), note = h('textarea', { maxlength: 600, rows: 3, id: 'not' }), err = h('p', { class: 'err', role: 'alert' }), send = h('button', { class: 'btn wide', type: 'submit', text: saved ? t.update : t.send })
    name.value = saved?.name || guest || ''; note.value = d.note || ''
    const people = h('div', { class: 'people' }); const showPeople = () => { people.hidden = !Object.values(a).some(Boolean) }
    const step = (label, k, min, max) => { const o = h('output', { text: num[k] }); const mv = v => { num[k] = Math.min(max, Math.max(min, num[k] + v)); o.textContent = num[k] }; return h('div', { class: 'step', role: 'group', 'aria-label': label }, h('span', { text: label }), h('button', { type: 'button', 'aria-label': `${label}: ${t.less}`, text: '−', onclick: () => mv(-1) }), o, h('button', { type: 'button', 'aria-label': `${label}: ${t.more}`, text: '+', onclick: () => mv(1) })) }
    people.append(step(t.adults, 'n', 1, 20), i.kids ? step(t.kids, 'k', 0, 20) : ''); showPeople()
    const q = i.cers.map(c => h('fieldset', {}, h('legend', { text: i.cers.length > 1 ? `${c.name} · ${day(c.start, { day: 'numeric', month: 'long' })}` : c.name }), h('div', { class: 'pair' }, [[true, t.yes], [false, t.no]].map(([v, txt]) => { const r = h('input', { type: 'radio', name: c.id, value: String(v), onchange: () => { a[c.id] = v; err.textContent = ''; showPeople() } }); r.checked = a[c.id] === v; return h('label', {}, r, h('span', { text: txt })) }))))
    const f = h('form', { novalidate: true, onsubmit: async ev => {
      ev.preventDefault(); err.textContent = ''; const nm = name.value.trim()
      if (!nm) { err.textContent = t.needName; return name.focus() }
      if (i.cers.some(c => a[c.id] === undefined)) { err.textContent = t.needAns; return }
      const yes = Object.values(a).some(Boolean), body = { a: Object.fromEntries(i.cers.map(c => [c.id, a[c.id]])), n: yes ? num.n : 0, k: yes && i.kids ? num.k : 0, note: note.value.trim().slice(0, 600), ...(token && { g: token }) }
      send.disabled = true; send.textContent = t.sending
      const next = { rid: saved?.rid || rid(), name: nm, d: body }
      try { await write(`invites/${code}/replies/${next.rid}`, { name: nm, json: JSON.stringify(body) }); saved = next; store.set(key, saved); done(); box.scrollIntoView({ block: 'center' }) }
      catch (e) { err.textContent = e.status === 403 ? t.closed : t.fail; send.disabled = false; send.textContent = saved ? t.update : t.send }
    } }, h('label', { for: 'ad', text: t.name }), name, q, people, h('label', { for: 'not', text: t.note }), note, err, send)
    box.replaceChildren(h('h2', { text: t.rsvp }), i.deadline ? h('p', { class: 'sub', text: t.until(day(i.deadline + 'T00:00', { day: 'numeric', month: 'long' })) }) : '', f)
  }
  if (saved) done(); else if (closed) box.append(h('p', { class: 'big', text: t.closed })); else form()
  return box
}
function extras(i) {
  const out = []
  if (i.iban?.no) {
    const no = i.iban.no.replace(/\s/g, ''), b = h('button', { class: 'btn', type: 'button', text: t.copy, onclick: async () => { try { await navigator.clipboard.writeText(no) } catch { const s = getSelection(), r = document.createRange(); r.selectNodeContents(v); s.removeAllRanges(); s.addRange(r); document.execCommand('copy') } b.textContent = t.copied; setTimeout(() => b.textContent = t.copy, 2500) } }), v = h('p', { class: 'iban', text: no.replace(/(.{4})/g, '$1 ').trim() })
    out.push(h('section', {}, h('h2', { text: t.gift }), v, i.iban.name && h('p', { class: 'sub', text: `${t.holder}: ${i.iban.name}` }), b))
  }
  if (https(i.album)) out.push(h('section', {}, h('h2', { text: t.album }), h('p', { text: t.albumText }), h('a', { class: 'btn', href: i.album, target: '_blank', rel: 'noopener', text: t.albumGo })))
  const tel = (i.contact?.tel || '').replace(/[^\d+]/g, '')
  if (tel.length > 6) out.push(h('section', {}, h('h2', { text: t.contact }), h('p', { text: [i.contact.name, i.contact.tel].filter(Boolean).join(' · ') }), h('div', { class: 'acts' }, h('a', { class: 'btn', href: `tel:${tel}`, text: t.call }), h('a', { class: 'btn ghost', target: '_blank', rel: 'noopener', href: `https://wa.me/${tel.replace(/^\+|^00/, '').replace(/^0(?=5\d{9}$)/, '90').replace(/^(?=5\d{9}$)/, '90')}`, text: t.wa }))))
  return out
}
function footer() {
  const f = h('footer', {}, h('p', { text: t.made }), h('p', {}, h('a', { href: '/gizlilik', text: t.privacy }), code && h('button', { type: 'button', class: 'link', text: t.report, onclick: () => {
    const why = h('textarea', { rows: 3, maxlength: 500, id: 'neden' }), err = h('p', { class: 'err', role: 'alert' })
    const dlg = h('dialog', {}, h('form', { onsubmit: async e => { e.preventDefault(); if (!why.value.trim()) return why.focus(); try { await write(`reports/${rid()}`, { code, reason: why.value.trim() }); dlg.replaceChildren(h('p', { text: t.reportOk }), h('button', { class: 'btn', type: 'button', text: 'OK', onclick: () => dlg.close() })) } catch { err.textContent = t.fail } } }, h('label', { for: 'neden', text: t.reportQ }), why, err, h('div', { class: 'acts' }, h('button', { class: 'btn', type: 'submit', text: t.reportSend }), h('button', { class: 'btn ghost', type: 'button', text: t.cancel, onclick: () => dlg.close() }))))
    dlg.addEventListener('close', () => dlg.remove()); document.body.append(dlg); dlg.showModal()
  } })))
  return f
}
function envelope(i, guest, reveal) {
  const env = h('div', { class: 'env' }, h('i', { class: 'back' }), h('i', { class: 'sheet' }), h('i', { class: 'front' }), h('i', { class: 'flap' }), h('i', { class: 'sash' }), h('i', { class: 'knot' }))
  const go = () => { if (box.classList.contains('open')) return; box.classList.add('open'); setTimeout(() => { reveal(); box.classList.add('gone'); setTimeout(() => box.remove(), 500) }, matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 1500) }
  const box = h('div', { class: 'cover' }, h('p', { class: 'dear', text: guest ? `${t.to} ${guest}` : t.envelope }), h('button', { class: 'envbtn', type: 'button', 'aria-label': t.open, onclick: go }, env), h('button', { class: 'btn', type: 'button', text: t.open, onclick: go }))
  return box
}
const message = (a, b, retry) => { document.body.className = 'plain'; $app.replaceChildren(h('section', { class: 'msgbox' }, h('h1', { text: a }), h('p', { text: b }), retry && h('button', { class: 'btn', type: 'button', text: t.retry, onclick: start }))) }

function home() {
  document.body.className = 'plain'; const inp = h('input', { type: 'text', id: 'kod', maxlength: 10, autocomplete: 'off', autocapitalize: 'off', spellcheck: 'false' })
  $app.replaceChildren(h('section', { class: 'msgbox' }, h('img', { src: '/icon.svg', alt: '', width: 88, height: 88 }), h('p', { class: 'wm', text: 'Teşrif' }), h('h1', { text: t.home }), h('p', { text: t.homeText }), h('form', { onsubmit: e => { e.preventDefault(); if (/^[A-Za-z0-9]{10}$/.test(inp.value.trim())) location.href = '/' + inp.value.trim(); else inp.focus() } }, h('label', { for: 'kod', text: t.code }), h('div', { class: 'row' }, inp, h('button', { class: 'btn', type: 'submit', text: t.go })))), footer())
}
async function start() {
  const p = location.pathname.replace(/^\/|\/$/g, ''); setLang(L)
  if (!p) return home()
  if (!/^[A-Za-z0-9]{10}$/.test(p)) return message(t.missing, t.missingText)
  code = p; token = /^[A-Za-z0-9]{16,24}$/.exec(new URLSearchParams(location.search).get('g') || '')?.[0]
  let doc, link, designs, i
  try { [doc, link, designs] = await Promise.all([read(`invites/${code}`), token ? read(`invites/${code}/links/${token}`) : null, fetch('/designs.json').then(r => r.json())]) } catch { return message(t.offline, t.offlineText, true) }
  try { i = JSON.parse(doc.json); if (!i.a || !Array.isArray(i.cers) || !i.cers.length) throw 0 } catch { return message(t.missing, t.missingText) }
  if (!link) token = undefined
  setLang(i.lang); i.cers.sort((a, b) => a.start < b.start ? -1 : 1)
  const d = designs.find(x => x.id === i.design) || designs.find(x => x.id === 'sade'), tz = i.tz || 'Europe/Istanbul', guest = link?.name
  let cover; if (i.cover && d.slot) try { const m = await read(`invites/${code}/media/cover`); if (m?.jpg) cover = `data:image/jpeg;base64,${m.jpg}` } catch { }
  document.title = `${titleOf(i)} | Teşrif`; document.body.className = 'invite'
  const s = document.documentElement.style; for (const k of ['ink', 'sub', 'btn', 'bg']) s.setProperty('--' + k, d[k]); s.setProperty('--btnink', d.btnInk); document.querySelector('meta[name=theme-color]').content = d.bg
  const page = h('div', { class: 'page', inert: true }, cardView(i, d, cover), guest && h('p', { class: 'guest', text: `${t.to} ${guest}` }), countdown(i, tz), ceremonies(i, tz), i.rsvp !== false && rsvp(i, doc.rsvp, guest), extras(i), footer())
  $app.replaceChildren(page, envelope(i, guest, () => { page.inert = false; page.classList.add('in') }))
}
start()
