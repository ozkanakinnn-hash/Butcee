#!/usr/bin/env python3
"""App Store "Header and Search Results" görselleri (iOS 27 ürün sayfası).

Header: 3840×1646 (21:9), yazısız (App Store alta ikon/ad bindirir), önemli öğeler ortada.
Search Results: 3840×2560 (3:2), kısa başlık + ekranlar.
Kullanım: python3 tools/appstore_header.py docs/appstore/raw docs/appstore/header
"""
import random
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ICON = Path("ios/RamazanRehberi/Assets.xcassets/AppIcon.appiconset/icon.png")
TITLE = {"tr": ("Namaz takibi ve Ramazan Rehberi", "Vakitler, kaza, 30 günlük takvim ve iftar tarifleri"),
         "en": ("Prayer tracker and Ramadan Guide", "Prayer times, qada log, 30-day calendar and iftar recipes")}


def font(hint, size):
    return ImageFont.truetype(subprocess.run(["fc-match", "-f", "%{file}", hint], capture_output=True, text=True).stdout, size)


def sky(w, h, seed=27, moon_at=(0.82, 0.2, 0.09)):
    top, bottom = (5, 17, 40), (14, 42, 82)
    img = Image.new("RGB", (w, h))
    d = ImageDraw.Draw(img)
    for y in range(h):
        t = y / h
        d.line([(0, y), (w, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(top, bottom)))
    glow = Image.new("L", (w, h), 0)
    ImageDraw.Draw(glow).ellipse([w * 0.25, -h * 0.2, w * 0.75, h * 0.75], fill=100)
    glow = glow.filter(ImageFilter.GaussianBlur(h * 0.18))
    img = Image.composite(Image.new("RGB", (w, h), (22, 120, 220)), img, glow)
    d = ImageDraw.Draw(img)
    rnd = random.Random(seed)
    for _ in range(int(w * h / 26000)):
        x, y, r = rnd.uniform(0, w), rnd.uniform(0, h * 0.85), rnd.uniform(1.5, 4.5) * w / 3840
        a = rnd.randint(90, 230)
        d.ellipse([x - r, y - r, x + r, y + r], fill=(a, min(255, a + 10), 255))
    # Hilal (sağ üst)
    cx, cy, R = w * moon_at[0], h * moon_at[1], h * moon_at[2]
    moon = Image.new("L", (w, h), 0)
    md = ImageDraw.Draw(moon)
    md.ellipse([cx - R, cy - R, cx + R, cy + R], fill=255)
    md.ellipse([cx - R * 0.55, cy - R * 1.1, cx + R * 1.45, cy + R * 0.9], fill=0)
    halo = moon.filter(ImageFilter.GaussianBlur(R * 0.4))
    img = Image.composite(Image.new("RGB", (w, h), (120, 190, 255)), img, halo.point(lambda v: v // 2))
    img = Image.composite(Image.new("RGB", (w, h), (250, 236, 200)), img, moon)
    return img


def rmask(size, r):
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, size[0] - 1, size[1] - 1], r, fill=255)
    return m


def phone(canvas, shot, cx, top, w, angle=0, crop_h=None):
    s = Image.open(shot).convert("RGB")
    s = s.resize((w, round(s.height * w / s.width)), Image.LANCZOS)
    r = int(w * 0.08)
    b = max(6, w // 90)
    layer = Image.new("RGBA", (s.width + 2 * b, s.height + 2 * b), (0, 0, 0, 0))
    ImageDraw.Draw(layer).rounded_rectangle([0, 0, layer.width - 1, layer.height - 1], r + b, fill=(30, 92, 155, 255))
    sm = s.convert("RGBA")
    sm.putalpha(rmask(s.size, r))
    layer.alpha_composite(sm, (b, b))
    if angle:
        layer = layer.rotate(angle, resample=Image.BICUBIC, expand=True)
    sh = Image.new("RGBA", layer.size, (2, 8, 20, 255))
    sh.putalpha(layer.getchannel("A").point(lambda a: int(a * 0.65)).filter(ImageFilter.GaussianBlur(w * 0.05)))
    x = int(cx - layer.width / 2)
    canvas.alpha_composite(sh, (x, int(top + w * 0.04)))
    canvas.alpha_composite(layer, (x, int(top)))


def header(raw, lang, out):
    W, H = 3840, 1646
    img = sky(W, H).convert("RGBA")
    # Ekranlar alttan taşar; önemli kısım üst-orta bölgede
    phone(img, raw / lang / "03_ramazan_takvim.png", W / 2 - 900, 330, 760, 6)
    phone(img, raw / lang / "05_tarif.png", W / 2 + 900, 330, 760, -6)
    phone(img, raw / lang / "01_ana_sayfa.png", W / 2, 170, 880)
    # Alt kısmı koyulaştır: App Store'un bindirdiği ikon/ad okunur kalsın
    fade = Image.new("L", (W, H), 0)
    fd = ImageDraw.Draw(fade)
    for y in range(int(H * 0.55), H):
        fd.line([(0, y), (W, y)], fill=int(235 * max(0.0, (y - H * 0.55) / (H * 0.45)) ** 1.3))
    img = Image.composite(Image.new("RGBA", (W, H), (5, 15, 34, 255)), img, fade)
    out.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out, "PNG", optimize=True)


def search(raw, lang, out):
    W, H = 3840, 2560
    img = sky(W, H, 11, (0.94, 0.09, 0.05)).convert("RGBA")
    d = ImageDraw.Draw(img)
    ic = Image.open(ICON).convert("RGB").resize((360, 360), Image.LANCZOS)
    title, sub = TITLE[lang]
    ft, fs = font("Inter Display:style=Bold", 168), font("Inter:style=Medium", 84)
    tw = d.textlength(title, font=ft)
    x0 = (W - (360 + 70 + tw)) / 2
    img.paste(ic, (int(x0), 170), rmask(ic.size, 80))
    d.text((x0 + 430, 350), title, font=ft, fill=(244, 248, 255), anchor="lm")
    d.text((W / 2, 640), sub, font=fs, fill=(85, 200, 255), anchor="ma")
    shots = ["03_ramazan_takvim", "02_takip", "01_ana_sayfa", "05_tarif", "06_kible"]
    xs = [-1300, -650, 0, 650, 1300]
    for i in (0, 4, 1, 3, 2):
        w = 760 if i == 2 else 640
        phone(img, raw / lang / f"{shots[i]}.png", W / 2 + xs[i], 840 if i == 2 else 960, w)
    out.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out, "PNG", optimize=True)


if __name__ == "__main__":
    raw, dst = Path(sys.argv[1]), Path(sys.argv[2])
    for lang in TITLE:
        header(raw, lang, dst / lang / "header_3840x1646.png")
        search(raw, lang, dst / lang / "arama_3840x2560.png")
        print("ok", lang)
