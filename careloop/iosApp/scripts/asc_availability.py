#!/usr/bin/env python3
"""CareLoop: Çin hariç tüm ülkelerde (ücretsiz) satışa açar, yaş sınırı beyanındaki yeni boş alanları doldurur.
Ortam: ASC_KEY_ID, ASC_ISSUER_ID, KEY_PATH, BUNDLE_ID."""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
from asc_store_setup import call

EXCLUDE = {"CHN"}
app = call("GET", f"/apps?filter[bundleId]={os.environ['BUNDLE_ID']}")["data"][0]
aid = app["id"]

# 1) Yaş sınırı: yeni eklenen boş alanlar (konum paylaşımı, flört vb.) — CareLoop'ta yok
infos = call("GET", f"/apps/{aid}/appInfos")["data"]
for info in infos:
    decl = call("GET", f"/appInfos/{info['id']}/ageRatingDeclaration", ok_fail=True)
    if not decl or not decl.get("data"): continue
    d = decl["data"]; cur = d["attributes"]
    empty = [k for k, v in cur.items() if v is None and k not in ("kidsAgeBand", "ageRatingOverride", "ageRatingOverrideV2",
             "koreaAgeRatingOverride", "seventeenPlus", "developerAgeRatingInfoUrl", "gracRatingClassificationNumber")]
    print("appInfo", info["attributes"].get("appStoreState"), "boş yaş alanları:", empty)
    if not empty: continue
    attrs = {}
    for k in empty:
        attrs[k] = False
    r = call("PATCH", f"/ageRatingDeclarations/{d['id']}", {"data": {"type": "ageRatingDeclarations", "id": d["id"], "attributes": attrs}}, ok_fail=True)
    if r is None:  # bazı alanlar "NONE" türünde olabilir
        attrs = {k: "NONE" for k in empty}
        r = call("PATCH", f"/ageRatingDeclarations/{d['id']}", {"data": {"type": "ageRatingDeclarations", "id": d["id"], "attributes": attrs}}, ok_fail=True)
    print("Yaş alanları dolduruldu" if r else "Yaş alanları doldurulamadı", attrs)

# 2) Satış ülkeleri
terrs = []
url = "/territories?limit=200"
while url:
    j = call("GET", url); terrs += [t["id"] for t in j["data"]]
    url = j.get("links", {}).get("next")
print("Toplam bölge:", len(terrs))
av = call("GET", f"/apps/{aid}/appAvailabilityV2", ok_fail=True)
if av and av.get("data"):
    avid = av["data"]["id"]
    tas = []
    url = f"/v2/appAvailabilities/{avid}/territoryAvailabilities?limit=200&include=territory"
    while url:
        j = call("GET", url if url.startswith("http") else "https://api.appstoreconnect.apple.com" + url)
        tas += j["data"]; url = j.get("links", {}).get("next")
    changed = 0
    for ta in tas:
        tid = ta["relationships"]["territory"]["data"]["id"]
        want = tid not in EXCLUDE
        if ta["attributes"].get("available") != want:
            call("PATCH", f"/territoryAvailabilities/{ta['id']}", {"data": {"type": "territoryAvailabilities", "id": ta["id"], "attributes": {"available": want}}}, ok_fail=True)
            changed += 1
    print("Var olan kayıt güncellendi, değişen bölge:", changed)
else:
    ids = terrs
    body = {"data": {"type": "appAvailabilities", "attributes": {"availableInNewTerritories": True},
                     "relationships": {"app": {"data": {"type": "apps", "id": aid}},
                                       "territoryAvailabilities": {"data": [{"type": "territoryAvailabilities", "id": "${t-%s}" % t} for t in ids]}}},
            "included": [{"type": "territoryAvailabilities", "id": "${t-%s}" % t, "attributes": {"available": t not in EXCLUDE},
                          "relationships": {"territory": {"data": {"type": "territories", "id": t}}}} for t in ids]}
    r = call("POST", "https://api.appstoreconnect.apple.com/v2/appAvailabilities", body, ok_fail=True)
    print("Satışa açıldı:" if r else "Satışa açılamadı:", len([t for t in ids if t not in EXCLUDE]), "bölge (Çin hariç)")

# 3) Durum
ver = call("GET", f"/apps/{aid}/appStoreVersions?filter[platform]=IOS&limit=3")["data"]
for v in ver:
    print("Sürüm", v["attributes"]["versionString"], v["attributes"]["appStoreState"], "yayın:", v["attributes"].get("releaseType"))
