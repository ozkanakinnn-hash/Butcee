// Play ekran görüntüleri (1.1.2): 1080×1920 (9:16), başlıklı Android telefon çerçevesi + öne çıkan görsel 1024×500.
// Ham ekranlar: tool/promo/capture.dart (PROMO_DARK=1, 360×740 @2, PROMO_LIVE ile sunucudaki gerçek doğrulanmış
// olaylar; yayıncı başlığı/fotoğrafı yok). Kullanım: node cerceve-112.js <ham-klasör> <çıktı-klasörü>
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');

const raw = process.argv[2];
const out = process.argv[3];
const lang = process.argv[4] || 'tr'; // tr | en (başlıklar; uygulama arayüzü Türkçe)
const uri = (f) => 'data:image/png;base64,' + fs.readFileSync(f).toString('base64');
const iconPath = path.join(__dirname, '../../brand/play-ikon-512.png');
const iconFile = fs.existsSync(iconPath) ? iconPath : null;

// [dosya, ham ekran, başlık, alt başlık]
const slides = [
  ['01-gunun-bulteni', 'bugun', 'Günün <b>bülteni</b>', 'Sabah, öğle, akşam ve gece; yapay zekâ özetiyle'],
  ['02-dogrulanmis-olay', 'detay', '<b>Doğrulanmış</b> olaylar', 'Birden çok bağımsız kaynakta teyit, editör özeti'],
  ['03-son-dakika', 'sondakika', 'Son dakika, <b>hızlı</b>', 'Önemli gelişmeler anında, tek akışta'],
  ['04-deprem', 'deprem', '<b>Deprem</b> uyarısı', 'Bölgendeki depremler anında · Kaynak: AFAD'],
  ['05-piyasalar', 'piyasa', 'Döviz ve altın <b>alarmı</b>', 'Belirlediğin eşik geçilince bildirim'],
  ['06-kitaplik', 'kitaplik', 'Kaydet, <b>internetsiz oku</b>', 'Kaydedilenler, favoriler ve okuma geçmişi'],
];

const EN = {
  '01-gunun-bulteni': ['Bulletin of <b>the day</b>', 'Morning, midday, evening and night, with an AI summary'],
  '02-dogrulanmis-olay': ['<b>Verified</b> events', 'Confirmed by several independent sources, AI editor summary'],
  '03-son-dakika': ['Breaking news, <b>fast</b>', 'Important developments instantly, in one feed'],
  '04-deprem': ['<b>Earthquake</b> alerts', 'Quakes near you instantly · Source: AFAD'],
  '05-piyasalar': ['Currency and gold <b>alerts</b>', 'Get notified when your threshold is crossed'],
  '06-kitaplik': ['Save and <b>read offline</b>', 'Saved stories, favorites and reading history'],
};

const css = `
*{box-sizing:border-box;margin:0}
body{width:540px;height:960px;overflow:hidden;font-family:Roboto,"Noto Sans","Helvetica Neue",sans-serif}
.slide{width:540px;height:960px;position:relative;color:#F5F7FA;overflow:hidden;
  background:radial-gradient(120% 70% at 80% 10%,#14335f 0%,#0b1a30 45%,#070B12 100%)}
.glow{position:absolute;border-radius:50%;filter:blur(60px)}
.brand{position:absolute;top:34px;left:0;right:0;display:flex;justify-content:center;align-items:center;gap:8px;
  font-size:16px;font-weight:700;color:rgba(245,247,250,.88)}
.brand img{width:26px;height:26px;border-radius:7px}
.head{position:absolute;top:72px;left:30px;right:30px;text-align:center}
.head h1{font-size:40px;line-height:1.1;font-weight:800;letter-spacing:-.6px}
.head h1 b{color:#80CFFF}
.head p{margin-top:12px;font-size:18px;line-height:1.35;color:#AAB5C5}
.phone{position:absolute;left:50%;transform:translateX(-50%);top:222px;width:368px;border-radius:40px;background:#05070c;
  padding:9px;box-shadow:0 30px 80px rgba(0,0,0,.6),0 0 0 1.5px rgba(128,207,255,.25),0 0 60px rgba(33,150,243,.25)}
.screen{border-radius:32px;overflow:hidden;position:relative;background:#070B12}
.sb{height:30px;display:flex;justify-content:space-between;align-items:center;padding:0 22px;font-size:13px;font-weight:600}
.cam{position:absolute;top:9px;left:50%;transform:translateX(-50%);width:12px;height:12px;border-radius:50%;background:#000}
.shot{display:block;width:100%}
`;

