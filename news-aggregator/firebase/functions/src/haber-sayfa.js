'use strict';

/**
 * 1.1.2 — Paylaşılan haber sayfası: https://haberakisi.web.app/h/<id>
 *  - Uygulama yüklüyse Android uygulama bağlantısı (App Links) sayfayı uygulamada açar.
 *  - Yüklü değilse: yapay zekâ başlığı, özet, öne çıkanlar, lisanslı görsel ve "Uygulamayı indir" düğmesi.
 *  - Yalnız doğrulanmış olaylar gösterilir; yayıncı başlığı/fotoğrafı kullanılmaz. X/WhatsApp önizlemesi için OG etiketleri.
 *  - Ana sayfa, kategori sayfaları ve site haritası: src/site.js (aynı fonksiyon). Yalnız güçlü haber aramaya açıktır.
 */

const site = require('./site');
const { SITE, esc } = site;

/** Saf: belge → HTML (doğrulanmamış/eksikse null). */
function renderPage(id, a = {}, { ilgili = [], kaynaklar = null } = {}) {
  if (!site.gosterilir(a)) return null;
  const title = String(a.ai_title);
  const text = String(a.brief.text);
  const points = Array.isArray(a.brief.points) ? a.brief.points.slice(0, 3) : [];
  const why = String(a.brief.why || '');
  const srcs = kaynaklar || (Array.isArray(a.brief.srcs) ? a.brief.srcs.slice(0, 6) : []).map((ad) => ({ ad, url: '' }));
  const n = site.yayinci(a) || srcs.length;
  const kat = site.asilKat(a);
  const yayin = site.ms(a.verified_at);
  const guncel = Math.max(yayin, site.ms(a.brief.at));
  const img = a.visual && a.visual.url ? String(a.visual.url) : '';
  // Yazılı marka kartı yalnız paylaşım önizlemesinde (og:image) kullanılır; sayfada başlığı tekrar ederdi
  const foto = a.visual && a.visual.kind === 'kart' ? '' : img;
  const credit = a.visual ? [a.visual.credit, a.visual.license].filter(Boolean).join(' · ') : '';
  const url = `${SITE}/h/${encodeURIComponent(id)}`;
  const desc = text.length > 180 ? `${text.slice(0, 177)}…` : text;
  return `<!doctype html><html lang="tr"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>${esc(title)} — Haber Akışı</title>
<meta name="description" content="${esc(desc)}">
<link rel="canonical" href="${esc(url)}">
${site.guclu(a) ? '' : '<meta name="robots" content="noindex">\n'}<meta property="og:type" content="article">${yayin ? `<meta property="article:published_time" content="${site.iso(yayin)}">` : ''}<meta property="og:site_name" content="Haber Akışı">
<meta property="og:title" content="${esc(title)}"><meta property="og:description" content="${esc(desc)}">
<meta property="og:url" content="${esc(url)}">${img ? `<meta property="og:image" content="${esc(img)}">` : ''}
<meta name="twitter:card" content="${img ? 'summary_large_image' : 'summary'}">
<link rel="icon" href="/favicon.svg">
<meta name="theme-color" content="#0F1D31">
<link rel="stylesheet" href="/tema.css">
${site.guclu(a) && yayin ? site.ld({ '@context': 'https://schema.org', '@type': 'NewsArticle', headline: title.slice(0, 110), description: desc, datePublished: site.iso(yayin), dateModified: site.iso(guncel), mainEntityOfPage: url,
    inLanguage: 'tr', articleSection: site.katAd(kat), ...(img ? { image: [img] } : {}), author: { '@type': 'Organization', name: 'Haber Akışı', url: `${SITE}/` },
    publisher: { '@type': 'Organization', name: 'Haber Akışı', url: `${SITE}/`, logo: { '@type': 'ImageObject', url: `${SITE}/logo-512.png` } } }) : ''}
<style>
body{font-size:17px;line-height:1.6}.ust{background:var(--hdr)}
.ust a{display:flex;align-items:center;gap:10px;height:64px;max-width:680px;margin:0 auto;padding:0 16px;color:#fff;text-decoration:none;font-weight:700;font-size:20px}.ust img{border-radius:9px}
main{max-width:680px;margin:0 auto;padding:16px}img.v{width:100%;aspect-ratio:16/9;object-fit:cover;border-radius:14px;display:block}
.cr{color:var(--muted);font-size:12px;margin:6px 0 14px}h1{font-size:27px;line-height:1.22;letter-spacing:-.01em;margin:8px 0 10px;text-wrap:balance}
.box{padding:13px 16px;margin:16px 0}.box h2{font-size:14px;margin:0 0 6px;color:var(--link);letter-spacing:.02em}
ul{margin:0;padding-left:20px}li{margin:4px 0}.mut{color:var(--muted);font-size:14px}
a.btn{display:block;text-align:center;background:var(--accent);color:#fff;text-decoration:none;font-weight:700;border-radius:14px;padding:14px;margin:20px 0 8px}
footer{color:var(--muted);font-size:12px;margin:24px 0}
main a{color:var(--link)}.yol{font-weight:700;font-size:13px;letter-spacing:.02em;text-decoration:none}
.ilgili{list-style:none;padding:0}.ilgili li{margin:0;border-top:1px solid var(--line)}.ilgili li:first-child{border-top:0}.ilgili a{display:block;padding:11px 0;color:var(--fg);text-decoration:none;font-size:16px;line-height:1.35}
</style></head><body><header class="ust"><a href="/"><img src="/favicon.svg" width="34" height="34" alt="">Haber Akışı</a></header><main>
${foto ? `<img class="v" src="${esc(foto)}" alt="">${credit ? `<div class="cr">${esc(a.visual && a.visual.rep !== false ? 'Temsili görsel · ' : '')}${esc(credit)}</div>` : ''}` : ''}
<a class="yol" href="${site.KAT_AD[kat] ? `/k/${kat}` : '/'}">${esc(site.katAd(kat).toLocaleUpperCase('tr-TR'))}</a>
<h1>${esc(title)}</h1>
${yayin ? `<p class="mut" style="margin:0 0 8px">${site.zaman(yayin)}</p>` : ''}
<span class="etiket">${n >= 2 ? `${n} yayıncıda yer aldı` : 'Tek yayıncıda yer aldı'}</span>
<p>${esc(text)}</p>
${points.length ? `<div class="box kart"><h2>ÖNE ÇIKANLAR</h2><ul>${points.map((p) => `<li>${esc(p)}</li>`).join('')}</ul></div>` : ''}
${why ? `<div class="box kart"><h2>NEDEN ÖNEMLİ?</h2>${esc(why)}</div>` : ''}
${srcs.length ? `<p class="mut">Haberin tamamı kaynağında: ${srcs.map((s) => (s.url ? `<a href="${esc(s.url)}" rel="noopener">${esc(s.ad)}</a>` : esc(s.ad))).join(', ')}</p>` : ''}
${ilgili.length ? `<div class="box kart"><h2>İLGİLİ HABERLER</h2><ul class="ilgili">${ilgili.map((x) => `<li><a href="/h/${encodeURIComponent(x.id)}">${esc(x.ai_title)}</a></li>`).join('')}</ul></div>` : ''}
<a class="btn" href="/indir">Haber Akışı uygulamasını indir</a>
<p class="mut" style="text-align:center">Deprem uyarıları, son dakika bildirimleri, piyasalar ve canlı skor</p>
<footer>Başlık ve özet, Haber Akışı'nın yapay zekâ editörü tarafından birden çok kaynaktan derlendi. <a href="/gizlilik" style="color:inherit">Gizlilik</a></footer>
</main></body></html>`;
}

