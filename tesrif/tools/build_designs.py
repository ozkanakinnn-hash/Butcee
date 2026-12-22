#!/usr/bin/env python3
"""Davetiye tasarımları: telifsiz fotoğraf ve botanik baskılardan yazısız zeminler (1080x1920 webp) + designs.json.
Kaynaklar catalog/sources.json içinde (Commons'taki Pixabay/Unsplash CC0 ve kamu malı eserler); tools/fetch_sources.py indirir.
Kullanım: python3 tools/build_designs.py [--onizleme KLASOR] [id ...]"""
import json, os, shutil, subprocess, sys, tempfile
from PIL import Image, ImageChops, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.environ.get("DESIGN_SRC", os.path.join(ROOT, "catalog/src"))
W, H = 1080, 1920


def paper(c): return f"background-color:{c};background-image:url(doku.png);background-blend-mode:multiply"
def img(n, pos="50% 50%", size="cover", extra=""): return f"background-image:url({n}.jpg);background-size:{size};background-position:{pos};background-repeat:no-repeat;{extra}"
def box(style, body=""): return f'<div style="position:absolute;{style}">{body}</div>'


def tam(n, pos="50% 50%", scrim="", size="cover", extra="", bg="#000"):
    return box(f"inset:0;background-color:{bg};" + img(n, pos, size, extra)) + (box(f"inset:0;background:{scrim}") if scrim else "")


SLOT = [150 / W, 120 / H, 780 / W, 900 / H]   # kullanıcının kendi fotoğrafının oturduğu kemer


def kemer(n, pos, pc, line, size="cover", h=900, extra=""):
    """Kemerli pencere: üstte fotoğraf, altta kâğıt. n boşsa pencereye kullanıcının fotoğrafı gelir."""
    return box("inset:0;" + paper(pc)) + box(f"left:150px;top:120px;width:780px;height:{h}px;border-radius:390px 390px 0 0;{img(n, pos, size, extra) if n else 'background:#8882'}") \
        + box(f"left:122px;top:92px;width:836px;height:{h+56}px;box-sizing:border-box;border-radius:418px 418px 0 0;border:2.5px solid {line}")


def kart(n, pos, pc, line, size="cover", scrim="", r="0", inset=(90, 230, 90, 230), extra=""):
    """Fotoğrafın üstünde gölgeli kâğıt kart."""
    l, t, rr, b = inset
    return tam(n, pos, scrim, size, extra) + box(f"left:{l}px;top:{t}px;right:{rr}px;bottom:{b}px;border-radius:{r};box-shadow:0 30px 80px #0007,0 4px 14px #0004;" + paper(pc)) \
        + box(f"left:{l+30}px;top:{t+30}px;right:{rr+30}px;bottom:{b+30}px;border-radius:{r};border:2.5px solid {line}") + box(f"left:{l+42}px;top:{t+42}px;right:{rr+42}px;bottom:{b+42}px;border-radius:{r};border:1px solid {line}")


def bot(n, x, y, w, rot=0, flip=False, o=1):
    """Botanik baskı: zemini beyazlatılmış resim, kâğıda çarpılarak basılır."""
    return f'<img src="{n}.jpg" style="position:absolute;left:{x}px;top:{y}px;width:{w}px;opacity:{o};mix-blend-mode:multiply;transform:rotate({rot}deg){" scaleX(-1)" if flip else ""}">'


def cerceve(c, m=50, r="0", w=2.5): return box(f"inset:{m}px;border:{w}px solid {c};border-radius:{r}") + box(f"inset:{m+12}px;border:1px solid {c};border-radius:{r}")


