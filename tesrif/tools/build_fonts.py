#!/usr/bin/env python3
"""Yazı tipleri (SIL OFL): google/fonts'tan indirir, Latin + Türkçe'ye indirger; uygulamaya TTF, web'e WOFF2 yazar. Türkçe harfi eksik yazı tipinde durur."""
import io, os, urllib.request
from fontTools import subset
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))); B = "https://raw.githubusercontent.com/google/fonts/main/ofl/"
F = {  # ad: (dosya, kalınlık ya da None)
    "vibes": ("greatvibes/GreatVibes-Regular.ttf", None), "cormorant": ("cormorantgaramond/CormorantGaramond%5Bwght%5D.ttf", 600),
    "marcellus": ("marcellus/Marcellus-Regular.ttf", None), "yeseva": ("yesevaone/YesevaOne-Regular.ttf", None),
    "baloo": ("baloo2/Baloo2%5Bwght%5D.ttf", 600), "figtree": ("figtree/Figtree%5Bwght%5D.ttf", 400), "figtree_semibold": ("figtree/Figtree%5Bwght%5D.ttf", 600)}
U = list(range(0x20, 0x250)) + [0x2013, 0x2014, 0x2018, 0x2019, 0x201C, 0x201D, 0x2022, 0x2026, 0x20BA, 0x20AC, 0x2212]
app, web = os.path.join(ROOT, "shared/src/commonMain/composeResources/font"), os.path.join(ROOT, "web/public/fonts")
os.makedirs(app, exist_ok=True); os.makedirs(web, exist_ok=True)
for name, (path, w) in F.items():
    f = TTFont(io.BytesIO(urllib.request.urlopen(B + path, timeout=30).read()))
    if w: f = instancer.instantiateVariableFont(f, {"wght": w})
    miss = [c for c in "çğıöşüÇĞİÖŞÜâîû" if ord(c) not in f.getBestCmap()]
    if miss: raise SystemExit(f"{name}: eksik harf {miss}")
    o = subset.Options(); o.layout_features = ["*"]; o.name_IDs = ["*"]; s = subset.Subsetter(o); s.populate(unicodes=U); s.subset(f)
    f.save(f"{app}/{name}.ttf"); f.flavor = "woff2"; f.save(f"{web}/{name}.woff2"); print(name, os.path.getsize(f"{app}/{name}.ttf") // 1024, os.path.getsize(f"{web}/{name}.woff2") // 1024, "KB")
