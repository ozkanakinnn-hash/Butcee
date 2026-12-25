#!/usr/bin/env python3
"""content/kissalar/*.txt → uygulamadaki ve internetteki kıssa havuzu (JSON).
Kullanım: python3 scripts/kissa_derle.py            → app/src/main/assets/kissalar.json
Biçim: @kimlik | Q sure:ayet,…; H kitap-bölüm,…  sonra T başlık, H merak cümlesi, metin, L ders; '--' ardından İngilizcesi.
Kimlik YAYINDAN SONRA DEĞİŞMEZ (okunma kaydı ona bağlı); yeni kıssa sona, yeni dosyaya eklenir."""
import glob, json, os, re, sys
K = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SURE = "Fâtiha Bakara Âl-i_İmrân Nisâ Mâide En'âm A'râf Enfâl Tevbe Yûnus Hûd Yûsuf Ra'd İbrâhîm Hicr Nahl İsrâ Kehf Meryem Tâhâ Enbiyâ Hac Mü'minûn Nûr Furkân Şuarâ Neml Kasas Ankebût Rûm Lokmân Secde Ahzâb Sebe' Fâtır Yâsîn Sâffât Sâd Zümer Mü'min Fussilet Şûrâ Zuhruf Duhân Câsiye Ahkâf Muhammed Fetih Hucurât Kâf Zâriyât Tûr Necm Kamer Rahmân Vâkıa Hadîd Mücâdele Haşr Mümtehine Saf Cuma Münâfikûn Tegâbün Talâk Tahrîm Mülk Kalem Hâkka Meâric Nûh Cin Müzzemmil Müddessir Kıyâme İnsân Mürselât Nebe' Nâziât Abese Tekvîr İnfitâr Mutaffifîn İnşikâk Burûc Târık A'lâ Gâşiye Fecr Beled Şems Leyl Duhâ İnşirâh Tîn Alak Kadir Beyyine Zilzâl Âdiyât Kâria Tekâsür Asr Hümeze Fîl Kureyş Mâûn Kevser Kâfirûn Nasr Tebbet İhlâs Felak Nâs".replace("_", " ").split(" ")
SURE = SURE[:2] + ["Âl-i İmrân"] + SURE[4:]
H = {"buhari-musakat": ("Buhârî, Müsâkât", "Bukhari, Musaqat"), "muslim-selam": ("Müslim, Selâm", "Muslim, Salam"), "buhari-ezan": ("Buhârî, Ezân", "Bukhari, Adhan"),
 "muslim-birr": ("Müslim, Birr", "Muslim, Birr"), "buhari-enbiya": ("Buhârî, Enbiyâ", "Bukhari, Anbiya"), "buhari-kefalet": ("Buhârî, Kefâlet", "Bukhari, Kafala"),
 "buhari-salat": ("Buhârî, Salât", "Bukhari, Salat"), "muslim-cenaiz": ("Müslim, Cenâiz", "Muslim, Jana'iz"), "muslim-tevbe": ("Müslim, Tevbe", "Muslim, Tawba"),
 "buhari-ensar": ("Buhârî, Menâkıbü'l-ensâr", "Bukhari, Manaqib al-Ansar"), "muslim-esribe": ("Müslim, Eşribe", "Muslim, Ashriba"), "buhari-ilim": ("Buhârî, İlim", "Bukhari, Ilm"),
 "buhari-ashab": ("Buhârî, Fedâilü ashâbi'n-nebî", "Bukhari, Fada'il al-Sahaba"), "muslim-ashab": ("Müslim, Fedâilü's-sahâbe", "Muslim, Fada'il al-Sahaba"), "tirmizi-tefsir": ("Tirmizî, Tefsîr", "Tirmidhi, Tafsir"),
 "buhari-buyu": ("Buhârî, Büyû'", "Bukhari, Buyu"), "muslim-rikak": ("Müslim, Rikâk", "Muslim, Riqaq"), "muslim-musakat": ("Müslim, Müsâkât", "Muslim, Musaqat"), "muslim-zuhd": ("Müslim, Zühd", "Muslim, Zuhd"),
 "muslim-akdiye": ("Müslim, Akdiye", "Muslim, Aqdiya"), "buhari-vahiy": ("Buhârî, Bed'ü'l-vahy", "Bukhari, Bad' al-Wahy"), "muslim-iman": ("Müslim, Îmân", "Muslim, Iman"),
 "buhari-bed": ("Buhârî, Bed'ü'l-halk", "Bukhari, Bad' al-Khalq"), "muslim-cihad": ("Müslim, Cihâd", "Muslim, Jihad"), "buhari-menakib": ("Buhârî, Menâkıb", "Bukhari, Manaqib")}
def kaynak(s):
    tr, en = [], []
    for p in s.split(";"):
        tur, d = p.strip().split(" ", 1)
        if tur == "Q":
            n, a = d.split(":"); a = a.replace("-", "–").replace(",", ", "); tr.append(f"{SURE[int(n)-1]} suresi, {a}"); en.append(f"Quran {n}:{a}")
        elif tur == "H":
            for k in d.split(","): tr.append(H[k.strip()][0]); en.append(H[k.strip()][1])
        else: sys.exit("bilinmeyen kaynak " + p)
    return "; ".join(tr), "; ".join(en)
def dil(blok, k):
    s = blok.strip().split("\n"); assert s[0][:2] == "T " and s[1][:2] == "H " and s[-1][:2] == "L ", s[0]
    return {"baslik": s[0][2:], "merak": s[1][2:], "metin": "\n".join(s[2:-1]).strip(), "ders": s[-1][2:], "kaynak": k}
def oku():
    out = []
    for f in sorted(glob.glob(K + "/content/kissalar/*.txt")):
        for b in re.split(r"(?m)^@", open(f, encoding="utf8").read())[1:]:
            bas, g = b.split("\n", 1); kid, src = [x.strip() for x in bas.split("|")]
            tr, en = g.split("\n--\n"); a, e = kaynak(src); out.append({"id": kid, "tr": dil(tr, a), "en": dil(en, e)})
    ids = [x["id"] for x in out]; assert len(ids) == len(set(ids)), "aynı kimlik iki kez"
    return out
if __name__ == "__main__":
    assert len(SURE) == 114, len(SURE)
    L = oku(); p = K + "/app/src/main/assets/kissalar.json"
    json.dump({"surum": 1, "kissalar": L}, open(p, "w", encoding="utf8"), ensure_ascii=False, separators=(",", ":"))
    print(len(L), "kıssa,", os.path.getsize(p) // 1024, "KB")