ALT = "linear-gradient(180deg,#0000 38%,{0}cc 66%,{0} 100%)"; UST = "linear-gradient(0deg,#0000 38%,{0}cc 66%,{0} 100%)"
# id: tr, en, türler, zemin kompozisyonu, yazı, ikincil, düğme, sayfa zemini, yazı tipi, metin kutusu (x,y,w,h oran)
HEPSI = "dugun nisan soz nikah kina sunnet mevlit iftar bebek cinsiyet disbugdayi dogumgunu cocuk mezuniyet yildonumu veda acilis kurumsal asker diger"
D = [
    ("foto-krem", "Kendi Fotoğrafın", "Your Photo", HEPSI, lambda: kemer("", "", "#fbf6ef", "#b98f63"), "#4a3328", "#95704a", "#8a5f3c", "#fbf6ef", "cormorant", (.1, .56, .8, .39)),
    ("foto-nar", "Kendi Fotoğrafın, Nar", "Your Photo, Pomegranate", HEPSI, lambda: kemer("", "", "#7a0f29", "#e6b980"), "#fff3ea", "#f1c79a", "#f1c79a", "#7a0f29", "vibes", (.1, .56, .8, .39)),
    ("foto-gece", "Kendi Fotoğrafın, Gece", "Your Photo, Midnight", HEPSI, lambda: kemer("", "", "#14284a", "#d8b56a"), "#ffffff", "#e6cb8d", "#d8b56a", "#14284a", "marcellus", (.1, .56, .8, .39)),
    ("sakayik", "Şakayık", "Peony", "dugun nisan soz nikah yildonumu diger", lambda: tam("sakayik", "0% 40%", "linear-gradient(180deg,#0000 30%,#dfe9ec99 46%,#e9f0f2e6 62%,#eef3f4 100%)", "auto 1920px"), "#23414b", "#4f6d77", "#2f5d6b", "#e9f0f2", "vibes", (.1, .47, .8, .47)),
    ("kemer-gul", "Kemerli Gül", "Rose Arch", "dugun nisan soz nikah yildonumu", lambda: kemer("buket", "42% 50%", "#fbf6ef", "#b98f63"), "#4a3328", "#95704a", "#8a5f3c", "#fbf6ef", "vibes", (.1, .56, .8, .39)),
    ("bahce", "Bahçe Düğünü", "Garden Wedding", "dugun nikah nisan yildonumu", lambda: tam("salincak", "88% 50%", "linear-gradient(180deg,#0c1a0ecc 0%,#0c1a0e99 40%,#0c1a0e22 62%,#0c1a0e66 100%)"), "#ffffff", "#e9e2c4", "#f3ecd2", "#16240f", "cormorant", (.1, .09, .8, .5)),
    ("ampul", "Bahçe Işıkları", "Garden Lights", "dugun yildonumu dogumgunu veda diger", lambda: tam("ampul", "9% 0%", "linear-gradient(180deg,#0b170d55 0%,#0b170d22 34%,#0b170de6 56%,#0b170d 66%)", "auto 1240px", bg="#0b170d"), "#fffaf0", "#ffd894", "#ffd894", "#0b170d", "cormorant", (.1, .52, .8, .43)),
    ("mercan", "Mercan Şakayık", "Coral Peony", "dugun nisan kina soz yildonumu", lambda: tam("mercan", "40% 0%", "linear-gradient(180deg,#0000 34%,#0a1a14cc 58%,#0a1a14 74%)", "auto 1330px", bg="#0a1a14"), "#fff4ec", "#ffc3b0", "#ffc3b0", "#0a1a14", "vibes", (.1, .52, .8, .43)),
    ("gece-cicek", "Gece Çiçekleri", "Night Blooms", "dugun nisan soz yildonumu veda", lambda: tam("koyucicek", "60% 0%", "linear-gradient(180deg,#0000 32%,#08111ae6 54%,#08111a 66%)", "auto 1250px", bg="#08111a"), "#f8efe6", "#e2b49a", "#e2b49a", "#08111a", "cormorant", (.1, .5, .8, .45)),
    ("bordo", "Bordo Buket", "Burgundy Bouquet", "nisan soz kina dugun", lambda: tam("bordo", "78% 0%", "linear-gradient(180deg,#0000 36%,#7b1c3acc 54%,#741a37 66%)", "auto 1240px", bg="#741a37"), "#fff3f1", "#ffc9cf", "#ffd9dc", "#741a37", "vibes", (.1, .52, .8, .43)),
    ("nar", "Nar Baskısı", "Pomegranate Print", "dugun nisan soz nikah kina diger", lambda: box("inset:0;" + paper("#fdf8f0")) + bot("b_nar", 275, 100, 530) + cerceve("#a30f33"), "#5a0f22", "#a05a4a", "#a30f33", "#fdf8f0", "vibes", (.12, .515, .76, .415)),
    ("zeytin", "Zeytin Dalı", "Olive Branch", "nikah dugun soz nisan diger yildonumu", lambda: box("inset:0;" + paper("#f8f7ef")) + bot("b_zeytin", 250, -330, 700, 118) + bot("b_zeytin", 130, 1330, 700, -62), "#2f3a2a", "#6c7a5c", "#4d6145", "#f8f7ef", "cormorant", (.13, .29, .74, .44)),
    ("katmer", "Katmer Gül", "Cabbage Rose", "nisan soz dugun nikah yildonumu", lambda: box("inset:0;" + paper("#fdf5f1")) + bot("b_gul", 230, 30, 640) + cerceve("#c98a86", 50, "500px 500px 0 0"), "#5a2f33", "#a9696a", "#a9555c", "#fdf5f1", "vibes", (.13, .5, .74, .42)),
    ("karanfil", "Karanfil", "Carnation", "nisan soz kina mevlit diger dugun", lambda: box("inset:0;" + paper("#fbf6ea")) + bot("b_karanfil", 200, 20, 680) + cerceve("#8c2f3c"), "#4b1721", "#97543f", "#8c2f3c", "#fbf6ea", "cormorant", (.12, .5, .76, .42)),
    ("sari-gul", "Sarı Gül", "Yellow Rose", "nikah yildonumu diger mezuniyet acilis", lambda: box("inset:0;" + paper("#f6f8f2")) + bot("b_sarigul", 210, 20, 660) + cerceve("#6d8a72"), "#26412f", "#6d7f4f", "#3d6249", "#f6f8f2", "cormorant", (.12, .5, .76, .42)),
    ("lale", "Beyaz Lale", "White Tulip", "nikah nisan soz mevlit yildonumu diger", lambda: kemer("beyazlale", "50% 50%", "#f6f5f0", "#8a9a78"), "#33402c", "#71805f", "#566a48", "#f6f5f0", "cormorant", (.1, .56, .8, .39)),
    ("pembe-gul", "Gül Bahçesi", "Rose Garden", "nisan soz dugun dogumgunu yildonumu", lambda: tam("pembegul", "50% 100%", "linear-gradient(180deg,#fff6eccc 0%,#fff6ecb3 44%,#fff6ec00 68%)"), "#5c2b33", "#9a5a55", "#a9475a", "#fdf0e4", "vibes", (.1, .08, .8, .5)),
    ("erik", "Bahar Dalı", "Spring Blossom", "nisan soz dugun bebek dogumgunu", lambda: kart("erik", "50% 40%", "#fffaf8", "#d9a0a8"), "#5a2c3a", "#b0697a", "#b8536b", "#fffaf8", "vibes", (.17, .18, .66, .64)),
    ("lavanta", "Lavanta", "Lavender", "nisan soz dogumgunu veda yildonumu diger", lambda: tam("lavanta", "60% 0%", "linear-gradient(180deg,#0000 30%,#241a3acc 52%,#241a3a 66%)", "auto 1280px", bg="#241a3a"), "#faf5ff", "#d9c2f2", "#dcc7f5", "#241a3a", "cormorant", (.1, .51, .8, .44)),
    ("ahsap", "Ahşap ve Yaprak", "Wood and Leaves", "dugun nikah mezuniyet diger acilis", lambda: tam("ahsap", "50% 0%", "linear-gradient(180deg,#0000 24%,#fff3e366 40%,#fff3e3b3 100%)", "auto 1920px"), "#3f2a1c", "#7a5337", "#5d6b3c", "#e9c9a4", "cormorant", (.1, .4, .8, .5)),
    ("salon", "Salon", "Ballroom", "dugun nisan kurumsal yildonumu", lambda: kemer("salon", "50% 40%", "#faf6f0", "#c09a68"), "#43301f", "#977245", "#86612f", "#faf6f0", "cormorant", (.1, .56, .8, .39)),
    ("alyans", "Alyans", "Rings", "nikah soz nisan dugun", lambda: tam("alyans", "100% 0%", "", "auto 1250px", bg="#e6e6e8", extra="") + box("left:0;right:0;top:1000px;height:920px;background:linear-gradient(180deg,#e9e9ea00,#e9e9ea 27%)"), "#2b2b30", "#77706a", "#3c3a40", "#e9e9ea", "cormorant", (.1, .45, .8, .48)),
    ("kina", "Kına Gecesi", "Henna Night", "kina", lambda: tam("fener", "28% 0%", "linear-gradient(180deg,#3a060f33 0%,#3a060f55 34%,#3f0812e6 56%,#3f0812 70%)", "auto 1230px", bg="#3f0812"), "#ffeccb", "#f0c27a", "#e9b765", "#3f0812", "vibes", (.1, .5, .8, .45)),
    ("kina-el", "Kınalı Eller", "Henna Hands", "kina", lambda: kemer("kina", "50% 32%", "#5e0d1f", "#e2b15d"), "#ffeccb", "#eec27a", "#e9b765", "#5e0d1f", "vibes", (.1, .56, .8, .39)),
    ("kirmizi-gul", "Kırmızı Gül", "Red Rose", "kina soz nisan yildonumu dugun", lambda: tam("kirmizigul", "50% 0%", "linear-gradient(180deg,#0000 40%,#12060acc 56%,#12060a 66%)", "auto 1240px", bg="#12060a"), "#fff0ee", "#e6a3a3", "#e8b0ae", "#12060a", "vibes", (.1, .52, .8, .43)),
    ("fener", "Fenerler", "Lanterns", "mevlit iftar kina veda diger", lambda: tam("mumfener", "55% 0%", "linear-gradient(180deg,#0000 36%,#0d0a08e6 56%,#0d0a08 66%)", "auto 1230px", bg="#0d0a08"), "#fff3df", "#f2c88b", "#f2c88b", "#0d0a08", "cormorant", (.1, .51, .8, .44)),
    ("zambak", "Ak Zambak", "White Lily", "mevlit nikah mezuniyet sunnet diger", lambda: tam("zambak", "88% 0%", "linear-gradient(180deg,#0000 40%,#15306399 58%,#122a58 74%)", "auto 1300px", bg="#122a58"), "#ffffff", "#bcd3f5", "#dbe7fb", "#122a58", "cormorant", (.1, .5, .8, .45)),
    ("sunnet", "Gökyüzü", "Open Sky", "sunnet cocuk dogumgunu", lambda: tam("balon", "38% 0%", "linear-gradient(180deg,#0000 44%,#33507ecc 62%,#2d4874 76%)", "auto 1330px", bg="#2d4874"), "#ffffff", "#ffe08a", "#ffd766", "#2d4874", "yeseva", (.1, .54, .8, .41)),
    ("seher", "Seher Vakti", "Balloon Dawn", "sunnet nisan yildonumu mezuniyet veda diger", lambda: tam("balonlar_bagan", "55% 0%", "linear-gradient(180deg,#0000 45%,#f4e3c899 62%,#f2dfc2 78%)", "auto 1500px", bg="#f2dfc2"), "#3d3a4e", "#8b5a4a", "#9b4a4f", "#f2dfc2", "yeseva", (.1, .5, .8, .42)),
    ("puantiye", "Puantiyeli Balon", "Polka Balloons", "dogumgunu cocuk cinsiyet", lambda: tam("puantiye", "50% 0%", "linear-gradient(180deg,#0000 38%,#fff6f0cc 56%,#fff6f0 72%)", "auto 1560px", bg="#fff6f0"), "#33324f", "#6c6a94", "#ec6a3f", "#fff6f0", "baloo", (.1, .47, .8, .48)),
    ("bebek", "Minik Ayaklar", "Tiny Feet", "bebek cinsiyet mevlit disbugdayi", lambda: kemer("bebekayak", "55% 60%", "#eff6fa", "#8db4c8"), "#2a4656", "#5f8599", "#3e7390", "#eff6fa", "baloo", (.1, .56, .8, .39)),
    ("patik", "İlk Ayakkabı", "First Shoes", "bebek cinsiyet disbugdayi", lambda: kemer("patik", "56% 50%", "#f7f8ee", "#97a86a"), "#3a4524", "#74834b", "#5f7336", "#f7f8ee", "baloo", (.1, .56, .8, .39)),
    ("basak", "Başak", "Wheat", "disbugdayi iftar mevlit diger", lambda: tam("basak", "40% 0%", "linear-gradient(180deg,#0000 40%,#2a1c0ce6 60%,#2a1c0c 72%)", "auto 1260px", bg="#2a1c0c"), "#fff2d6", "#e8bf78", "#ebc27c", "#2a1c0c", "cormorant", (.1, .52, .8, .43)),
    ("mum", "Doğum Günü Mumları", "Birthday Candles", "dogumgunu cocuk", lambda: tam("maytap", "52% 0%", "linear-gradient(180deg,#0000 36%,#140d06e6 56%,#140d06 68%)", "auto 1230px", bg="#140d06"), "#fff3dc", "#ffc56b", "#ffc56b", "#140d06", "yeseva", (.1, .52, .8, .43)),
    ("bokeh", "Şehir Işıkları", "City Lights", "veda dogumgunu yildonumu kurumsal mezuniyet", lambda: tam("bokeh", "50% 0%", "linear-gradient(180deg,#0000 30%,#070a12d9 52%,#070a12 68%)", "auto 1300px", bg="#070a12"), "#ffffff", "#f3d9a4", "#f3d9a4", "#070a12", "cormorant", (.1, .47, .8, .48)),
    ("disko", "Disko", "Disco", "veda dogumgunu", lambda: tam("disko", "50% 0%", "", "auto 1180px", bg="#1b0a2e") + box("inset:0;background:linear-gradient(160deg,#ff4fb0,#7a35ff 60%);mix-blend-mode:multiply") + box("inset:0;background:linear-gradient(180deg,#0000 36%,#1b0a2ee6 57%,#1b0a2e 64%)"), "#ffffff", "#ffb7e4", "#ff9bd8", "#1b0a2e", "yeseva", (.1, .5, .8, .45)),
    ("kadeh", "Kadeh", "Toast", "yildonumu kurumsal veda", lambda: tam("kadeh", "68% 0%", "linear-gradient(180deg,#0000 42%,#0a0805e6 60%,#0a0805 70%)", "auto 1240px", bg="#0a0805"), "#fff8e6", "#e3c886", "#e3c886", "#0a0805", "cormorant", (.1, .54, .8, .41)),
    ("kep", "Mezuniyet", "Graduation", "mezuniyet", lambda: tam("kep", "50% 0%", "linear-gradient(180deg,#0000 50%,#16303f 68%)", "auto 1330px", bg="#16303f"), "#ffffff", "#c6dbe6", "#e8f1f5", "#16303f", "yeseva", (.1, .57, .8, .38)),
    ("manolya", "Manolya", "Magnolia", "nisan soz dugun nikah bebek", lambda: kart("manolya", "60% 50%", "#fbf8fc", "#a68bb8"), "#3f2f52", "#85689c", "#7a5596", "#fbf8fc", "cormorant", (.17, .18, .66, .64)),
    ("papatya", "Kır Papatyası", "Wild Daisy", "nisan dogumgunu nikah diger veda", lambda: tam("papatya", "62% 0%", "linear-gradient(180deg,#0000 40%,#1a2a24cc 58%,#17251f 72%)", "auto 1300px", bg="#17251f"), "#f7fbf4", "#cfe0c0", "#dcebcf", "#17251f", "cormorant", (.1, .56, .8, .39)),
    ("cizgi", "Lacivert Çizgi", "Navy Line", "kurumsal acilis mezuniyet asker sunnet diger", lambda: box("inset:0;" + paper("#14284a")) + cerceve("#d8b56a", 56) + box("left:440px;right:440px;top:250px;height:2px;background:#d8b56a") + box("left:440px;right:440px;bottom:250px;height:2px;background:#d8b56a"), "#ffffff", "#e6cb8d", "#d8b56a", "#14284a", "marcellus", (.13, .16, .74, .68)),
    ("sade", "Sade Kâğıt", "Plain Paper", "nikah soz mevlit asker kurumsal diger acilis", lambda: box("inset:0;" + paper("#fbf8f2")) + cerceve("#2b2420", 60), "#2b2420", "#7b6b60", "#2b2420", "#fbf8f2", "marcellus", (.13, .14, .74, .72)),
]


