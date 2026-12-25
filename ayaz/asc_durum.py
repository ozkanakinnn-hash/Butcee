#!/usr/bin/env python3
"""Salt okunur durum. Günlük herkese açıktır: iletişim bilgisi yazdırılmaz."""
from asc_api import BUNDLE, app_record, call

ids = [b["attributes"]["identifier"] for b in call("GET", "/bundleIds?limit=200")["data"]]
print("DURUM kimlik", BUNDLE, "kayıtlı" if BUNDLE in ids else "KAYITLI DEĞİL")
print("DURUM akin.ai kimlikleri:", sorted(i for i in ids if i.startswith("akin")))
app = app_record()
if not app:
    print("DURUM uygulama kaydı YOK")
    raise SystemExit
print("DURUM uygulama:", app["attributes"]["name"], app["attributes"]["primaryLocale"])
for v in call("GET", f"/apps/{app['id']}/appStoreVersions?filter[platform]=IOS&limit=5")["data"]:
    print("DURUM sürüm", v["attributes"]["versionString"], v["attributes"]["appStoreState"])
    b = call("GET", f"/appStoreVersions/{v['id']}/build", soft=True)
    print("  bağlı yapı:", (b or {}).get("data") and b["data"]["attributes"]["version"])
    for l in call("GET", f"/appStoreVersions/{v['id']}/appStoreVersionLocalizations")["data"]:
        for s in call("GET", f"/appStoreVersionLocalizations/{l['id']}/appScreenshotSets")["data"]:
            shots = call("GET", f"/appScreenshotSets/{s['id']}/appScreenshots")["data"]
            print("  ", l["attributes"]["locale"], s["attributes"]["screenshotDisplayType"],
                  [(x["attributes"].get("assetDeliveryState") or {}).get("state") for x in shots])
for b in call("GET", f"/builds?filter[app]={app['id']}&sort=-uploadedDate&limit=5")["data"]:
    print("DURUM yapı", b["attributes"]["version"], b["attributes"]["processingState"])
for p in call("GET", f"/apps/{app['id']}/inAppPurchasesV2?limit=20")["data"]:
    g = (call("GET", f"https://api.appstoreconnect.apple.com/v2/inAppPurchases/{p['id']}/appStoreReviewScreenshot", soft=True) or {}).get("data")
    print("DURUM ürün", p["attributes"]["productId"], p["attributes"]["state"], "inceleme görüntüsü:", g and (g["attributes"].get("assetDeliveryState") or {}).get("state"))

# Gönderim öncesi denetim: her satır "tamam" olmalı (App Privacy anketi API ile okunamaz)
V2 = "https://api.appstoreconnect.apple.com/v2"; aid = app["id"]; E = []
def bak(ad, ok, not_=""):
    print("DENETİM", "tamam" if ok else "EKSİK", ad, not_)
    if not ok: E.append(ad)
v = next(v for v in call("GET", f"/apps/{aid}/appStoreVersions?filter[platform]=IOS&limit=5")["data"] if v["attributes"]["appStoreState"] != "READY_FOR_SALE")
a = v["attributes"]; bak("sürüm taslağı", a["appStoreState"] in ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED"), a["appStoreState"]); bak("telif satırı", a.get("copyright")); bak("elle yayın", a.get("releaseType") == "MANUAL", a.get("releaseType"))
b = (call("GET", f"/appStoreVersions/{v['id']}/build", soft=True) or {}).get("data"); son = call("GET", f"/builds?filter[app]={aid}&sort=-uploadedDate&limit=1")["data"]
bak("en yeni yapı bağlı", b and son and b["id"] == son[0]["id"] and b["attributes"]["processingState"] == "VALID", b and b["attributes"]["version"]); bak("şifreleme beyanı", b and b["attributes"].get("usesNonExemptEncryption") is False)
for l in call("GET", f"/appStoreVersions/{v['id']}/appStoreVersionLocalizations")["data"]:
    for k in ("description", "keywords", "supportUrl", "promotionalText"): bak(f"{l['attributes']['locale']} {k}", l["attributes"].get(k))
    for s in call("GET", f"/appStoreVersionLocalizations/{l['id']}/appScreenshotSets")["data"]:
        g = call("GET", f"/appScreenshotSets/{s['id']}/appScreenshots")["data"]; bak("ekran görüntüleri", len(g) >= 3 and all((x["attributes"].get("assetDeliveryState") or {}).get("state") == "COMPLETE" for x in g), len(g))
i = call("GET", f"/apps/{aid}/appInfos?include=primaryCategory,primarySubcategoryOne,primarySubcategoryTwo")["data"][0]
bak("kategori", (i["relationships"].get("primaryCategory") or {}).get("data"), [(i["relationships"].get(k) or {}).get("data", {}).get("id") for k in ("primaryCategory", "primarySubcategoryOne", "primarySubcategoryTwo")]); bak("yaş sınırı", i["attributes"].get("appStoreAgeRating"), i["attributes"].get("appStoreAgeRating"))
for l in call("GET", f"/appInfos/{i['id']}/appInfoLocalizations")["data"]:
    for k in ("name", "subtitle", "privacyPolicyUrl"): bak(f"{l['attributes']['locale']} {k}", l["attributes"].get(k), l["attributes"].get(k))
bak("içerik hakları", call("GET", f"/apps/{aid}")["data"]["attributes"].get("contentRightsDeclaration"))
r = (call("GET", f"/appStoreVersions/{v['id']}/appStoreReviewDetail", soft=True) or {}).get("data") or {"attributes": {}}
bak("inceleme iletişimi", all(r["attributes"].get(k) for k in ("contactFirstName", "contactLastName", "contactPhone", "contactEmail"))); bak("inceleme notu", r["attributes"].get("notes")); bak("oturum gerekmez", r["attributes"].get("demoAccountRequired") is False)
bak("uygulama fiyatı", (call("GET", f"/apps/{aid}/appPriceSchedule?include=manualPrices", soft=True) or {}).get("included")); bak("ülkeler", (call("GET", f"/apps/{aid}/appAvailabilityV2", soft=True) or {}).get("data"))
for p in call("GET", f"/apps/{aid}/inAppPurchasesV2?limit=20")["data"]: bak("satın alma ürünü", p["attributes"]["state"] in ("READY_TO_SUBMIT", "WAITING_FOR_REVIEW"), p["attributes"]["state"])
# Ücretli Uygulamalar sözleşmesi API'den okunamaz; hesapta onaylı ürün olması etkin olduğunun işaretidir
n = 0
for o in call("GET", "/apps?limit=50")["data"]:
    if o["id"] == aid: continue
    n += sum(p["attributes"]["state"] == "APPROVED" for p in call("GET", f"/apps/{o['id']}/inAppPurchasesV2?limit=50")["data"])
    for g in call("GET", f"/apps/{o['id']}/subscriptionGroups?limit=20")["data"]: n += sum(p["attributes"]["state"] == "APPROVED" for p in call("GET", f"/subscriptionGroups/{g['id']}/subscriptions?limit=50")["data"])
print("DENETİM hesaptaki öteki uygulamalarda onaylı ücretli ürün:", n)
print("DENETİM SONUÇ eksik:", E or "yok")
