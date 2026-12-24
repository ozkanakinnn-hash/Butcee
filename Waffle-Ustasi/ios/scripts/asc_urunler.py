#!/usr/bin/env python3
"""Uygulama içi satın almaları App Store Connect'te açar: MAGAZA/urunler.json (kimlik, tür, dolar fiyatı, metin) + görsel.
Tekrar çalıştırılabilir: var olan ürünü yeniden açmaz, eksiğini tamamlar. İncelemeye GÖNDERMEZ.
Ürün kimliği açıldıktan sonra değiştirilemez, silinse de yeniden kullanılamaz: önce kullanıcı onayı."""
import hashlib, json, os, sys, time, urllib.request
from asc_api import app_record, call

V2 = "https://api.appstoreconnect.apple.com/v2"
D = os.environ["MAGAZA"]
spec = json.load(open(f"{D}/urunler.json"))
app = app_record() or sys.exit("UYGULAMA_KAYDI_YOK")
aid = app["id"]


def body(kind, attributes=None, id=None, included=None, **rel):
    d = {"type": kind}
    if id: d["id"] = id
    if attributes is not None: d["attributes"] = attributes
    if rel: d["relationships"] = {k: {"data": v} for k, v in rel.items()}
    return {"data": d, **({"included": included} if included else {})}


def ref(kind, id): return {"type": kind, "id": id}


def get_all(path):
    out = []
    while path:
        r = call("GET", path)
        out += r["data"]; path = r.get("links", {}).get("next")
    return out


