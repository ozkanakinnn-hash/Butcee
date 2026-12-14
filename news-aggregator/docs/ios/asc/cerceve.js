// App Store ekran görüntüleri (1.1.1) — iPhone 6,9" 1320×2868, başlıklı çerçeve, TR + EN.
// Ham ekranlar: tool/promo/capture.dart (PROMO_DARK=1 PROMO_W=440 PROMO_H=956 PROMO_DPR=3, PROMO_LIVE ile sunucudaki
// gerçek doğrulanmış olaylar). Kullanım: node cerceve.js <ham-klasör> <çıktı-kökü>  → <çıktı>/{tr,en}/iphone/NN-*.png
// Not: haber içerikleri yapay zekâ editörünün başlık/özetleri ve lisanslı görsellerdir (yayıncı fotoğrafı yok).
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');

const raw = process.argv[2];
const out = process.argv[3];
const uri = (f) => 'data:image/png;base64,' + fs.readFileSync(f).toString('base64');
const icon = path.join(__dirname, '../../../flutter_app/ios/Runner/Assets.xcassets/AppIcon.appiconset');
const iconFile = fs.existsSync(icon) ? fs.readdirSync(icon).filter((f) => f.endsWith('.png'))
  .map((f) => path.join(icon, f)).sort((a, b) => fs.statSync(b).size - fs.statSync(a).size)[0] : null;

// [dosya, ham ekran, TR başlık, TR alt, EN başlık, EN alt]
const slides = [
  ['01-dogrulanmis-gundem', 'bugun', 'Doğrulanmış <b>gündem</b>', 'Yalnızca birden çok bağımsız kaynağın teyit ettiği olaylar',
    'A <b>verified</b> agenda', 'Only events confirmed by several independent sources'],
  ['02-yapay-zeka-ozeti', 'detay', 'Yapay zekâ <b>editör özeti</b>', 'Kendi cümlelerimizle özet, öne çıkanlar ve “Neden önemli?”',
    'AI <b>editor summary</b>', 'Summary in our own words, key points and “Why it matters”'],
  ['03-kaynaklar', 'kaynaklar', 'Kaynaklar <b>şeffaf</b>', 'Olayı veren yayıncılar ve saatleri; tamamı yayıncının sayfasında',
    'Transparent <b>sources</b>', 'Who reported it and when; full story on the publisher’s page'],
  ['04-son-dakika', 'son-dakika', 'Son dakika, <b>teyitli</b>', 'Yalnızca doğrulanmış önemli gelişmeler, lisanslı fotoğraflarla',
    'Breaking, <b>confirmed</b>', 'Only verified important developments, with licensed photos'],
  ['05-deprem', 'deprem', 'Son 24 saatte <b>depremler</b>', 'AFAD ve EMSC verileriyle güncel liste',
    'Earthquakes in the <b>last 24 hours</b>', 'Up-to-date list from AFAD and EMSC'],
  ['06-piyasalar', 'piyasalar', 'Piyasalar ve <b>hava</b>', 'Dolar, euro, altın ve hava durumu tek ekranda',
    'Markets and <b>weather</b>', 'US dollar, euro, gold and weather at a glance'],
  ['07-kitaplik', 'kitaplik', 'Kaydet, <b>internetsiz oku</b>', 'Kaydedilenler, favoriler ve okuma geçmişi',
    'Save and <b>read offline</b>', 'Saved stories, favorites and reading history'],
];

const css = `
*{box-sizing:border-box;margin:0}
body{width:440px;height:956px;overflow:hidden;font-family:-apple-system,"Helvetica Neue",Roboto,"Noto Sans",sans-serif}
.slide{width:440px;height:956px;position:relative;color:#F5F7FA;overflow:hidden;
  background:radial-gradient(120% 70% at 80% 10%,#14335f 0%,#0b1a30 45%,#070B12 100%)}
.glow{position:absolute;border-radius:50%;filter:blur(50px)}
.brand{position:absolute;top:38px;left:0;right:0;display:flex;justify-content:center;align-items:center;gap:8px;
  font-size:14px;font-weight:700;letter-spacing:.3px;color:rgba(245,247,250,.85)}
.brand img{width:24px;height:24px;border-radius:6px}
.head{position:absolute;top:74px;left:26px;right:26px;text-align:center}
.head h1{font-size:34px;line-height:1.1;font-weight:800;letter-spacing:-.6px}
.head h1 b{color:#80CFFF;font-weight:800}
.head p{margin-top:12px;font-size:16px;line-height:1.35;color:#AAB5C5}
.phone{position:absolute;left:50%;transform:translateX(-50%);top:214px;width:336px;border-radius:54px;background:#05070c;
  padding:10px;box-shadow:0 30px 80px rgba(0,0,0,.6),0 0 0 1.5px rgba(128,207,255,.25),0 0 60px rgba(33,150,243,.25)}
.screen{border-radius:44px;overflow:hidden;position:relative;background:#070B12}
.sb{height:40px;display:flex;justify-content:space-between;align-items:center;padding:0 28px 0 32px;font-size:14px;font-weight:600;color:#F5F7FA}
.island{position:absolute;top:10px;left:50%;transform:translateX(-50%);width:96px;height:28px;border-radius:14px;background:#000}
.shot{display:block;width:100%}
.bars{display:flex;gap:4px;align-items:center}.bars i{display:block;width:3px;border-radius:1px;background:currentColor}
.bat{width:23px;height:11px;border:1.5px solid currentColor;border-radius:3px;padding:1px;opacity:.9}.bat b{display:block;height:100%;width:80%;background:currentColor;border-radius:1px}
`;

(async () => {
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 440, height: 956 }, deviceScaleFactor: 3 });
  for (const lang of ['tr', 'en']) {
    const dir = path.join(out, lang, 'iphone');
    fs.mkdirSync(dir, { recursive: true });
    for (const [name, shot, trT, trS, enT, enS] of slides) {
      const file = path.join(raw, shot + '.png');
      if (!fs.existsSync(file)) { console.log('⚠ ham ekran yok:', shot); continue; }
      const [title, sub] = lang === 'tr' ? [trT, trS] : [enT, enS];
      const html = `<html><head><meta charset="utf-8"><style>${css}</style></head><body>
        <div class="slide">
          <div class="glow" style="width:280px;height:280px;left:-90px;top:140px;background:#2196F3;opacity:.22"></div>
          <div class="glow" style="width:240px;height:240px;right:-80px;top:520px;background:#80CFFF;opacity:.14"></div>
          <div class="brand">${iconFile ? `<img src="${uri(iconFile)}">` : ''}Haber Akışı</div>
          <div class="head"><h1>${title}</h1><p>${sub}</p></div>
          <div class="phone"><div class="screen"><div class="island"></div>
            <div class="sb"><span>9:41</span><span class="bars"><i style="height:4px"></i><i style="height:6px"></i><i style="height:8px"></i><i style="height:10px"></i>
              <span style="width:6px"></span><span class="bat"><b></b></span></span></div>
            <img class="shot" src="${uri(file)}"></div></div>
        </div></body></html>`;
      await page.setContent(html);
      await page.screenshot({ path: path.join(dir, name + '.png') });
      console.log('✔', lang, name);
    }
  }
  await browser.close();
})();