(async () => {
  fs.mkdirSync(out, { recursive: true });
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 540, height: 960 }, deviceScaleFactor: 2 });
  for (const [name, shot, trTitle, trSub] of slides) {
    const [title, sub] = lang === 'en' && EN[name] ? EN[name] : [trTitle, trSub];
    const file = path.join(raw, shot + '.png');
    if (!fs.existsSync(file)) { console.log('⚠ ham ekran yok:', shot); continue; }
    await page.setContent(`<html><head><meta charset="utf-8"><style>${css}</style></head><body><div class="slide">
      <div class="glow" style="width:300px;height:300px;left:-100px;top:160px;background:#2196F3;opacity:.22"></div>
      <div class="glow" style="width:260px;height:260px;right:-90px;top:560px;background:#80CFFF;opacity:.14"></div>
      <div class="brand">${iconFile ? `<img src="${uri(iconFile)}">` : ''}Haber Akışı</div>
      <div class="head"><h1>${title}</h1><p>${sub}</p></div>
      <div class="phone"><div class="screen"><div class="cam"></div>
        <div class="sb"><span>9:41</span><span>▾ ▴ ▮</span></div>
        <img class="shot" src="${uri(file)}"></div></div>
    </div></body></html>`);
    await page.screenshot({ path: path.join(out, name + '.png') });
    console.log('✔', name);
  }
  // Öne çıkan görsel 1024×500
  const fp = await browser.newPage({ viewport: { width: 1024, height: 500 }, deviceScaleFactor: 1 });
  const b1 = path.join(raw, 'bugun.png');
  await fp.setContent(`<html><head><meta charset="utf-8"><style>
    *{margin:0;box-sizing:border-box} body{width:1024px;height:500px;overflow:hidden;font-family:Roboto,"Noto Sans",sans-serif;color:#F5F7FA}
    .w{width:1024px;height:500px;position:relative;background:radial-gradient(90% 120% at 85% 20%,#1a4478 0%,#0b1a30 50%,#070B12 100%)}
    .t{position:absolute;left:64px;top:110px;width:560px}
    .b{display:flex;align-items:center;gap:14px;font-size:30px;font-weight:800} .b img{width:56px;height:56px;border-radius:14px}
    h1{margin-top:26px;font-size:52px;line-height:1.08;font-weight:800;letter-spacing:-1px} h1 b{color:#80CFFF}
    p{margin-top:18px;font-size:22px;color:#AAB5C5}
    .ph{position:absolute;right:70px;top:46px;width:250px;border-radius:30px;padding:7px;background:#05070c;transform:rotate(4deg);
      box-shadow:0 30px 70px rgba(0,0,0,.6),0 0 0 1.5px rgba(128,207,255,.25)}
    .ph img{display:block;width:100%;border-radius:24px}
  </style></head><body><div class="w">
    <div class="t"><div class="b">${iconFile ? `<img src="${uri(iconFile)}">` : ''}Haber Akışı</div>
      ${lang === 'en' ? '<h1>A <b>verified</b> agenda,<br>instant earthquake alerts</h1><p>Daily bulletins · Breaking news · Currency and gold alerts</p>'
        : '<h1>Doğrulanmış <b>gündem</b>,<br>anında deprem uyarısı</h1><p>Günün bülteni · Son dakika · Döviz ve altın alarmı</p>'}</div>
    ${fs.existsSync(b1) ? `<div class="ph"><img src="${uri(b1)}"></div>` : ''}
  </div></body></html>`);
  await fp.screenshot({ path: path.join(out, 'one-cikan-gorsel.png') });
  console.log('✔ one-cikan-gorsel');
  await browser.close();
})();