territories = [ref("territories", t["id"]) for t in get_all("/territories?limit=200")]
have = {p["attributes"]["productId"]: p["id"] for p in get_all(f"/apps/{aid}/inAppPurchasesV2?limit=200")}
print("DURUM uygulama", app["attributes"]["name"], "| kayıtlı ürün:", sorted(have))
problems = []
for p in spec["urunler"]:
    note = " ".join(x for x in (p.get("ek_not"), spec["not"]) if x)
    pid = have.get(p["id"])
    if not pid:
        pid = call("POST", V2 + "/inAppPurchases", body("inAppPurchases", {"name": p["ad"], "productId": p["id"],
              "inAppPurchaseType": p["tur"], "familySharable": False, "reviewNote": note}, app=ref("apps", aid)))["data"]["id"]
        print("AÇILDI", p["id"])
    me = ref("inAppPurchases", pid)
    # metinler ürünün sürümüne bağlıdır (App Store Connect API 4.4.1 ve sonrası)
    vers = [v for v in get_all(f"{V2}/inAppPurchases/{pid}/versions?limit=50") if v["attributes"]["state"] in ("PREPARE_FOR_SUBMISSION", "READY_FOR_REVIEW", "REJECTED", "DEVELOPER_REJECTED")]
    ver = vers[0] if vers else call("POST", "/inAppPurchaseVersions", body("inAppPurchaseVersions", inAppPurchase=me))["data"]
    links = call("GET", f"/inAppPurchaseVersions/{ver['id']}")["data"].get("relationships", {})
    key = next((k for k in links if "ocalization" in k), None) or sys.exit(f"SURUM_METIN_BAGI_YOK {sorted(links)}")
    old = {l["attributes"]["locale"]: l for l in get_all(links[key]["links"]["related"])}
    for loc, (name, desc) in p["metin"].items():
        want = {"name": name, "description": desc}
        if loc not in old:
            call("POST", V2 + "/inAppPurchaseLocalizations", body("inAppPurchaseLocalizations", {"locale": loc, **want}, version=ref("inAppPurchaseVersions", ver["id"])))
        elif {k: old[loc]["attributes"].get(k) for k in want} != want:
            call("PATCH", f"{V2}/inAppPurchaseLocalizations/{old[loc]['id']}", body("inAppPurchaseLocalizations", want, old[loc]["id"]))
    # ülkeler: hepsi
    if not (call("GET", f"{V2}/inAppPurchases/{pid}/inAppPurchaseAvailability", soft=True) or {}).get("data"): call("POST", "/inAppPurchaseAvailabilities", body("inAppPurchaseAvailabilities", {"availableInNewTerritories": True},
         inAppPurchase=me, availableTerritories=territories))
    # fiyat: ABD taban; Apple öbür ülkelerin fiyatını kendisi hesaplar
    now = call("GET", f"/inAppPurchasePriceSchedules/{pid}/manualPrices?include=inAppPurchasePricePoint&limit=5", soft=True) or {}
    priced = [float(i["attributes"]["customerPrice"]) for i in now.get("included", []) if i["type"] == "inAppPurchasePricePoints"] == [float(p["fiyat"])]
    point = next((x for x in get_all(f"{V2}/inAppPurchases/{pid}/pricePoints?filter[territory]=USA&limit=8000")
                  if float(x["attributes"]["customerPrice"]) == float(p["fiyat"])), None)
    if not point: sys.exit(f"FIYAT_YOK {p['id']} {p['fiyat']}")
    if not priced: call("POST", "/inAppPurchasePriceSchedules", body("inAppPurchasePriceSchedules", included=[{"type": "inAppPurchasePrices", "id": "${f}",
         "attributes": {"startDate": None}, "relationships": {"inAppPurchaseV2": {"data": me},
         "inAppPurchasePricePoint": {"data": ref("inAppPurchasePricePoints", point["id"])}}}],
         inAppPurchase=me, baseTerritory=ref("territories", "USA"), manualPrices=[ref("inAppPurchasePrices", "${f}")]))
    # inceleme görseli
    data = open(f"{D}/{spec['gorsel']}", "rb").read(); md5 = hashlib.md5(data).hexdigest()
    shot = (call("GET", f"{V2}/inAppPurchases/{pid}/appStoreReviewScreenshot", soft=True) or {}).get("data")
    if shot and shot["attributes"].get("sourceFileChecksum") != md5:
        call("DELETE", f"/inAppPurchaseAppStoreReviewScreenshots/{shot['id']}"); shot = None
    if not shot:
        shot = call("POST", "/inAppPurchaseAppStoreReviewScreenshots", body("inAppPurchaseAppStoreReviewScreenshots",
                    {"fileName": spec["gorsel"], "fileSize": len(data)}, inAppPurchaseV2=me))["data"]
        for op in shot["attributes"]["uploadOperations"]:
            urllib.request.urlopen(urllib.request.Request(op["url"], method=op["method"], data=data[op["offset"]:op["offset"] + op["length"]],
                                   headers={h["name"]: h["value"] for h in op.get("requestHeaders", [])})).read()
        call("PATCH", f"/inAppPurchaseAppStoreReviewScreenshots/{shot['id']}",
             body("inAppPurchaseAppStoreReviewScreenshots", {"uploaded": True, "sourceFileChecksum": md5}, shot["id"]))
    have[p["id"]] = pid
time.sleep(20)
for p in spec["urunler"]: # Apple'dan geri oku
    pid = have[p["id"]]
    a = call("GET", f"{V2}/inAppPurchases/{pid}")["data"]["attributes"]
    pr = call("GET", f"/inAppPurchasePriceSchedules/{pid}/manualPrices?include=inAppPurchasePricePoint,territory&limit=5")
    usd = [i["attributes"]["customerPrice"] for i in pr.get("included", []) if i["type"] == "inAppPurchasePricePoints"]
    tr = call("GET", f"/inAppPurchasePriceSchedules/{pid}/automaticPrices?include=inAppPurchasePricePoint&filter[territory]=TUR&limit=5", soft=True) or {}
    tl = [i["attributes"]["customerPrice"] for i in tr.get("included", []) if i["type"] == "inAppPurchasePricePoints"]
    print("DURUM ürün", a["productId"], a["inAppPurchaseType"], a["state"], "| USD", usd, "| TRY", tl)
    if a["state"] != "READY_TO_SUBMIT" or [float(x) for x in usd] != [float(p["fiyat"])]: problems.append(p["id"])
print("DURUM eksikler:", problems or "yok", "| İncelemeye GÖNDERİLMEDİ")
sys.exit(1 if problems else 0)
