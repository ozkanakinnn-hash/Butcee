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
        "01_plan": ("Beş vakit, senin gününe göre", "İşin ve toplantıların arasındaki boşluğu bulur"),
        "02_gun": ("Dolu saatler ve namazlar tek planda", "Neden o saat, bir bakışta belli"),
        "03_hafta": ("Haftanı önceden gör", "Hangi vakitte ara gerekeceğini bugünden bil"),
        "04_saatler": ("Saatlerini bir kez gir", "Ya da telefon takvimini bağla"),
        "05_kaza": ("Kaza borcuna gerçek bir plan", "Günlük tempo seç, biteceği günü gör"),
        "06_ramazan": ("Ramazan'da 30 günlük takvim", "İmsak, iftar ve günlük hedeflerin"),
        "07_tarif": ("Akşama iftar menüsü", "41 tarif, kişi sayısına göre malzeme"),
        "08_acik": ("Gündüz de rahat okunur", "Açık ve koyu tema"),
    },
    "en": {
        "01_plan": ("Five prayers that fit your day", "Finds the gap between work and meetings"),
        "02_gun": ("Busy hours and prayers in one plan", "See why each time was chosen"),
        "03_hafta": ("See your week in advance", "Know today where you will need a break"),
        "04_saatler": ("Enter your hours once", "Or connect your iPhone calendar"),
        "05_kaza": ("A real plan for missed prayers", "Pick a daily pace, see the finish date"),
        "06_ramazan": ("A 30-day Ramadan calendar", "Imsak, iftar and your daily goals"),
        "07_tarif": ("Iftar recipes for tonight", "41 traditional Turkish recipes"),
        "08_acik": ("Easy to read by day", "Light and dark mode"),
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
