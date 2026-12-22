#!/usr/bin/env python3
"""Ham oyun ekranlarına başlık ekler: appstore_cerceve.py <ham klasör> <çıktı klasörü>  → 2868×1320 (6,9 inç yatay)."""
import os, sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

W, H, BAND = 2868, 1320, 210
TEXT = {
    "tr": ["Siparişi hazırla, sabrı bitmeden servis et", "Yoğun saatlerde ustalığını göster", "Küçük tezgâhını büyük dükkâna dönüştür",
           "Yeni makineler ve malzemeler aç", "Günlük görevler ve ödüller seni bekliyor", "Kendi waffle dükkânını yönet"],
    "en-US": ["Make the order before patience runs out", "Show your skill at rush hour", "Turn a small counter into a big shop",
              "Unlock new machines and ingredients", "Daily tasks and rewards await", "Run your own waffle shop"],
}
FILES = ["1-servis", "2-yogun", "3-buyuk-dukkan", "4-gelistirmeler", "5-oduller", "6-ana-menu"]
FONT = os.environ.get("FONT", "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf")


def frame(src, title):
    im = Image.new("RGB", (W, H)); d = ImageDraw.Draw(im)
    for y in range(H):
        t = y / H; d.line([(0, y), (W, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip((140, 62, 30), (62, 28, 16))))
    h = H - BAND - 40; w = round(W * h / H); x = (W - w) // 2; y = BAND
    shot = Image.open(src).convert("RGB").resize((w, h), Image.LANCZOS)
    m = Image.new("L", (w * 2, h * 2)); ImageDraw.Draw(m).rounded_rectangle((0, 0, w * 2 - 1, h * 2 - 1), 88, fill=255); m = m.resize((w, h), Image.LANCZOS)
    sh = Image.new("L", (W, H)); sh.paste(m, (x, y + 14)); sh = sh.filter(ImageFilter.GaussianBlur(26)).point(lambda v: v * 0.6)
    im.paste((20, 8, 4), (0, 0), sh)
    ImageDraw.Draw(im).rounded_rectangle((x - 9, y - 9, x + w + 8, y + h + 8), 52, fill=(243, 200, 118))
    im.paste(shot, (x, y), m)
    fs = 104; f = ImageFont.truetype(FONT, fs)
    while f.getlength(title) > W - 300: fs -= 2; f = ImageFont.truetype(FONT, fs)
    ImageDraw.Draw(im).text((W // 2, BAND // 2 - 2), title, font=f, fill=(255, 244, 215), anchor="mm", stroke_width=5, stroke_fill=(52, 22, 12))
    return im


raw, out = sys.argv[1:]
for loc, titles in TEXT.items():
    os.makedirs(f"{out}/{loc}", exist_ok=True)
    for i, (n, t) in enumerate(zip(FILES, titles), 1):
        frame(f"{raw}/{loc[:2]}-{n}.png", t).save(f"{out}/{loc}/{i}.png", optimize=True)
