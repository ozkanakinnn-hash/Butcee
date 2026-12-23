#!/usr/bin/env python3
"""Google Play reklam afişleri (Midnight Blue + saate göre değişen vakit görselleri).

Her afiş: farklı vakit görseli arka plan → üstte ortalı büyük iki satır başlık (beyaz + mavi gradyan)
→ alt başlık → ortada telefon (alttan taşar) → ekrandan "fırlayan" cam kartlar (gerçek ekrandan kırpılır).

Kullanım:
  python3 -I tools/play_ads.py <ham_klasör> <çıktı_klasörü> <logo.png>
ham_klasör/<dil>/<ad>.png ve ham_klasör/<dil>/widgets/*.png (Robolectric çizimleri)
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, str(Path(__file__).resolve().parent))
from play_posters import font, phone, rounded, gradient_text  # noqa: E402

W, H = 1080, 1920
TEXT, TEXT2, LIGHT, ACCENT = (244, 248, 255), (190, 212, 240), (85, 200, 255), (22, 139, 250)
HERO_DIR = Path(__file__).resolve().parent.parent / "app/src/main/res/drawable-nodpi"

# Kırpma kutuları (ham ekran 1233×2673 px, 3 px = 1 dp)
CROP = {
    "countdown": ("01_ana_sayfa", (45, 585, 1188, 1395)),
    "vakitler": ("01_ana_sayfa", (45, 1955, 1188, 2385)),
    "stats": ("02_takip", (45, 1500, 1188, 1812)),
    "resume": ("03_kuran", (45, 455, 1188, 822)),
    "listen": ("03_kuran", (45, 892, 1188, 1140)),
    "kabe": ("05_dahasi", (45, 1262, 1188, 1466)),
    "dinle": ("05_dahasi", (45, 1042, 1188, 1240)),
    "zikir": ("05_dahasi", (45, 1478, 1188, 1682)),
    "iftarmenu": ("oruc_home", (120, 2595, 1116, 4005)),
    "orucbugun": ("02_oruc", (96, 2025, 1140, 2310)),
    "iftarsayac": ("oruc_home", (45, 585, 1188, 1395)),
    "esma1": ("07_esma", (45, 214, 1188, 512)),
    "esma2": ("07_esma", (45, 532, 1188, 830)),
    "kazakpi": ("06_kaza", (45, 225, 1188, 655)),
    "kazarow": ("06_kaza", (45, 732, 1188, 892)),
}

T = {
    "tr": {
        "notif_app": "Ezan & Vakit · şimdi",
        "notif_title": "Yatsı Ezanı",
        "notif_text": "Manisa / Saruhanlı için yatsı namazı vakti girdi (19:07).",
        "notif_btn": "✓ Kıldım",
    },
    "en": {
        "notif_app": "Ezan & Vakit · now",
        "notif_title": "Isha Adhan",
        "notif_text": "Isha prayer time has started in Manisa / Saruhanlı (19:07).",
        "notif_btn": "✓ Prayed",
    },
}

# ad: (vakit görseli, ekran, başlık1, başlık2, alt başlık, rozet, kartlar)
# kart: (tür, kaynak, genişlik, x, y, açı)
ADS = {
    "tr": [
        ("01_vakit", "2030", "01_ana_sayfa", "Hiçbir vakti", "kaçırma", "İlçene özel ezan vakti, saniye saniye geri sayım", "Diyanet ilçe vakitleri",
         [("crop", "countdown", 760, 300, 1060, -2)]),
        ("02_oruc", "1700", "02_oruc", "Orucunu", "takip et", "“Bugün oruçluyum” de, iftar menüsü ana sayfana gelsin", "Günün iftar menüsü",
         [("crop", "iftarmenu", 470, 590, 930, 3), ("crop", "orucbugun", 900, 30, 1560, -2)]),
        ("03_widget", "1900", "widgets", "Vakitler", "ana ekranında", "Uygulamayı açmadan vakti gör", "4 widget",
         [("widget", "next", 400, 40, 1340, -4)]),
        ("04_kuran", "0630", "03_kuran", "Kur'an-ı Kerîm", "hep yanında", "Kaldığın yerden oku, hatim takibi, Kur'an dinle", None,
         [("crop", "resume", 860, 20, 960, -2), ("crop", "listen", 820, 240, 1440, 2)]),
        ("05_kible", "1000", "04_kible", "Kıbleni", "anında bul", "Hassas pusula, kıble açısı ve kıble saati", "Kâbe yönü 141°",
         []),
        ("06_hepsi", "1500", "05_dahasi", "Her şey", "tek uygulamada", "Kâbe canlı, Kur'an dinle, zikirmatik, Esmâ ve daha fazlası", None,
         [("crop", "kabe", 760, 300, 820, 3), ("crop", "dinle", 760, 20, 1200, -3), ("crop", "zikir", 760, 300, 1560, 2)]),
        ("07_kaza", "0800", "06_kaza", "Kaza borcunu", "kolayca kapat", "Hesapla, kıldıkça tek dokunuşla düş", None,
         [("crop", "kazakpi", 860, 180, 1000, 2), ("crop", "kazarow", 860, 40, 1500, -2)]),
        ("08_imsakiye", "0500", "08_imsakiye", "Doğru konum,", "doğru vakit", "30 günlük imsakiye, PDF olarak paylaş", "İlçe ilçe vakit",
         [("crop", "vakitler", 900, 90, 1300, -2)]),
    ],
    "en": [
        ("01_vakit", "2030", "01_ana_sayfa", "Never miss", "a prayer", "District-accurate adhan times, live countdown", "Diyanet district times",
         [("crop", "countdown", 760, 300, 1060, -2)]),
        ("02_oruc", "1700", "02_oruc", "Track your", "fasting days", "Mark today as fasting and get an iftar menu on Home", "Daily iftar menu",
         [("crop", "iftarmenu", 470, 590, 930, 3), ("crop", "orucbugun", 900, 30, 1560, -2)]),
        ("03_widget", "1900", "widgets", "Prayer times", "on your home screen", "See the next prayer without opening the app", "4 widgets",
         [("widget", "next", 400, 40, 1340, -4)]),
        ("04_kuran", "0630", "03_kuran", "The Holy Quran", "always with you", "Continue reading, khatm tracker, Quran audio", None,
         [("crop", "resume", 860, 20, 960, -2), ("crop", "listen", 820, 240, 1440, 2)]),
        ("05_kible", "1000", "04_kible", "Find the", "qibla instantly", "Precise compass, qibla angle and qibla time", "Qibla 141°",
         []),
        ("06_hepsi", "1500", "05_dahasi", "Everything", "in one app", "Kaaba live, Quran audio, tasbih, 99 Names and more", None,
         [("crop", "kabe", 760, 300, 820, 3), ("crop", "dinle", 760, 20, 1200, -3), ("crop", "zikir", 760, 300, 1560, 2)]),
        ("07_kaza", "0800", "06_kaza", "Make up", "missed prayers", "Calculate, then tap as you pray", None,
         [("crop", "kazakpi", 860, 180, 1000, 2), ("crop", "kazarow", 860, 40, 1500, -2)]),
        ("08_imsakiye", "0500", "08_imsakiye", "Right place,", "right time", "30-day prayer timetable, share as PDF", "District-level times",
         [("crop", "vakitler", 900, 90, 1300, -2)]),
    ],
}


def hero_bg(slot):
    hero = Image.open(HERO_DIR / f"home_hero_{slot}.webp").convert("RGB")
    s = max(W / hero.width, H / hero.height)
    hero = hero.resize((int(hero.width * s) + 1, int(hero.height * s) + 1), Image.LANCZOS)
    left = (hero.width - W) // 2
    img = hero.crop((left, 0, left + W, H)).filter(ImageFilter.GaussianBlur(7)).convert("RGBA")
    shade = Image.new("RGBA", (W, H))
    sd = ImageDraw.Draw(shade)
    for y in range(H):
        t = y / H
        # üstte yazı için koyu, ortada görsel nefes alsın, altta koyu
        a = 175 - 75 * (t / 0.35) if t < 0.35 else 100 + 120 * ((t - 0.35) / 0.65)
        sd.line([(0, y), (W, y)], fill=(3, 12, 30, int(max(0, min(235, a)))))
    img = Image.alpha_composite(img, shade)
    # mavi ışıma (marka rengi)
    glow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(glow).ellipse([W * 0.1, H * 0.28, W * 0.9, H * 0.75], fill=120)
    glow = glow.filter(ImageFilter.GaussianBlur(160))
    img = Image.composite(Image.new("RGBA", (W, H), (22, 120, 230, 255)), img, glow.point(lambda v: v * 0.45))
    return img


def shadowed(base, layer, x, y, blur=28, alpha=170, off=18):
    sh = Image.new("RGBA", base.size, (0, 0, 0, 0))
    m = Image.new("L", base.size, 0)
    m.paste(layer.split()[3], (x, y + off))
    m = m.filter(ImageFilter.GaussianBlur(blur)).point(lambda v: v * alpha // 255)
    sh.putalpha(m)
    base.alpha_composite(sh)
    base.alpha_composite(layer, (x, y))


def glass_frame(img, radius=30):
    """Kırpılmış kartı yuvarlat + ışıklı ince kenar."""
    r = rounded(img.convert("RGB"), radius)
    ImageDraw.Draw(r).rounded_rectangle([1, 1, r.width - 2, r.height - 2], radius, outline=(110, 200, 255, 255), width=3)
    return r


def place(base, layer, x, y, angle):
    if angle:
        layer = layer.rotate(angle, resample=Image.BICUBIC, expand=True)
    shadowed(base, layer, x, y)


def notification(lang, width):
    t = T[lang]
    h = 300
    card = Image.new("RGBA", (width, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(card)
    d.rounded_rectangle([0, 0, width - 1, h - 1], 40, fill=(14, 38, 76, 248), outline=(110, 200, 255, 255), width=3)
    logo = Image.open(Path(__file__).resolve().parent.parent / "docs/store/play_store_icon_512.png").convert("RGB")
    card.alpha_composite(rounded(logo.resize((84, 84), Image.LANCZOS), 20), (36, 34))
    d.text((140, 40), t["notif_app"], font=font("Inter:style=Medium", 30), fill=TEXT2)
    d.text((140, 80), t["notif_title"], font=font("Inter Display:style=Bold", 46), fill=TEXT)
    d.text((140, 144), t["notif_text"], font=font("Inter:style=Regular", 29), fill=TEXT2)
    # eylem düğmesi
    bf = font("Inter Display:style=Bold", 36)
    bw = int(d.textlength(t["notif_btn"], font=bf)) + 80
    bx, by = 140, 204
    btn = Image.new("RGBA", (bw, 72))
    bd = ImageDraw.Draw(btn)
    for x in range(bw):
        k = x / bw
        bd.line([(x, 0), (x, 71)], fill=(int(22 + 0 * k), int(185 - 46 * k), 255, 255))
    btn = rounded(btn.convert("RGB"), 36)
    card.alpha_composite(btn, (bx, by))
    d.text((bx + bw / 2, by + 36), t["notif_btn"], font=bf, fill=(255, 255, 255), anchor="mm")
    return card


def widget_screen(raw_lang: Path, slot="1900"):
    """Ana ekran: duvar kâğıdı (vakit görseli) + gerçek widget çizimleri."""
    sw, sh = 1233, 2673
    wall = Image.open(HERO_DIR / f"home_hero_{slot}.webp").convert("RGB")
    s = max(sw / wall.width, sh / wall.height)
    wall = wall.resize((int(wall.width * s) + 1, int(wall.height * s) + 1), Image.LANCZOS)
    left = (wall.width - sw) // 2
    scr = wall.crop((left, 0, left + sw, sh)).filter(ImageFilter.GaussianBlur(10)).convert("RGBA")
    scr = Image.alpha_composite(scr, Image.new("RGBA", scr.size, (0, 10, 30, 90)))
    d = ImageDraw.Draw(scr)
    d.text((sw / 2, 330), "19:07", font=font("Inter Display:style=Light", 230), fill=TEXT, anchor="mm")
    wd = raw_lang / "widgets"
    times = Image.open(wd / "times.png").convert("RGBA")
    times = times.resize((1110, int(times.height * 1110 / times.width)), Image.LANCZOS)
    scr.alpha_composite(times, (61, 560))
    spir = Image.open(wd / "spiritual.png").convert("RGBA")
    spir = spir.resize((1110, int(spir.height * 1110 / spir.width)), Image.LANCZOS)
    scr.alpha_composite(spir, (61, 1130))
    nx = Image.open(wd / "next.png").convert("RGBA").resize((520, 520), Image.LANCZOS)
    scr.alpha_composite(nx, (651, 1720))
    # uygulama simgesi yer tutucuları (bulanık nokta yerine sade daireler)
    for i in range(4):
        cx = 170 + i * 297
        d.rounded_rectangle([cx - 85, 2380, cx + 85, 2550], 46, fill=(255, 255, 255, 40))
    return scr.convert("RGB")


def headline(img, l1, l2, sub, badge):
    d = ImageDraw.Draw(img)

    def fit(text, hint, size, maxw=W - 120):
        while d.textlength(text, font=font(hint, size)) > maxw and size > 60:
            size -= 4
        return font(hint, size), size

    y = 120
    f1, s1 = fit(l1, "Inter Display:style=ExtraBold", 120)
    d.text((W / 2, y), l1, font=f1, fill=TEXT, anchor="mt")
    y += int(s1 * 1.12)
    f2, s2 = fit(l2, "Inter Display:style=Black", 128)
    w2 = d.textlength(l2, font=f2)
    # parıltı
    glow = Image.new("L", img.size, 0)
    ImageDraw.Draw(glow).text((W / 2, y), l2, font=f2, fill=200, anchor="mt")
    glow = glow.filter(ImageFilter.GaussianBlur(22)).point(lambda v: v * 0.55)
    img.alpha_composite(Image.composite(Image.new("RGBA", img.size, (30, 150, 255, 255)), Image.new("RGBA", img.size, (0, 0, 0, 0)), glow))
    gradient_text(img, (int(W / 2 - w2 / 2), y), l2, f2, (140, 225, 255), (22, 139, 250))
    y += int(s2 * 1.34)
    fs, _ = fit(sub, "Inter:style=Medium", 40, W - 140)
    d = ImageDraw.Draw(img)
    d.text((W / 2, y), sub, font=fs, fill=TEXT2, anchor="mt")
    y += 70
    if badge:
        bf = font("Inter Display:style=Bold", 34)
        bw = int(d.textlength(badge, font=bf)) + 90
        bx = int(W / 2 - bw / 2)
        pill = Image.new("RGBA", (bw, 70), (0, 0, 0, 0))
        pd = ImageDraw.Draw(pill)
        pd.rounded_rectangle([0, 0, bw - 1, 69], 35, fill=(16, 45, 90, 235), outline=(110, 200, 255, 255), width=3)
        pd.ellipse([26, 27, 42, 43], fill=LIGHT)
        pd.text((bw / 2 + 12, 35), badge, font=bf, fill=TEXT, anchor="mm")
        img.alpha_composite(pill, (bx, y))
        y += 90
    return y


def ad(raw: Path, lang: str, spec, out: Path):
    name, slot, screen, l1, l2, sub, badge, floats = spec
    img = hero_bg(slot)
    top = headline(img, l1, l2, sub, badge) + 20
    top = max(top, 560)
    if screen == "widgets":
        shot = widget_screen(raw / lang)
    else:
        shot = Image.open(raw / lang / f"{screen}.png")
    ph = phone(shot, 760)
    ph = ph.crop((0, 0, ph.width, min(ph.height, H - top + 40)))
    shadowed(img, ph, (W - ph.width) // 2, top, blur=40, alpha=200, off=24)
    for kind, src, width, x, y, ang in floats:
        if kind == "crop":
            fname, box = CROP[src]
            c = Image.open(raw / lang / f"{fname}.png").convert("RGB").crop(box)
            c = c.resize((width, int(c.height * width / c.width)), Image.LANCZOS)
            layer = glass_frame(c)
        elif kind == "notif":
            layer = notification(lang, width)
        elif kind == "widget":
            c = Image.open(raw / lang / "widgets" / f"{src}.png").convert("RGBA")
            layer = c.resize((width, int(c.height * width / c.width)), Image.LANCZOS)
        else:
            continue
        place(img, layer, x, y, ang)
    out.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out, "PNG", optimize=True)


def main(src, dst):
    src, dst = Path(src), Path(dst)
    for lang, specs in ADS.items():
        for spec in specs:
            ad(src, lang, spec, dst / lang / f"{spec[0]}.png")
            print("ok", lang, spec[0])


if __name__ == "__main__":
    main(*sys.argv[1:3])
