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
for i in call("GET", f"/apps/{app['id']}/inAppPurchasesV2?limit=50")["data"]:
    print("DURUM ürün", i["attributes"]["productId"], i["attributes"]["state"])
for s in call("GET", f"/reviewSubmissions?filter[app]={app['id']}&filter[platform]=IOS&limit=5")["data"]:
    items = call("GET", f"/reviewSubmissions/{s['id']}/items?include=appStoreVersion,inAppPurchaseVersion&limit=50")["data"]
    print("DURUM gönderim", s["attributes"]["state"], [(k, x["attributes"]["state"]) for x in items for k in ("appStoreVersion", "inAppPurchaseVersion") if (x["relationships"].get(k) or {}).get("data")])
