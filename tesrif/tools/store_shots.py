#!/usr/bin/env python3
"""ShotsTest çıktısından mağaza görselleri: iosApp/magaza/{tr,en-US} (1320x2868) ve store/play/{tr,en} (1320x2640). Kullanım: store_shots.py <klasör>"""
import os, sys
from PIL import Image, ImageDraw, ImageFont

SRC = sys.argv[1]; ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."); FONT = os.path.join(ROOT, "shared/src/commonMain/composeResources/font/yeseva.ttf")
NAR, BLUSH, TEAL, INK = "#A30F33", "#FBE6EA", "#0D6F75", "#2A0F17"
SET = [  # görüntü, zemin, yazı, başlıklar
    ("04-davetiye", NAR, "white", "Davetiyen\ntelefonunda hazır", "Your invitation,\nmade on your phone"),
    ("06-tasarimlar", BLUSH, INK, "42 tasarım,\n20 davet türü", "42 designs for\n20 celebrations"),
    ("12-davetliler", TEAL, "white", "Kim geliyor?\nTek listede gör", "Who’s coming?\nSee it in one list"),
    ("14-gonder", NAR, "white", "WhatsApp’tan\ntek dokunuşla", "One tap to\nWhatsApp"),
    ("15-yapilacaklar", BLUSH, INK, "Hiçbir hazırlık\nunutulmasın", "Never miss\na to-do"),
    ("17-masalar", TEAL, "white", "Masa düzenini\nsen kur", "Plan who\nsits where"),
]


def rounded(im, r):
    m = Image.new("L", (im.width * 2, im.height * 2), 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, m.width - 1, m.height - 1), r * 2, fill=255)
    return m.resize(im.size, Image.LANCZOS)


def make(name, lang, bg, ink, text, size):
    W, H = size; out = Image.new("RGB", size, bg); d = ImageDraw.Draw(out); f = ImageFont.truetype(FONT, 128)
    while max(d.textlength(l, font=f) for l in text.split("\n")) > W - 170: f = ImageFont.truetype(FONT, f.size - 4)
    d.multiline_text((W / 2, 140), text, font=f, fill=ink, anchor="ma", align="center", spacing=14); top = 560
    shot = Image.open(f"{SRC}/{name}-{lang}.png").convert("RGB"); w = 1090; shot = shot.resize((w, shot.height * w // shot.width), Image.LANCZOS); pad = 20; x = (W - w) // 2
    frame = Image.new("RGB", (w + 2 * pad, shot.height + 2 * pad), "#1D0A10")
    out.paste(frame, (x - pad, top - pad), rounded(frame, 112)); out.paste(shot, (x, top), rounded(shot, 92)); return out


for lang, loc, i in (("tr", "tr", 3), ("en", "en-US", 4)):
    for base, size in ((f"iosApp/magaza/{loc}", (1320, 2868)), (f"store/play/{lang}", (1320, 2640))):
        os.makedirs(os.path.join(ROOT, base), exist_ok=True)
        for n, row in enumerate(SET, 1): make(row[0], lang, row[1], row[2], row[i], size).save(os.path.join(ROOT, base, f"{n}.png"), optimize=True)
    g = Image.new("RGB", (1024, 500), NAR); d = ImageDraw.Draw(g); icon = Image.open(os.path.join(ROOT, "store/play-icon-512.png")).convert("RGB").crop((60, 60, 452, 452)); g.paste(icon, (590, 54))
    d.text((64, 130), "Teşrif", font=ImageFont.truetype(FONT, 140), fill="white")
    d.multiline_text((68, 310), "Davetiyeni hazırla, gönder,\nyanıtları topla" if lang == "tr" else "Create, send\nand collect replies", font=ImageFont.truetype(FONT, 38), fill="#FBE6EA", spacing=8)
    g.save(os.path.join(ROOT, f"store/play/{lang}/one-cikan-1024x500.png"), optimize=True)
