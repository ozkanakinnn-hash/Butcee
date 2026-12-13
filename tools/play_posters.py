#!/usr/bin/env python3
"""Google Play afişleri (Midnight Blue): 1080×1920 ekran görüntüleri + 1024×500 öne çıkan görsel.

Kullanım:
  python3 -I tools/play_posters.py <ham_klasör> <çıktı_klasörü> <logo.png>
ham_klasör/<dil>/<ad>.png → çıktı/<dil>/<ad>.png ; çıktı/feature_graphic_1024x500.png
"""
import math
import random
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H = 1080, 1920
BG_TOP, BG_BOTTOM = (5, 17, 40), (12, 38, 76)
TEXT, TEXT2, LIGHT, ACCENT, BORDER = (244, 248, 255), (169, 196, 229), (85, 200, 255), (22, 139, 250), (27, 87, 146)

# (üst etiket, başlık 1, vurgulu başlık 2, kısa alt başlık, (rozet sayı, rozet etiketi))
POSTERS = {
    "tr": {
        "01_ana_sayfa": ("EZAN VAKİTLERİ", "Ezanı", "kaçırma", "İlçene özel vakit, ezan bildirimi ve canlı sayaç", ("5", "vakit takibi")),
        "02_takip": ("NAMAZ TAKİBİ", "Serini", "bozma", "Kıldıklarını işaretle, eksikler kazaya eklensin", ("%94", "bu ay")),
        "03_ramazan_takvim": ("RAMAZAN", "30 gün,", "tek ekranda", "Namaz, Kur'an, zikir ve hedef ilerlemen", ("30", "gün")),
        "04_ramazan_gun": ("HER GÜN YENİ", "Ramazan'ı", "dolu dolu yaşa", "İmsak, iftar, hedefler, ayet ve dua", ("12.", "gün")),
        "05_tarif": ("İFTAR SOFRASI", "Bugün", "ne pişirsem?", "Porsiyona göre tarif, adım adım hazırlanış", ("41", "tarif")),
        "06_kible": ("KIBLE", "Yönünü", "anında bul", "Hassas pusula ve kıble saati", ("141°", "kıble açısı")),
        "07_kuran": ("KUR'AN-I KERÎM", "Kaldığın", "yerden oku", "Sure ve cüz listesi, hatim takibi", ("604", "sayfa")),
        "08_kaza": ("KAZA NAMAZI", "Borcunu", "kolayca kapat", "Hesapla, kıldıkça tek dokunuşla düş", ("6", "vakit")),
        "09_acik_mod": ("TASARIM", "Gece mavisi,", "göz yormaz", "Açık ve koyu tema, Türkçe ve İngilizce", ("2", "tema")),
        "10_rehber": ("RAMAZAN REHBERİ", "Orucunu", "planla", "Oruç takibi, sahur ve iftar hatırlatıcısı", ("30", "günlük menü")),
    },
    "en": {
        "01_ana_sayfa": ("PRAYER TIMES", "Never miss", "the adhan", "District-accurate times, adhan alerts, live countdown", ("5", "daily prayers")),
        "02_takip": ("PRAYER TRACKER", "Keep your", "streak", "Mark prayers; missed ones go to your qada list", ("94%", "this month")),
        "03_ramazan_takvim": ("RAMADAN", "30 days,", "one screen", "Your prayer, Qur'an, dhikr and goal progress", ("30", "days")),
        "04_ramazan_gun": ("EVERY DAY", "Make the most", "of Ramadan", "Imsak, iftar, goals, verse and prayer", ("12", "day")),
        "05_tarif": ("IFTAR TABLE", "What to", "cook today?", "Recipes by servings, step by step", ("41", "recipes")),
        "06_kible": ("QIBLA", "Find the", "qibla instantly", "Precise compass and qibla time", ("141°", "qibla angle")),
        "07_kuran": ("THE HOLY QUR'AN", "Pick up", "where you left", "Surah and juz lists, khatm tracking", ("604", "pages")),
        "08_kaza": ("QADA PRAYERS", "Make up", "missed prayers", "Calculate and reduce with one tap", ("6", "prayers")),
        "09_acik_mod": ("DESIGN", "Midnight blue,", "easy on the eyes", "Light and dark themes, Turkish and English", ("2", "themes")),
        "10_rehber": ("RAMADAN GUIDE", "Plan your", "fast", "Fasting log, suhoor and iftar reminders", ("30", "daily menus")),
    },
}


