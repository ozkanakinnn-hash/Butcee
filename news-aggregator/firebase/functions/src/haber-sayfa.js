'use strict';

/**
 * 1.1.2 — Paylaşılan haber sayfası: https://haberakisi.web.app/h/<id>
 *  - Uygulama yüklüyse Android uygulama bağlantısı (App Links) sayfayı uygulamada açar.
 *  - Yüklü değilse: yapay zekâ başlığı, özet, öne çıkanlar, lisanslı görsel ve "Uygulamayı indir" düğmesi.
 *  - Yalnız doğrulanmış olaylar gösterilir; yayıncı başlığı/fotoğrafı kullanılmaz. X/WhatsApp önizlemesi için OG etiketleri.
 */

const SITE = 'https://haberakisi.web.app';
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

/** Saf: belge → HTML (doğrulanmamış/eksikse null). */
function renderPage(id, a = {}) {
  if (!a || a.ilk_bilgi === true || (a.verified !== true && a.site_listed !== true) || !a.ai_title || !a.brief || !a.brief.text) return null;
  const title = String(a.ai_title);
  const text = String(a.brief.text);
  const points = Array.isArray(a.brief.points) ? a.brief.points.slice(0, 3) : [];
  const why = String(a.brief.why || '');
  const srcs = Array.isArray(a.brief.srcs) ? a.brief.srcs.slice(0, 6) : [];
  const n = Number(a.brief.n) || srcs.length;
  const img = a.visual && a.visual.url ? String(a.visual.url) : '';
  const credit = a.visual ? [a.visual.credit, a.visual.license].filter(Boolean).join(' · ') : '';
  const url = `${SITE}/h/${encodeURIComponent(id)}`;
  const desc = text.length > 180 ? `${text.slice(0, 177)}…` : text;
  return `<!doctype html><html lang="tr"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>${esc(title)} — Haber Akışı</title>
<meta name="description" content="${esc(desc)}">
<link rel="canonical" href="${esc(url)}">
<meta property="og:type" content="article"><meta property="og:site_name" content="Haber Akışı">
<meta property="og:title" content="${esc(title)}"><meta property="og:description" content="${esc(desc)}">
<meta property="og:url" content="${esc(url)}">${img ? `<meta property="og:image" content="${esc(img)}">` : ''}
<meta name="twitter:card" content="${img ? 'summary_large_image' : 'summary'}">
<link rel="icon" href="/favicon.svg">
<style>
:root{--bg:#070B12;--card:#101925;--tx:#F5F7FA;--mut:#AAB5C5;--ac:#2196F3;--bd:#263A52}
@media (prefers-color-scheme:light){:root{--bg:#F6F7F9;--card:#fff;--tx:#0F172A;--mut:#526077;--bd:#E2E8F0}}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--tx);font:17px/1.6 system-ui,-apple-system,"Segoe UI",Roboto,sans-serif}
main{max-width:680px;margin:0 auto;padding:16px}header{display:flex;align-items:center;gap:10px;padding:8px 0 16px}
header b{font-size:20px}img.v{width:100%;aspect-ratio:16/9;object-fit:cover;border-radius:16px;display:block}
.cr{color:var(--mut);font-size:12px;margin:6px 0 14px}h1{font-size:26px;line-height:1.25;margin:8px 0 10px}
.ok{display:inline-block;background:rgba(33,150,243,.15);color:var(--ac);border-radius:999px;padding:3px 10px;font-size:13px;font-weight:600}
.box{background:var(--card);border:1px solid var(--bd);border-radius:16px;padding:14px 16px;margin:16px 0}
.box h2{font-size:14px;margin:0 0 6px;color:var(--ac);text-transform:uppercase;letter-spacing:.04em}
ul{margin:0;padding-left:20px}.mut{color:var(--mut);font-size:14px}
a.btn{display:block;text-align:center;background:var(--ac);color:#fff;text-decoration:none;font-weight:700;border-radius:14px;padding:14px;margin:20px 0 8px}
footer{color:var(--mut);font-size:12px;margin:24px 0}
</style></head><body><main>
<header><img src="/favicon.svg" width="32" height="32" alt=""><b>Haber Akışı</b></header>
${img ? `<img class="v" src="${esc(img)}" alt="">${credit ? `<div class="cr">${esc(a.visual && a.visual.rep !== false ? 'Temsili görsel · ' : '')}${esc(credit)}</div>` : ''}` : ''}
<h1>${esc(title)}</h1>
<span class="ok">${n >= 2 ? `${n} yayıncıda yer aldı` : 'Tek yayıncıda yer aldı'}</span>
<p>${esc(text)}</p>
${points.length ? `<div class="box"><h2>Öne çıkanlar</h2><ul>${points.map((p) => `<li>${esc(p)}</li>`).join('')}</ul></div>` : ''}
${why ? `<div class="box"><h2>Neden önemli?</h2>${esc(why)}</div>` : ''}
${srcs.length ? `<p class="mut">Kaynaklar: ${srcs.map(esc).join(', ')}</p>` : ''}
<a class="btn" href="/indir">Haber Akışı uygulamasını indir</a>
<p class="mut" style="text-align:center">Deprem uyarıları, son dakika bildirimleri, piyasalar ve canlı skor</p>
<footer>Başlık ve özet, Haber Akışı'nın yapay zekâ editörü tarafından birden çok kaynaktan derlendi. <a href="/gizlilik" style="color:inherit">Gizlilik</a></footer>
</main></body></html>`;
}

function notFound() {
  return `<!doctype html><html lang="tr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Haber Akışı</title>
<meta http-equiv="refresh" content="0;url=/"></head><body><a href="/">Haber Akışı</a></body></html>`;
}

/** HTTPS işleyici (hosting rewrite /h/**). */
async function handle(db, req, res) {
  const id = String((req.path || '').split('/').filter(Boolean).pop() || '').replace(/[^A-Za-z0-9_-]/g, '').slice(0, 80);
  let html = null;
  if (id) {
    try { html = renderPage(id, (await db.doc(`articles/${id}`).get()).data()); } catch { html = null; }
  }
  res.set('Cache-Control', html ? 'public, max-age=300, s-maxage=600' : 'public, max-age=60');
  res.status(html ? 200 : 404).type('html').send(html || notFound());
}

module.exports = { renderPage, handle, SITE };
