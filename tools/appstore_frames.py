#!/usr/bin/env python3
"""App Store için başlıklı ekran görüntüleri (6,9" iPhone, 1320×2868).

Kullanım: python3 tools/appstore_frames.py docs/appstore/raw docs/appstore/framed
raw/<dil>/<ad>.png dosyalarını gece mavisi zemin, üstte başlık + alt başlık ile çerçeveler.
"""
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H = 1320, 2868
FONT_BOLD = "Inter Display:style=Bold"

CAPTIONS = {
    "tr": {
        "01_ana_sayfa": ("Namazını takip et", "Vakitler, geri sayım ve bugünün halkası tek ekranda"),
        "02_takip": ("Seri ve aylık görünüm", "Kıldıklarını işaretle, eksikler kazaya eklensin"),
        "03_ramazan_takvim": ("30 günlük Ramazan takvimi", "Her gün namaz, Kur'an ve zikir ilerlemen"),
        "04_ramazan_gun": ("Ramazan'ın her günü", "İmsak, iftar, hedefler, ayet ve dua kaynaklarıyla"),
        "05_tarif": ("İftar tarifleri", "Porsiyon ayarı, malzeme listesi, adım adım"),
        "06_kible": ("Kıble pusulası", "Kâbe yönü, sade ve net"),
        "07_kuran": ("Kur'an-ı Kerim", "Sayfa sayfa okuma ve hatim takibi"),
        "08_kaza": ("Kaza namazı takibi", "Borcunu gör, kıldıkça düş"),
        "09_acik_mod": ("Açık ve koyu tema", "Gece mavisi tasarım, gündüz de rahat okunur"),
        "10_rehber": ("Ramazan Rehberi", "Günlük hedefler, menüler ve oruç bilgileri"),
    },
    "en": {
        "01_ana_sayfa": ("Track every prayer", "Times, countdown and today's ring on one screen"),
        "02_takip": ("Streaks and monthly view", "Mark prayers; missed ones go to your qada list"),
        "03_ramazan_takvim": ("30-day Ramadan calendar", "Your daily prayer, Qur'an and dhikr progress"),
        "04_ramazan_gun": ("Every day of Ramadan", "Imsak, iftar, goals, verse and prayer with sources"),
        "05_tarif": ("Iftar recipes", "Adjustable servings, ingredients, step by step"),
        "06_kible": ("Qibla compass", "Direction of the Kaaba, clear and simple"),
        "07_kuran": ("The Holy Qur'an", "Read page by page and track your khatm"),
        "08_kaza": ("Qada prayer log", "See what you owe, reduce it as you pray"),
        "09_acik_mod": ("Light and dark mode", "Midnight blue design, easy to read by day"),
        "10_rehber": ("Ramadan Guide", "Daily goals, menus and fasting tips"),
    },
}


def font(path_hint: str, size: int) -> ImageFont.FreeTypeFont:
    import subprocess
    path = subprocess.run(["fc-match", "-f", "%{file}", path_hint], capture_output=True, text=True).stdout
    return ImageFont.truetype(path, size)


def background() -> Image.Image:
    top, bottom = (6, 21, 47), (16, 45, 85)
    img = Image.new("RGB", (W, H), top)
    d = ImageDraw.Draw(img)
    for y in range(H):
        t = y / H
        d.line([(0, y), (W, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(top, bottom)))
    # Yumuşak mavi parıltı
    glow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(glow).ellipse([W * 0.1, -300, W * 0.9, 900], fill=90)
    glow = glow.filter(ImageFilter.GaussianBlur(220))
    img = Image.composite(Image.new("RGB", (W, H), (22, 120, 220)), img, glow)
    # Yıldızlar
    d = ImageDraw.Draw(img)
    rnd = random.Random(27)
    for _ in range(90):
        x, y, r = rnd.uniform(0, W), rnd.uniform(0, 700), rnd.uniform(1.2, 3.4)
        a = rnd.randint(90, 220)
        d.ellipse([x - r, y - r, x + r, y + r], fill=(a, a + 10 if a < 245 else 255, 255))
    return img


def wrap(draw, text, fnt, max_w):
    words, lines, cur = text.split(), [], ""
    for w in words:
        t = (cur + " " + w).strip()
        if draw.textlength(t, font=fnt) <= max_w:
            cur = t
        else:
            lines.append(cur)
            cur = w
    if cur:
        lines.append(cur)
    return lines


def frame(shot: Path, title: str, sub: str, out: Path):
    img = background()
    d = ImageDraw.Draw(img)
    ft, fs = font(FONT_BOLD, 104), font("Inter:style=Medium", 50)
    y = 150
    for line in wrap(d, title, ft, W - 160):
        d.text((W / 2, y), line, font=ft, fill=(244, 248, 255), anchor="ma")
        y += 122
    y += 14
    for line in wrap(d, sub, fs, W - 200):
        d.text((W / 2, y), line, font=fs, fill=(85, 200, 255), anchor="ma")
        y += 66

    # Telefon görüntüsü: yuvarlak köşe, ince kenar, gölge
    sw = 1000
    s = Image.open(shot).convert("RGB")
    s = s.resize((sw, round(s.height * sw / s.width)), Image.LANCZOS)
    top = max(y + 70, H - s.height - 60)
    x = (W - sw) // 2
    radius = 78
    mask = Image.new("L", s.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, s.width - 1, s.height - 1], radius, fill=255)
    shadow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(shadow).rounded_rectangle([x - 6, top + 20, x + sw + 6, top + s.height + 30], radius, fill=170)
    shadow = shadow.filter(ImageFilter.GaussianBlur(40))
    img = Image.composite(Image.new("RGB", (W, H), (2, 8, 20)), img, shadow)
    img.paste(s, (x, top), mask)
    ImageDraw.Draw(img).rounded_rectangle([x - 3, top - 3, x + sw + 2, top + s.height + 2], radius + 3,
                                          outline=(27, 87, 146), width=6)
    out.parent.mkdir(parents=True, exist_ok=True)
    img.save(out, "PNG", optimize=True)


def main(src: str, dst: str):
    for lang, caps in CAPTIONS.items():
        for name, (title, sub) in caps.items():
            shot = Path(src) / lang / f"{name}.png"
            if not shot.exists():
                print("eksik:", shot)
                continue
            frame(shot, title, sub, Path(dst) / lang / f"{name}.png")
            print("ok:", lang, name)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