def lum(h):
    v = [int(h[i:i + 2], 16) / 255 for i in (1, 3, 5)]; v = [x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4 for x in v]
    return .2126 * v[0] + .7152 * v[1] + .0722 * v[2]


def flatten(im, cut=.86):
    """Eski kâğıt zeminini beyaza çeker, baskı altındaki yazıyı keser: resim / bulanık zemin."""
    im = im.convert("RGB"); im = im.resize((1100, round(im.height * 1100 / im.width)), Image.LANCZOS); w, h = im.size
    m = 0 if cut == 1 else round(w * .045); im = im.crop((m, m, w - m, round(h * cut)))
    k, mf, gb = (16, 51, 9) if cut == 1 else (8, 41, 14)   # nar gibi büyük dolu şekilde zemin daha geniş aranır
    bg = im.resize((im.width // k, im.height // k)).filter(ImageFilter.MaxFilter(mf)).filter(ImageFilter.GaussianBlur(gb)).resize(im.size, Image.BICUBIC)
    out = Image.merge("RGB", [ImageChops.divide(a, b) if hasattr(ImageChops, "divide") else _div(a, b) for a, b in zip(im.split(), bg.split())])
    if cut == 1:   # nar: alt kenardaki numara çizimlerini sil
        x0, x1, y0 = round(out.width * .0), round(out.width * .235), round(out.height * .955); out.paste((255, 255, 255), (x0, y0, x1, out.height))
    return out.point([min(255, max(0, round((v - 18) * 255 / (226 - 18)))) for v in range(256)] * 3)


def _div(a, b):
    import numpy as np
    return Image.fromarray(np.clip(np.asarray(a, float) * 255 / np.maximum(np.asarray(b, float), 1), 0, 255).astype("uint8"))


CUT = {"b_nar": 1, "b_zeytin": .885, "b_gul": .815, "b_karanfil": .815, "b_sarigul": .815}
FONTS = dict(vibes="GreatVibes-Regular", cormorant="CormorantGaramond", marcellus="Marcellus-Regular", yeseva="YesevaOne-Regular", baloo="Baloo2")


def main():
    a = sys.argv[1:]; prev = None
    if "--onizleme" in a: k = a.index("--onizleme"); prev = a[k + 1]; del a[k:k + 2]; os.makedirs(prev, exist_ok=True)
    out = os.path.join(ROOT, "shared/src/commonMain/composeResources/files"); web = os.path.join(ROOT, "web/public"); tmp = tempfile.mkdtemp()
    for f in os.listdir(SRC):
        im = Image.open(os.path.join(SRC, f))
        if f.startswith("b_"): im = flatten(im, CUT.get(f[:-4], .82))
        elif im.height > 2000: im = im.resize((round(im.width * 2000 / im.height), 2000), Image.LANCZOS)
        im.convert("RGB").save(f"{tmp}/{f}", quality=93)
    import numpy as np   # pamuklu kâğıt dokusu
    r = np.random.default_rng(3); n = Image.fromarray(r.integers(0, 256, (1920, 1080), "uint8")); a1 = np.asarray(n.filter(ImageFilter.GaussianBlur(1.2)), float); a2 = np.asarray(n.filter(ImageFilter.GaussianBlur(9)), float)
    Image.fromarray(np.clip(251 + (a1 - a1.mean()) * .14 + (a2 - a2.mean()) * .3, 0, 255).astype("uint8")).save(f"{tmp}/doku.png")
    items, jobs = [], []
    for i, tr, en, ty, fn, ink, sub, btn, bg, font, b in D:
        items.append(dict(id=i, tr=tr, en=en, types=ty.split(), ink=ink, sub=sub, btn=btn, btnInk="#ffffff" if lum(btn) < .3 else "#23141a", bg=bg, font=font, box=list(b), slot=SLOT if i.startswith("foto-") else None))
        if not a or i in a:
            open(f"{tmp}/{i}.html", "w").write(f'<style>body{{margin:0}}</style><div style="position:relative;width:{W}px;height:{H}px;overflow:hidden">{fn()}</div>'); jobs.append(i)
    open(f"{tmp}/r.js", "w").write("const {chromium}=require('playwright');(async()=>{const b=await chromium.launch();const J=%s;await Promise.all([0,1,2].map(async k=>{const p=await b.newPage({viewport:{width:%d,height:%d}});for(let i=k;i<J.length;i+=3){await p.goto('file://'+__dirname+'/'+J[i]+'.html');await p.screenshot({path:__dirname+'/'+J[i]+'.png'})}}));await b.close()})()" % (json.dumps(jobs), W, H))
    subprocess.run(["node", f"{tmp}/r.js"], check=True)
    dst = prev or f"{out}/art"; os.makedirs(dst, exist_ok=True)
    for i in jobs: Image.open(f"{tmp}/{i}.png").convert("RGB").save(f"{dst}/{i}.webp", quality=80, method=6)
    if prev: json.dump(items, open(f"{prev}/designs.json", "w"), ensure_ascii=False)
    else:
        keep = {d["id"] + ".webp" for d in items}
        for f in os.listdir(dst):
            if f not in keep: os.remove(f"{dst}/{f}")
        shutil.rmtree(f"{web}/art", ignore_errors=True); shutil.copytree(dst, f"{web}/art")
        for q in (out, web): open(f"{q}/designs.json", "w").write(json.dumps(items, ensure_ascii=False, separators=(",", ":")))
    shutil.rmtree(tmp); print(len(jobs), "tasarım,", sum(os.path.getsize(f"{dst}/{i}.webp") for i in jobs) // 1024, "KB")


if __name__ == "__main__": main()
