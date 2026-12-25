#!/usr/bin/env python3
"""Tek satın alma ürünü (akin.ai8.tam) + uygulamanın ücretsiz fiyatı ve ülkeleri. Taslak olarak yazar, incelemeye GÖNDERMEZ."""
import hashlib, json, os, sys, urllib.request
from asc_api import app_record, call

V2 = "https://api.appstoreconnect.apple.com/v2"; SHOP = os.environ["SHOP"]; U = json.load(open(os.path.join(SHOP, "metin.json")))["urun"]
app = app_record()
if not app or not app["attributes"]["name"].startswith("Ayaz"): sys.exit("DURDU: Ayaz kaydı bulunamadı")
aid = app["id"]; rel = lambda t, i: {"data": {"type": t, "id": i}}

def ulkeler(): return [t["id"] for t in call("GET", "/territories?limit=200")["data"] if t["id"] != "CHN"]

# 1) Uygulamanın kendisi ücretsiz; Çin anakarası hariç bütün ülkeler (oyunlarda orada ayrı ruhsat istenir)
if not (call("GET", f"/apps/{aid}/appPriceSchedule?include=manualPrices", soft=True) or {}).get("included"):
    pt = call("GET", f"/apps/{aid}/appPricePoints?filter[territory]=USA&limit=200")["data"]
    free = next(p["id"] for p in pt if float(p["attributes"]["customerPrice"]) == 0)
    call("POST", "/appPriceSchedules", {"data": {"type": "appPriceSchedules", "relationships": {"app": rel("apps", aid), "baseTerritory": rel("territories", "USA"),
         "manualPrices": {"data": [{"type": "appPrices", "id": "${p}"}]}}},
         "included": [{"type": "appPrices", "id": "${p}", "attributes": {"startDate": None}, "relationships": {"appPricePoint": rel("appPricePoints", free)}}]})
print("DURUM uygulama fiyatı: ücretsiz")
if not (call("GET", f"/apps/{aid}/appAvailabilityV2", soft=True) or {}).get("data"):
    ts = [t["id"] for t in call("GET", "/territories?limit=200")["data"]]
    call("POST", V2 + "/appAvailabilities", {"data": {"type": "appAvailabilities", "attributes": {"availableInNewTerritories": True}, "relationships": {"app": rel("apps", aid),
         "territoryAvailabilities": {"data": [{"type": "territoryAvailabilities", "id": "${%s}" % t} for t in ts]}}},
         "included": [{"type": "territoryAvailabilities", "id": "${%s}" % t, "attributes": {"available": t != "CHN"}, "relationships": {"territory": rel("territories", t)}} for t in ts]})
print("DURUM ülkeler tamam")

# 2) Ürün
P = next((p for p in call("GET", f"/apps/{aid}/inAppPurchasesV2?limit=50")["data"] if p["attributes"]["productId"] == U["kimlik"]), None)
if not P:
    P = call("POST", V2 + "/inAppPurchases", {"data": {"type": "inAppPurchases", "attributes": {"name": U["ad"], "productId": U["kimlik"], "inAppPurchaseType": "NON_CONSUMABLE",
             "reviewNote": U["not"], "familySharable": False}, "relationships": {"app": rel("apps", aid)}}})["data"]
pid = P["id"]
if not call("GET", f"{V2}/inAppPurchases/{pid}/inAppPurchaseLocalizations")["data"]:
    call("POST", "/inAppPurchaseLocalizations", {"data": {"type": "inAppPurchaseLocalizations", "attributes": {"locale": "tr", "name": U["gorunen"], "description": U["aciklama"]},
         "relationships": {"inAppPurchaseV2": rel("inAppPurchases", pid)}}})
if not (call("GET", f"{V2}/inAppPurchases/{pid}/inAppPurchaseAvailability", soft=True) or {}).get("data"):
    call("POST", "/inAppPurchaseAvailabilities", {"data": {"type": "inAppPurchaseAvailabilities", "attributes": {"availableInNewTerritories": True},
         "relationships": {"inAppPurchase": rel("inAppPurchases", pid), "availableTerritories": {"data": [{"type": "territories", "id": t} for t in ulkeler()]}}}})
# Fiyat: taban ABD doları; "ozel" ülkeler kendi fiyatını alır, kalanını Apple tabandan hesaplar
ISTENEN = {"USA": U["usd"], **U.get("ozel", {})}

def basamak(ulke, fiyat):
    n = f"{V2}/inAppPurchases/{pid}/pricePoints?filter[territory]={ulke}&limit=200"
    F = []
    while n:
        r = call("GET", n)
        for p in r["data"]:
            if float(p["attributes"]["customerPrice"]) == float(fiyat): return p["id"]
            F.append(float(p["attributes"]["customerPrice"]))
        n = r.get("links", {}).get("next")
    sys.exit(f"DURDU: {ulke} için {fiyat} basamağı yok; en yakınlar: {sorted(sorted(F, key=lambda x: abs(x - float(fiyat)))[:6])}")