def font(hint: str, size: int):
    path = subprocess.run(["fc-match", "-f", "%{file}", hint], capture_output=True, text=True).stdout
    return ImageFont.truetype(path, size)


def star_path(cx, cy, r, inner=0.72, n=8):
    pts = []
    for k in range(n * 2):
        a = math.pi / n * k - math.pi / 2
        rr = r if k % 2 == 0 else r * inner
        pts.append((cx + rr * math.cos(a), cy + rr * math.sin(a)))
    return pts


def background(w, h, seed=7):
    img = Image.new("RGB", (w, h), BG_TOP)
    d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / h
        d.line([(0, y), (w, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(BG_TOP, BG_BOTTOM)))
    # Işıltılar
    for (cx, cy, r, col, a) in [(w * 0.85, h * 0.08, w * 0.55, (22, 139, 250), 110), (w * 0.05, h * 0.75, w * 0.6, (22, 185, 255), 55)]:
        m = Image.new("L", (w, h), 0)
        ImageDraw.Draw(m).ellipse([cx - r, cy - r, cx + r, cy + r], fill=a)
        m = m.filter(ImageFilter.GaussianBlur(r * 0.45))
        img = Image.composite(Image.new("RGB", (w, h), col), img, m)
    # İnce geometrik desen (sekiz köşeli yıldızlar)
    pat = Image.new("L", (w, h), 0)
    pd = ImageDraw.Draw(pat)
    step = 150 if w > 600 else 90
    for yy in range(-step, h + step, step):
        for xx in range(-step, w + step, step):
            ox = step / 2 if (yy // step) % 2 else 0
            pd.polygon(star_path(xx + ox, yy, step * 0.34), outline=255)
    pat = pat.point(lambda v: v * 0.07)
    img = Image.composite(Image.new("RGB", (w, h), (120, 170, 230)), img, pat)
    # Yıldız tozları
    rnd = random.Random(seed)
    d = ImageDraw.Draw(img)
    for _ in range(int(w * h / 9000)):
        x, y = rnd.uniform(0, w), rnd.uniform(0, h * 0.5)
        s = rnd.choice([1, 1, 1.5, 2])
        c = rnd.randint(120, 220)
        d.ellipse([x - s, y - s, x + s, y + s], fill=(c, c + 15 if c < 240 else c, 255))
    return img


def rounded(img, r):
    m = Image.new("L", img.size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, img.width - 1, img.height - 1], r, fill=255)
    out = img.convert("RGBA")
    out.putalpha(m)
    return out


def gradient_text(base, xy, text, fnt, c1, c2):
    """Soldan sağa gradyan metin."""
    d = ImageDraw.Draw(base)
    l, t, r, b = d.textbbox(xy, text, font=fnt)
    mask = Image.new("L", base.size, 0)
    ImageDraw.Draw(mask).text(xy, text, font=fnt, fill=255)
    grad = Image.new("RGB", base.size)
    gd = ImageDraw.Draw(grad)
    for x in range(l, r + 1):
        t2 = (x - l) / max(1, r - l)
        gd.line([(x, t), (x, b)], fill=tuple(int(a + (bb - a) * t2) for a, bb in zip(c1, c2)))
    base.paste(grad, (0, 0), mask)
    return r - l


def phone(shot: Image.Image, width: int):
    """Cihaz çerçevesi: koyu gövde + ışıklı ince kenar + yuvarlak ekran."""
    bezel = int(width * 0.028)
    sw = width - bezel * 2
    s = shot.convert("RGB").resize((sw, round(shot.height * sw / shot.width)), Image.LANCZOS)
    hgt = s.height + bezel * 2
    body = Image.new("RGBA", (width, hgt), (0, 0, 0, 0))
    bd = ImageDraw.Draw(body)
    rad = int(width * 0.11)
    bd.rounded_rectangle([0, 0, width - 1, hgt - 1], rad, fill=(8, 16, 32, 255))
    bd.rounded_rectangle([1, 1, width - 2, hgt - 2], rad, outline=(70, 140, 220, 255), width=3)
    bd.rounded_rectangle([5, 5, width - 6, hgt - 6], rad - 4, outline=(25, 50, 90, 255), width=2)
    body.alpha_composite(rounded(s, rad - bezel), (bezel, bezel))
    # Kamera deliği
    cx = width // 2
    bd = ImageDraw.Draw(body)
    bd.ellipse([cx - 11, bezel + 18, cx + 11, bezel + 40], fill=(5, 8, 14, 255))
    return body


def crescent(img, cx, cy, r):
    """Işıltılı hilal (sağ üst süs)."""
    w, h = img.size
    glow = Image.new("L", (w, h), 0)
    ImageDraw.Draw(glow).ellipse([cx - r * 2.2, cy - r * 2.2, cx + r * 2.2, cy + r * 2.2], fill=90)
    glow = glow.filter(ImageFilter.GaussianBlur(r * 0.9))
    img = Image.composite(Image.new("RGBA", (w, h), (85, 200, 255, 255)), img, glow)
    m = Image.new("L", (w, h), 0)
    md = ImageDraw.Draw(m)
    md.ellipse([cx - r, cy - r, cx + r, cy + r], fill=255)
    md.ellipse([cx - r + r * 0.45, cy - r - r * 0.15, cx + r + r * 0.45, cy + r - r * 0.15], fill=0)
    m = m.filter(ImageFilter.GaussianBlur(1.2))
    moon = Image.new("RGBA", (w, h), (225, 240, 255, 255))
    img.paste(moon, (0, 0), m)
    return img


def badge(img, x, y, num, label):
    """Telefonun kenarından taşan cam rozet: büyük rakam + etiket."""
    d = ImageDraw.Draw(img)
    fn, fl = font("Inter Display:style=Black", 92), font("Inter:style=SemiBold", 30)
    tw = max(d.textlength(num, font=fn), d.textlength(label, font=fl))
    bw, bh = int(tw + 76), 178
    sh = Image.new("L", img.size, 0)
    ImageDraw.Draw(sh).rounded_rectangle([x + 8, y + 18, x + bw + 8, y + bh + 18], 36, fill=200)
    sh = sh.filter(ImageFilter.GaussianBlur(22))
    img = Image.composite(Image.new("RGBA", img.size, (0, 6, 18, 255)), img, sh)
    card = Image.new("RGBA", (bw, bh), (0, 0, 0, 0))
    cd = ImageDraw.Draw(card)
    for i in range(bh):
        t = i / bh
        cd.line([(0, i), (bw, i)], fill=(int(24 + 10 * t), int(66 - 20 * t), int(120 - 30 * t), 255))
    card = rounded(card, 36)
    ImageDraw.Draw(card).rounded_rectangle([1, 1, bw - 2, bh - 2], 36, outline=(110, 200, 255, 255), width=3)
    img.alpha_composite(card, (x, y))
    gradient_text(img, (x + 38, y + 16), num, fn, (150, 225, 255), (40, 160, 255))
    ImageDraw.Draw(img).text((x + 40, y + 126), label, font=fl, fill=TEXT)
    return img


def poster(shot_path: Path, logo: Image.Image, name: str, over: str, l1: str, l2: str, sub: str, bdg, out: Path):
    img = background(W, H).convert("RGBA")
    img = crescent(img, W - 150, 170, 58)
    d = ImageDraw.Draw(img)
    # Marka
    lg = rounded(logo.resize((64, 64), Image.LANCZOS), 16)
    img.alpha_composite(lg, (76, 70))
    d.text((156, 102), name, font=font("Inter Display:style=SemiBold", 36), fill=TEXT, anchor="lm")
    # Üst etiket (aralıklı, vurgu renginde, solunda çizgi)
    fo = font("Inter:style=Bold", 28)
    y = 196
    d.line([(78, y + 17), (126, y + 17)], fill=LIGHT, width=4)
    x0 = 142
    for ch in over:  # harf aralığı
        d.text((x0, y), ch, font=fo, fill=LIGHT)
        x0 += d.textlength(ch, font=fo) + 4
    y += 62
    # Başlık: 1. satır beyaz, 2. satır gradyan ve daha iri
    def fit(text, hint, size):
        while d.textlength(text, font=font(hint, size)) > W - 156 and size > 64:
            size -= 4
        return font(hint, size), size
    f1, s1 = fit(l1, "Inter Display:style=ExtraBold", 118)
    d.text((76, y), l1, font=f1, fill=TEXT)
    y += int(s1 * 1.08)
    f2, s2 = fit(l2, "Inter Display:style=Black", 128)
    # Başlık arkasına hafif ışıma
    gl = Image.new("L", (W, H), 0)
    ImageDraw.Draw(gl).text((76, y), l2, font=f2, fill=160)
    gl = gl.filter(ImageFilter.GaussianBlur(18))
    img = Image.composite(Image.new("RGBA", (W, H), (22, 139, 250, 255)), img, gl)
    gradient_text(img, (76, y), l2, f2, (140, 225, 255), (22, 139, 250))
    y += int(s2 * 1.12) + 26
    d = ImageDraw.Draw(img)
    d.text((78, y), sub, font=font("Inter:style=Medium", 34), fill=TEXT2)
    y += 86
    # Telefon
    ph = phone(Image.open(shot_path), 800)
    px = W - ph.width - 60
    glow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(glow).rounded_rectangle([px - 20, y + 20, px + ph.width + 20, H + 200], 120, fill=170)
    glow = glow.filter(ImageFilter.GaussianBlur(70))
    img = Image.composite(Image.new("RGBA", (W, H), (22, 120, 240, 255)), img, glow)
    img.alpha_composite(ph.crop((0, 0, ph.width, min(ph.height, H - y))), (px, y))
    # Rozet: telefonun sol kenarından taşar
    img = badge(img, 40, y + 360, *bdg)
    # Alt kararma
    fade = Image.new("L", (W, H), 0)
    fdraw = ImageDraw.Draw(fade)
    for i in range(140):
        fdraw.line([(0, H - 140 + i), (W, H - 140 + i)], fill=int(180 * i / 140))
    img = Image.composite(Image.new("RGBA", (W, H), BG_BOTTOM + (255,)), img, fade)
    out.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out, "PNG", optimize=True)


