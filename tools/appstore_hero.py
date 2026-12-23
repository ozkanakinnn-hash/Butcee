#!/usr/bin/env python3
"""App Store açılış (header) görseli: ikon, ad, slogan, özellikler ve üç ekran (1320×2868).

Kullanım: python3 tools/appstore_hero.py docs/appstore/raw docs/appstore/hero
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter

sys.path.insert(0, str(Path(__file__).parent))
from appstore_frames import W, H, background, font  # noqa: E402

ICON = Path("ios/RamazanRehberi/Assets.xcassets/AppIcon.appiconset/icon.png")

TEXT = {
    "tr": {
        "name": "Ezan & Vakit",
        "tag": "Namaz takibi ve Ramazan Rehberi",
        "feats": ["Namaz takibi ve otomatik kaza", "30 günlük Ramazan takvimi", "41 iftar tarifi ve menü",
                  "Diyanet ilçe vakitleri"],
        "badge": "Hesap yok · Kayıtlar telefonunda",
    },
    "en": {
        "name": "Ezan & Vakit",
        "tag": "Prayer tracker and Ramadan Guide",
        "feats": ["Prayer tracking and qada log", "30-day Ramadan calendar", "41 iftar recipes and menus",
                  "Official Diyanet prayer times"],
        "badge": "No account · Data stays on your phone",
    },
}


def rounded(img, r):
    m = Image.new("L", img.size, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, img.width - 1, img.height - 1], r, fill=255)
    return m


def phone(canvas, shot, x, y, w, angle):
    s = Image.open(shot).convert("RGB")
    s = s.resize((w, round(s.height * w / s.width)), Image.LANCZOS)
    r = int(w * 0.078)
    layer = Image.new("RGBA", (s.width + 12, s.height + 12), (0, 0, 0, 0))
    ImageDraw.Draw(layer).rounded_rectangle([0, 0, layer.width - 1, layer.height - 1], r + 6, fill=(27, 87, 146, 255))
    sm = s.convert("RGBA")
    sm.putalpha(rounded(s, r))
    layer.alpha_composite(sm, (6, 6))
    layer = layer.rotate(angle, resample=Image.BICUBIC, expand=True)
    shadow = Image.new("RGBA", layer.size, (0, 0, 0, 0))
    shadow.putalpha(layer.getchannel("A").point(lambda a: int(a * 0.6)))
    shadow = shadow.filter(ImageFilter.GaussianBlur(30))
    canvas.alpha_composite(Image.new("RGBA", shadow.size, (2, 8, 20, 0)), (0, 0))
    blk = Image.new("RGBA", shadow.size, (2, 8, 20, 255))
    blk.putalpha(shadow.getchannel("A"))
    canvas.alpha_composite(blk, (int(x - layer.width / 2), int(y + 24)))
    canvas.alpha_composite(layer, (int(x - layer.width / 2), int(y)))


def hero(raw: Path, lang: str, out: Path):
    t = TEXT[lang]
    img = background().convert("RGBA")
    d = ImageDraw.Draw(img)

    # İkon
    ic = Image.open(ICON).convert("RGB").resize((300, 300), Image.LANCZOS)
    glow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(glow).ellipse([W / 2 - 260, 130, W / 2 + 260, 650], fill=120)
    glow = glow.filter(ImageFilter.GaussianBlur(90))
    img = Image.composite(Image.new("RGBA", (W, H), (40, 150, 255, 255)), img, glow)
    img.paste(ic, ((W - 300) // 2, 230), rounded(ic, 68))
    d = ImageDraw.Draw(img)

    d.text((W / 2, 600), t["name"], font=font("Inter Display:style=Bold", 128), fill=(244, 248, 255), anchor="ma")
    d.text((W / 2, 760), t["tag"], font=font("Inter:style=Medium", 54), fill=(85, 200, 255), anchor="ma")

    # Özellik hapları (2×2)
    ff = font("Inter:style=SemiBold", 38)
    y0, cw, ch, gap = 880, 560, 96, 24
    for i, f in enumerate(t["feats"]):
        cx = W / 2 - cw - gap / 2 if i % 2 == 0 else W / 2 + gap / 2
        cy = y0 + (i // 2) * (ch + gap)
        d.rounded_rectangle([cx, cy, cx + cw, cy + ch], 48, fill=(14, 40, 78), outline=(40, 110, 180), width=3)
        d.ellipse([cx + 30, cy + ch / 2 - 9, cx + 48, cy + ch / 2 + 9], fill=(85, 200, 255))
        d.text((cx + 68, cy + ch / 2), f, font=ff, fill=(232, 240, 252), anchor="lm")

    # Üç ekran yelpaze gibi
    shots = [raw / lang / "03_ramazan_takvim.png", raw / lang / "01_ana_sayfa.png", raw / lang / "05_tarif.png"]
    phone(img, shots[0], W / 2 - 380, 1420, 560, 8)
    phone(img, shots[2], W / 2 + 380, 1420, 560, -8)
    phone(img, shots[1], W / 2, 1300, 640, 0)

    # Alt rozet
    d = ImageDraw.Draw(img)
    fb = font("Inter:style=SemiBold", 40)
    tw = d.textlength(t["badge"], font=fb)
    bx, by = (W - tw) / 2 - 44, H - 190
    d.rounded_rectangle([bx, by, bx + tw + 88, by + 92], 46, fill=(8, 26, 54), outline=(85, 200, 255), width=3)
    d.text((W / 2, by + 46), t["badge"], font=fb, fill=(232, 240, 252), anchor="mm")

    out.parent.mkdir(parents=True, exist_ok=True)
    img.convert("RGB").save(out, "PNG", optimize=True)


if __name__ == "__main__":
    raw, dst = Path(sys.argv[1]), Path(sys.argv[2])
    for lang in TEXT:
        hero(raw, lang, dst / lang / "00_baslik.png")
        print("ok:", lang)
