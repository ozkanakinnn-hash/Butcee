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
from play_posters import feature_graphic, font, phone, rounded, gradient_text  # noqa: E402

W, H = 1080, 1920
TEXT, TEXT2, LIGHT, ACCENT = (244, 248, 255), (190, 212, 240), (85, 200, 255), (22, 139, 250)
HERO_DIR = Path(__file__).resolve().parent.parent / "app/src/main/res/drawable-nodpi"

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
# kart: ("kart", ham_klasör/<dil>/kart_<kaynak>.png, genişlik, x, y, açı); kartları StoreShotsTest gerçek ekrandan keser
# Yalnız uygulamada gerçekten açılabilen ekranlar gösterilir.
def specs(tr):
    x = lambda a, b: a if tr else b
    return [
        ("01_vakit", "2030", "01_ana_sayfa", x("Hiçbir vakti", "Never miss"), x("kaçırma", "a prayer"), x("İlçene özel ezan vakti, saniye saniye geri sayım", "District-accurate times, live countdown"), x("İlçe ilçe vakit", "District-level times"),
         [("kart", "sayac", 780, 280, 1080, -2)]),
        ("02_namazdan_sonra", "0500", "02_namazdan_sonra", x("Namazdan sonra", "After prayer"), x("bir dakika", "take a minute"), x("İstiğfar, Âyetü'l-Kürsî, tesbihat ve dua", "Istighfar, Ayat al-Kursi, tasbihat and dua"), x("Adım adım", "Step by step"), []),
        ("03_rahmet", "1700", "04_rahmet", x("Kaybettiklerini", "Remember"), x("rahmetle an", "those you lost"), x("Yıl dönümlerinde ve kandillerde hatırlatır", "Reminders on anniversaries and blessed nights"), x("Rahmet Defteri", "Book of Mercy"),
         [("kart", "kisi", 860, 180, 1240, 2)]),
        ("04_takip", "0800", "03_takip", x("Kaçırdığın vakti", "Stay on time"), x("birlikte toparla", "every day"), x("Vakit çıkmadan bir kez hatırlatır", "One gentle reminder before time runs out"), x("Vakit Yoldaşı", "Prayer Companion"),
         [("kart", "yoldas", 640, 400, 1180, -2)]),
        ("05_kissa", "1500", "06_kissa", x("Her gün", "A new story"), x("yeni bir kıssa", "every day"), x("Bir dakikada oku, bugüne bir ders al", "One minute to read, one lesson for today"), x("60 kıssa", "60 stories"), []),
        ("06_oruc", "1700", "03_takip", x("Orucunu", "Track your"), x("takip et", "fasting days"), x("Oruçlu günde iftar menüsü ana sayfanda", "An iftar menu on Home on fasting days"), x("Günün iftar menüsü", "Daily iftar menu"),
         [("kart", "menu", 560, 480, 1010, 3)]),
        ("07_kuran", "0630", "05_kuran", x("Kur'an-ı Kerîm", "The Holy Quran"), x("hep yanında", "always with you"), x("Kaldığın yerden oku, hatmini takip et", "Continue reading, track your khatm"), x("604 sayfa", "604 pages"), []),
        ("08_kible", "1000", "07_kible", x("Kıbleni", "Find the"), x("anında bul", "qibla instantly"), x("Hassas pusula, kıble açısı ve kıble saati", "Precise compass, qibla angle and qibla time"), x("Kâbe yönü 147°", "Qibla 147°"), []),
    ]


ADS = {"tr": specs(True), "en": specs(False)}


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
    shot = Image.open(raw / lang / f"{screen}.png")
    ph = phone(shot, 760, hole=False)
    ph = ph.crop((0, 0, ph.width, min(ph.height, H - top + 40)))
    shadowed(img, ph, (W - ph.width) // 2, top, blur=40, alpha=200, off=24)
    for kind, src, width, x, y, ang in floats:
        if kind == "kart":
            c = Image.open(raw / lang / f"kart_{src}.png").convert("RGB")
            c = c.resize((width, int(c.height * width / c.width)), Image.LANCZOS)
            layer = glass_frame(c)
        elif kind == "notif":
            layer = notification(lang, width)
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
        logo = Image.open(Path(__file__).resolve().parent.parent / "docs/store/play_store_icon_512.png").convert("RGB")
        feature_graphic(src, logo, dst / f"feature_{lang}.png", lang)


if __name__ == "__main__":
    main(*sys.argv[1:3])