FG_TEXT = {
    "tr": ("Vakit · Namaz takibi · Ramazan", ["Ezan bildirimi ve iftar sayacı", "30 günlük Ramazan takvimi ve 41 tarif", "Kıble, Kur'an, kaza ve zikirmatik"]),
    "en": ("Prayer times · Tracker · Ramadan", ["Adhan alerts and iftar countdown", "30-day Ramadan calendar, 41 recipes", "Qibla, Quran, qada and dhikr"]),
}


def feature_graphic(raw: Path, logo: Image.Image, out: Path, lang: str = "tr"):
    sub, bullets = FG_TEXT[lang]
    fw, fh = 1024, 500
    img = background(fw, fh, seed=3).convert("RGBA")
    img = crescent(img, 540, 80, 30)
    d = ImageDraw.Draw(img)
    lg = rounded(logo.resize((92, 92), Image.LANCZOS), 22)
    img.alpha_composite(lg, (56, 70))
    d.text((56, 190), "Ezan & Vakit", font=font("Inter Display:style=Bold", 62), fill=TEXT)
    gradient_text(img, (56, 262), sub, font("Inter Display:style=SemiBold", 30), (120, 215, 255), (22, 139, 250))
    fs = font("Inter:style=Regular", 22)
    for i, t in enumerate(bullets):
        yy = 324 + i * 36
        d.ellipse([58, yy + 8, 66, yy + 16], fill=LIGHT)
        d.text((78, yy), t, font=fs, fill=TEXT2)
    # İki telefon
    for i, (name, x, y, wdt) in enumerate([("03_ramazan_takvim", 600, 70, 210), ("01_ana_sayfa", 790, 30, 220)]):
        ph = phone(Image.open(raw / lang / f"{name}.png"), wdt)
        if y + ph.height > fh:
            ph = ph.crop((0, 0, ph.width, fh - y))
        sh = Image.new("L", (fw, fh), 0)
        ImageDraw.Draw(sh).rounded_rectangle([x, y + 10, x + ph.width, fh + 40], 30, fill=140)
        sh = sh.filter(ImageFilter.GaussianBlur(24))
        img = Image.composite(Image.new("RGBA", (fw, fh), (2, 8, 20, 255)), img, sh)
        img.alpha_composite(ph, (x, y))
    img.convert("RGB").save(out, "PNG", optimize=True)


def main(src, dst, logo_path):
    src, dst = Path(src), Path(dst)
    logo = Image.open(logo_path).convert("RGB")
    for lang, items in POSTERS.items():
        for key, (over, l1, l2, sub, bdg) in items.items():
            shot = src / lang / f"{key}.png"
            if not shot.exists():
                print("eksik:", shot); continue
            poster(shot, logo, "Ezan & Vakit", over, l1, l2, sub, bdg, dst / lang / f"{key}.png")
            print("ok", lang, key)
    feature_graphic(src, logo, dst / "feature_graphic_1024x500.png")
    feature_graphic(src, logo, dst / "feature_graphic_1024x500_en.png", "en")


if __name__ == "__main__":
    main(*sys.argv[1:4])