def elle():
    r = call("GET", f"{V2}/inAppPurchases/{pid}/iapPriceSchedule", soft=True) or {}
    if not r.get("data"): return {}
    r = call("GET", f"/inAppPurchasePriceSchedules/{r['data']['id']}/manualPrices?include=inAppPurchasePricePoint,territory&limit=50", soft=True) or {}
    pp = {x["id"]: x["attributes"]["customerPrice"] for x in r.get("included", []) if x["type"] == "inAppPurchasePricePoints"}
    return {x["relationships"]["territory"]["data"]["id"]: pp[x["relationships"]["inAppPurchasePricePoint"]["data"]["id"]] for x in r.get("data", []) if not x["attributes"].get("endDate")}

if {k: float(v) for k, v in elle().items()} != {k: float(v) for k, v in ISTENEN.items()}:
    B = {k: basamak(k, v) for k, v in ISTENEN.items()}
    call("POST", "/inAppPurchasePriceSchedules", {"data": {"type": "inAppPurchasePriceSchedules", "relationships": {"inAppPurchase": rel("inAppPurchases", pid),
         "baseTerritory": rel("territories", "USA"), "manualPrices": {"data": [{"type": "inAppPurchasePrices", "id": "${%s}" % k} for k in B]}}},
         "included": [{"type": "inAppPurchasePrices", "id": "${%s}" % k, "attributes": {"startDate": None}, "relationships": {
             "inAppPurchaseV2": rel("inAppPurchases", pid), "inAppPurchasePricePoint": rel("inAppPurchasePricePoints", b)}} for k, b in B.items()]})
# inceleme görüntüsü (kilit ekranı)
f = os.path.join(SHOP, "kilit.jpg"); veri = open(f, "rb").read()
ozet = hashlib.md5(veri).hexdigest(); eski = (call("GET", f"{V2}/inAppPurchases/{pid}/appStoreReviewScreenshot", soft=True) or {}).get("data")
if eski and eski["attributes"].get("sourceFileChecksum") != ozet: call("DELETE", f"/inAppPurchaseAppStoreReviewScreenshots/{eski['id']}"); eski = None
if P["attributes"].get("reviewNote") != U["not"]: call("PATCH", f"{V2}/inAppPurchases/{pid}", {"data": {"type": "inAppPurchases", "id": pid, "attributes": {"reviewNote": U["not"]}}})
if not eski:
    r = call("POST", "/inAppPurchaseAppStoreReviewScreenshots", {"data": {"type": "inAppPurchaseAppStoreReviewScreenshots", "attributes": {"fileName": "kilit.jpg", "fileSize": len(veri)},
             "relationships": {"inAppPurchaseV2": rel("inAppPurchases", pid)}}})["data"]
    for op in r["attributes"]["uploadOperations"]:
        urllib.request.urlopen(urllib.request.Request(op["url"], method=op["method"], data=veri[op["offset"]:op["offset"] + op["length"]], headers={h["name"]: h["value"] for h in op.get("requestHeaders", [])})).read()
    call("PATCH", f"/inAppPurchaseAppStoreReviewScreenshots/{r['id']}", {"data": {"type": "inAppPurchaseAppStoreReviewScreenshots", "id": r["id"], "attributes": {"uploaded": True, "sourceFileChecksum": ozet}}})
print("DURUM ürün:", U["kimlik"], call("GET", f"{V2}/inAppPurchases/{pid}")["data"]["attributes"]["state"])
def hepsi():
    """Bütün ülkelerin geçerli fiyatı: {ülke: (fiyat, para, kalan)}"""
    s, o = call("GET", f"{V2}/inAppPurchases/{pid}/iapPriceSchedule")["data"]["id"], {}
    for q in ("automaticPrices", "manualPrices"):
        n = f"/inAppPurchasePriceSchedules/{s}/{q}?include=inAppPurchasePricePoint,territory&limit=200"
        while n:
            r = call("GET", n); inc = {(x["type"], x["id"]): x["attributes"] for x in r.get("included", [])}
            for x in r["data"]:
                if x["attributes"].get("endDate"): continue
                t = x["relationships"]["territory"]["data"]["id"]; a = inc["inAppPurchasePricePoints", x["relationships"]["inAppPurchasePricePoint"]["data"]["id"]]
                o[t] = (float(a["customerPrice"]), inc["territories", t]["currency"], a["proceeds"])
            n = r.get("links", {}).get("next")
    return o

H = hepsi()
for t in ("TUR", "USA", "DEU", "FRA", "GBR"): print("DURUM fiyat", t, *H.get(t, ("yok",)))
avro = {t: v[0] for t, v in H.items() if v[1] == "EUR"}
print("DURUM avro ülkeleri:", len(avro), "farklı olanlar:", {t: f for t, f in avro.items() if f != float(U["avro"])} or "yok", "| toplam ülke", len(H))