function notFound() {
  return `<!doctype html><html lang="tr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Haber Akışı</title>
<meta http-equiv="refresh" content="0;url=/"></head><body><a href="/">Haber Akışı</a></body></html>`;
}

/** HTTPS işleyici (hosting: /h/** ve src/site.js yolları). */
async function handle(db, req, res) {
  if (!/^\/h\//.test(req.path || '')) {
    if (await site.handle(db, req, res)) return;
    res.set('Cache-Control', 'public, max-age=60');
    res.status(404).type('html').send(notFound());
    return;
  }
  const id = String((req.path || '').split('/').filter(Boolean).pop() || '').replace(/[^A-Za-z0-9_-]/g, '').slice(0, 80);
  let html = null; let hata = false;
  if (id) {
    try {
      const a = (await db.doc(`articles/${id}`).get()).data();
      if (site.gosterilir(a)) {
        const [rows, kaynaklar] = await Promise.all([site.haberler(db).catch(() => []), site.kaynaklar(db, id, a)]);
        html = renderPage(id, a, { ilgili: site.ilgili(id, a, rows), kaynaklar });
      }
    } catch { hata = true; }
  }
  if (hata) { res.set('Cache-Control', 'no-store'); res.status(503).type('html').send(notFound()); return; } // geçici: arama motoru sayfayı silmesin
  res.set('Cache-Control', html ? 'public, max-age=300, s-maxage=600' : 'public, max-age=60');
  res.status(html ? 200 : 404).type('html').send(html || notFound());
}

module.exports = { renderPage, handle, SITE };
