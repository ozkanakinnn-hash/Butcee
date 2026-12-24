#!/usr/bin/env python3
"""Tam Sürüm ürünü (akin.ai6.tam): oluşturur, adını, 199 TL fiyatını, ülkelerini ve inceleme görselini yazar. İncelemeye GÖNDERMEZ.
Türkiye 199 TL sabit; diğer ülkeleri Apple 3,99 dolardan hesaplar."""
import hashlib, json, os, sys, time, urllib.request
from asc_api import API, app_record, call

V2 = API.replace("/v1", "/v2"); URUN = "akin.ai6.tam"; FIYATLAR = {"USA": 3.99, "TUR": 199.0}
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

def nokta(ulke, fiyat):
    points, url = [], f"{V2}/inAppPurchases/{iid}/pricePoints?filter[territory]={ulke}&limit=200"
    while url: r = call("GET", url); points += r["data"]; url = r["links"].get("next")
    p = min(points, key=lambda p: abs(float(p["attributes"]["customerPrice"]) - fiyat))
    if abs(float(p["attributes"]["customerPrice"]) - fiyat) > .005: sys.exit(f"{ulke} {fiyat} fiyat noktası yok")
    print("DURUM fiyat", ulke, p["attributes"]["customerPrice"], "size kalan:", p["attributes"].get("proceeds")); return p["id"]


want = {u: nokta(u, f) for u, f in FIYATLAR.items()}
now = (call("GET", f"{V2}/inAppPurchases/{iid}/iapPriceSchedule", soft=True) or {}).get("data")
cur = {x["id"] for x in call("GET", f"/inAppPurchasePriceSchedules/{now['id']}/manualPrices?include=inAppPurchasePricePoint&limit=50").get("included", [])} if now else set()
if cur != set(want.values()):
    call("POST", "/inAppPurchasePriceSchedules", {"data": {"type": "inAppPurchasePriceSchedules", "relationships": {"inAppPurchase": rel("inAppPurchases", iid),
        "baseTerritory": rel("territories", "USA"), "manualPrices": {"data": [{"type": "inAppPurchasePrices", "id": "${%s}" % u} for u in want]}}},
        "included": [{"type": "inAppPurchasePrices", "id": "${%s}" % u, "attributes": {"startDate": None}, "relationships": {
            "inAppPurchaseV2": rel("inAppPurchases", iid), "inAppPurchasePricePoint": rel("inAppPurchasePricePoints", i)}} for u, i in want.items()]})
    now = call("GET", f"{V2}/inAppPurchases/{iid}/iapPriceSchedule")["data"]; print("DURUM fiyat yazıldı")
for tur in ("manualPrices", "automaticPrices"):
    r = call("GET", f"/inAppPurchasePriceSchedules/{now['id']}/{tur}?include=inAppPurchasePricePoint,territory&limit=200")
    fp = {x["id"]: x["attributes"]["customerPrice"] for x in r.get("included", []) if x["type"] == "inAppPurchasePricePoints"}
    print("DURUM", tur, {x["relationships"]["territory"]["data"]["id"]: fp.get(x["relationships"]["inAppPurchasePricePoint"]["data"]["id"]) for x in r["data"]
          if x["relationships"]["territory"]["data"]["id"] in ("TUR", "USA", "DEU", "GBR", "AZE", "NLD", "FRA")})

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
for _ in range(10):
    sh = (call("GET", f"{V2}/inAppPurchases/{iid}/appStoreReviewScreenshot", soft=True) or {}).get("data")
    st = ((sh or {}).get("attributes", {}).get("assetDeliveryState") or {}).get("state")
    if st in ("COMPLETE", "FAILED"): break
    time.sleep(5)
if st != "COMPLETE": print("HATA", json.dumps(((sh or {}).get("attributes", {}).get("assetDeliveryState") or {})))
print("DURUM inceleme görseli:", st, "| diller:", sorted(l["attributes"]["locale"] for l in call("GET", f"{V2}/inAppPurchases/{iid}/inAppPurchaseLocalizations")["data"]))
print("DURUM ürün:", call("GET", f"{V2}/inAppPurchases/{iid}")["data"]["attributes"]["state"], "| İncelemeye GÖNDERİLMEDİ")
