#!/usr/bin/env python3
"""Tam Sürüm ürünü (akin.ai6.tam): oluşturur, adını, 199 TL fiyatını, ülkelerini ve inceleme görselini yazar. İncelemeye GÖNDERMEZ.
Temel ülke Türkiye'dir; diğer ülkelerin fiyatını Apple 199 TL'den kendisi hesaplar."""
import hashlib, json, os, sys, urllib.request
from asc_api import API, app_record, call

V2 = API.replace("/v1", "/v2"); URUN = "akin.ai6.tam"; FIYAT = 199.0
SHOP = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "magaza"); META = json.load(open(os.path.join(SHOP, "metin.json")))
app = app_record() or sys.exit("UYGULAMA_KAYDI_YOK")


def rel(t, i): return {"data": {"type": t, "id": i}}


iap = next((i for i in call("GET", f"/apps/{app['id']}/inAppPurchasesV2?limit=50")["data"] if i["attributes"]["productId"] == URUN), None)
if not iap:
    iap = call("POST", f"{V2}/inAppPurchases", {"data": {"type": "inAppPurchases", "relationships": {"app": rel("apps", app["id"])}, "attributes": {
        "name": "Tam Surum", "productId": URUN, "inAppPurchaseType": "NON_CONSUMABLE",
        "reviewNote": "Unlocks pictures 11-100 once. Pictures > tap a locked picture > Ask a grown-up > answer the multiplication > purchase screen."}}})["data"]
    print("DURUM ürün oluşturuldu")
iid = iap["id"]

have = {l["attributes"]["locale"]: l["id"] for l in call("GET", f"{V2}/inAppPurchases/{iid}/inAppPurchaseLocalizations")["data"]}
for loc, m in META["tam"].items():
    if loc in have: call("PATCH", f"/inAppPurchaseLocalizations/{have[loc]}", {"data": {"type": "inAppPurchaseLocalizations", "id": have[loc], "attributes": m}})
    else: call("POST", "/inAppPurchaseLocalizations", {"data": {"type": "inAppPurchaseLocalizations", "attributes": dict(m, locale=loc), "relationships": {"inAppPurchaseV2": rel("inAppPurchases", iid)}}})

ts = [t["id"] for t in call("GET", "/territories?limit=200")["data"]]
if not (call("GET", f"{V2}/inAppPurchases/{iid}/inAppPurchaseAvailability", soft=True) or {}).get("data"):
    call("POST", "/inAppPurchaseAvailabilities", {"data": {"type": "inAppPurchaseAvailabilities", "attributes": {"availableInNewTerritories": True}, "relationships": {
        "inAppPurchase": rel("inAppPurchases", iid), "availableTerritories": {"data": [{"type": "territories", "id": t} for t in ts if t != "CHN"]}}}})

points, url = [], f"{V2}/inAppPurchases/{iid}/pricePoints?filter[territory]=TUR&limit=200"
while url: r = call("GET", url); points += r["data"]; url = r["links"].get("next")
point = min(points, key=lambda p: abs(float(p["attributes"]["customerPrice"]) - FIYAT)); tl = float(point["attributes"]["customerPrice"])
print("DURUM en yakın fiyat:", tl, "TL, size kalan:", point["attributes"].get("proceeds"))
if abs(tl - FIYAT) >= 1: sys.exit("199 TL fiyat noktası yok")
now = call("GET", f"{V2}/inAppPurchases/{iid}/iapPriceSchedule?include=manualPrices,baseTerritory", soft=True) or {}
cur = [call("GET", f"/inAppPurchasePriceSchedules/{now['data']['id']}/manualPrices?include=inAppPurchasePricePoint&limit=50")] if now.get("data") else []
if not any(x["id"] == point["id"] for c in cur for x in c.get("included", [])):
    call("POST", "/inAppPurchasePriceSchedules", {"data": {"type": "inAppPurchasePriceSchedules", "relationships": {"inAppPurchase": rel("inAppPurchases", iid),
        "baseTerritory": rel("territories", "TUR"), "manualPrices": {"data": [{"type": "inAppPurchasePrices", "id": "${p}"}]}}},
        "included": [{"type": "inAppPurchasePrices", "id": "${p}", "attributes": {"startDate": None}, "relationships": {
            "inAppPurchaseV2": rel("inAppPurchases", iid), "inAppPurchasePricePoint": rel("inAppPurchasePricePoints", point["id"])}}]})
    print("DURUM fiyat yazıldı")
eq = call("GET", f"/inAppPurchasePricePoints/{point['id']}/equalizations?include=territory&limit=200", soft=True) or {"data": []}
print("DURUM diğer ülkeler:", {p["relationships"]["territory"]["data"]["id"]: p["attributes"]["customerPrice"] for p in eq["data"]
      if p["relationships"]["territory"]["data"]["id"] in ("USA", "DEU", "GBR", "AZE", "NLD", "FRA")})

f = os.path.join(SHOP, "tam-inceleme.jpg"); data = open(f, "rb").read(); md5 = hashlib.md5(data).hexdigest()
old = (call("GET", f"{V2}/inAppPurchases/{iid}/appStoreReviewScreenshot", soft=True) or {}).get("data")
if not old or old["attributes"].get("sourceFileChecksum") != md5:
    if old: call("DELETE", f"/inAppPurchaseAppStoreReviewScreenshots/{old['id']}")
    r = call("POST", "/inAppPurchaseAppStoreReviewScreenshots", {"data": {"type": "inAppPurchaseAppStoreReviewScreenshots",
        "attributes": {"fileName": "tam.jpg", "fileSize": len(data)}, "relationships": {"inAppPurchaseV2": rel("inAppPurchases", iid)}}})["data"]
    for op in r["attributes"]["uploadOperations"]:
        urllib.request.urlopen(urllib.request.Request(op["url"], method=op["method"], data=data[op["offset"]:op["offset"] + op["length"]],
                               headers={h["name"]: h["value"] for h in op.get("requestHeaders", [])})).read()
    call("PATCH", f"/inAppPurchaseAppStoreReviewScreenshots/{r['id']}", {"data": {"type": "inAppPurchaseAppStoreReviewScreenshots", "id": r["id"],
        "attributes": {"uploaded": True, "sourceFileChecksum": md5}}})
print("DURUM ürün:", call("GET", f"{V2}/inAppPurchases/{iid}")["data"]["attributes"]["state"], "| İncelemeye GÖNDERİLMEDİ")
