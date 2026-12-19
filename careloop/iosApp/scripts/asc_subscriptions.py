#!/usr/bin/env python3
"""CareLoop Plus: App Store Connect abonelik grubu, 2 otomatik yenilenen ürün, 10 dil, fiyatlar
(ABD fiyatından tüm ülkelere eşdeğer, Türkiye elle), 1 hafta ücretsiz deneme, satış ülkeleri (Çin hariç)
ve inceleme ekran görüntüsü. Tekrar çalıştırılabilir: var olanı atlar.

Ortam: ASC_KEY_ID, ASC_ISSUER_ID, KEY_PATH, BUNDLE_ID, SUBS (json), REVIEW_SHOT (png), SUBMIT_SUBS (1 ise incelemeye ekler)
"""
import hashlib, json, os, sys, urllib.request
sys.path.insert(0, os.path.dirname(__file__))
from asc_store_setup import call, patch  # noqa: E402


def all_pages(path):
    out, url = [], path
    while url:
        r = call("GET", url)
        out += r.get("data", [])
        url = (r.get("links") or {}).get("next")
    return out


def find_point(sub_id, territory, price):
    """Bir ülkede verilen fiyata eşit (yoksa en yakın) fiyat noktası."""
    pts = all_pages(f"/subscriptions/{sub_id}/pricePoints?filter[territory]={territory}&limit=200")
    if not pts:
        sys.exit(f"{territory} fiyat noktası yok")
    want = float(price)
    best = min(pts, key=lambda p: abs(float(p["attributes"]["customerPrice"]) - want))
    print(f"  {territory}: {best['attributes']['customerPrice']} (istenen {price})")
    return best


def main():
    cfg = json.load(open(os.environ["SUBS"]))
    app = call("GET", f"/apps?filter[bundleId]={os.environ['BUNDLE_ID']}")["data"][0]
    app_id = app["id"]
    territories = [t["id"] for t in all_pages("/territories?limit=200")]
    excluded = set(cfg["excludeTerritories"])

    groups = call("GET", f"/apps/{app_id}/subscriptionGroups?limit=50")["data"]
    group = next((g for g in groups if g["attributes"]["referenceName"] == cfg["groupReference"]), None)
    if not group:
        group = call("POST", "/subscriptionGroups", {"data": {"type": "subscriptionGroups",
                     "attributes": {"referenceName": cfg["groupReference"]},
                     "relationships": {"app": {"data": {"type": "apps", "id": app_id}}}}})["data"]
        print("Grup oluşturuldu")
    gid = group["id"]

    have = {l["attributes"]["locale"] for l in call("GET", f"/subscriptionGroups/{gid}/subscriptionGroupLocalizations?limit=50")["data"]}
    for loc, v in cfg["locales"].items():
        if loc not in have:
            call("POST", "/subscriptionGroupLocalizations", {"data": {"type": "subscriptionGroupLocalizations",
                 "attributes": {"locale": loc, "name": v["group"]},
                 "relationships": {"subscriptionGroup": {"data": {"type": "subscriptionGroups", "id": gid}}}}}, ok_fail=True)

    for l in call("GET", f"/subscriptionGroups/{gid}/subscriptionGroupLocalizations?limit=50")["data"]:
        print("grup dili:", l["attributes"].get("locale"), l["attributes"].get("state"))
    subs = {s["attributes"]["productId"]: s for s in call("GET", f"/subscriptionGroups/{gid}/subscriptions?limit=50")["data"]}
    shot = os.environ.get("REVIEW_SHOT")
    for p in cfg["products"]:
        key = "yearly" if p["period"] == "ONE_YEAR" else "monthly"
        s = subs.get(p["productId"])
        if not s:
            s = call("POST", "/subscriptions", {"data": {"type": "subscriptions",
                     "attributes": {"name": p["reference"], "productId": p["productId"], "subscriptionPeriod": p["period"],
                                    "familySharable": False, "reviewNote": cfg["reviewNote"]},
                     "relationships": {"group": {"data": {"type": "subscriptionGroups", "id": gid}}}}})["data"]
            print("Ürün oluşturuldu:", p["productId"])
        else:
            patch("subscriptions", s["id"], {"reviewNote": cfg["reviewNote"]})
        sid = s["id"]

        have = {l["attributes"]["locale"]: l for l in call("GET", f"/subscriptions/{sid}/subscriptionLocalizations?limit=50")["data"]}
        for loc, v in cfg["locales"].items():
            name, desc = v[key]
            if loc in have:
                patch("subscriptionLocalizations", have[loc]["id"], {"name": name, "description": desc})
            else:
                call("POST", "/subscriptionLocalizations", {"data": {"type": "subscriptionLocalizations",
                     "attributes": {"locale": loc, "name": name, "description": desc},
                     "relationships": {"subscription": {"data": {"type": "subscriptions", "id": sid}}}}}, ok_fail=True)

        # Satış ülkeleri
        avail = [t for t in territories if t not in excluded]
        call("POST", "/subscriptionAvailabilities", {"data": {"type": "subscriptionAvailabilities",
             "attributes": {"availableInNewTerritories": True},
             "relationships": {"subscription": {"data": {"type": "subscriptions", "id": sid}},
                               "availableTerritories": {"data": [{"type": "territories", "id": t} for t in avail]}}}}, ok_fail=True)

        # Fiyatlar
        priced = {x["relationships"]["territory"]["data"]["id"]
                  for x in all_pages(f"/subscriptions/{sid}/prices?include=territory&limit=200")
                  if (x.get("relationships") or {}).get("territory", {}).get("data")}
        print(f"{p['productId']}: fiyatı olan ülke {len(priced)}")
        usa = find_point(sid, "USA", p["usd"])
        points = {"USA": usa["id"]}
        for e in all_pages(f"/subscriptionPricePoints/{usa['id']}/equalizations?include=territory&limit=200"):
            t = (e.get("relationships") or {}).get("territory", {}).get("data", {}).get("id")
            if t:
                points[t] = e["id"]
        points["TUR"] = find_point(sid, "TUR", p["try"])["id"]
        n = 0
        for t, pp in points.items():
            if t in priced:  # Apple satışa kapalı ülkede de fiyat ister
                continue
            r = call("POST", "/subscriptionPrices", {"data": {"type": "subscriptionPrices",
                     "attributes": {"preserveCurrentPrice": False},
                     "relationships": {"subscription": {"data": {"type": "subscriptions", "id": sid}},
                                       "subscriptionPricePoint": {"data": {"type": "subscriptionPricePoints", "id": pp}},
                                       "territory": {"data": {"type": "territories", "id": t}}}}}, ok_fail=True)
            n += 1 if r is not None else 0
        print(f"  yeni fiyat: {n}")

        # 1 hafta ücretsiz deneme (ülke başına)
        offered = {x["relationships"]["territory"]["data"]["id"]
                   for x in all_pages(f"/subscriptions/{sid}/introductoryOffers?include=territory&limit=200")
                   if (x.get("relationships") or {}).get("territory", {}).get("data")}
        n = 0
        for t in avail:
            if t in offered:
                continue
            r = call("POST", "/subscriptionIntroductoryOffers", {"data": {"type": "subscriptionIntroductoryOffers",
                     "attributes": {"duration": cfg["trial"]["duration"], "offerMode": "FREE_TRIAL", "numberOfPeriods": cfg["trial"]["periods"]},
                     "relationships": {"subscription": {"data": {"type": "subscriptions", "id": sid}},
                                       "territory": {"data": {"type": "territories", "id": t}}}}}, ok_fail=True)
            n += 1 if r is not None else 0
        print(f"  yeni deneme teklifi: {n}")

        # İnceleme ekran görüntüsü
        cur = call("GET", f"/subscriptions/{sid}/appStoreReviewScreenshot", ok_fail=True)
        cur_ok = bool(cur and cur.get("data") and ((cur["data"]["attributes"].get("assetDeliveryState") or {}).get("state") == "COMPLETE"))
        if cur and cur.get("data"):
            print("  görsel durumu:", json.dumps(cur["data"]["attributes"].get("assetDeliveryState")))
        if shot and os.path.exists(shot) and not cur_ok:
            if cur and cur.get("data"):
                call("DELETE", f"/subscriptionAppStoreReviewScreenshots/{cur['data']['id']}", ok_fail=True)
            data = open(shot, "rb").read()
            res = call("POST", "/subscriptionAppStoreReviewScreenshots", {"data": {"type": "subscriptionAppStoreReviewScreenshots",
                       "attributes": {"fileName": os.path.basename(shot), "fileSize": len(data)},
                       "relationships": {"subscription": {"data": {"type": "subscriptions", "id": sid}}}}})["data"]
            for op in res["attributes"]["uploadOperations"]:
                chunk = data[op["offset"]:op["offset"] + op["length"]]
                rq = urllib.request.Request(op["url"], method=op["method"], data=chunk,
                                            headers={h["name"]: h["value"] for h in op.get("requestHeaders", [])})
                urllib.request.urlopen(rq).read()
            patch("subscriptionAppStoreReviewScreenshots", res["id"], {"uploaded": True, "sourceFileChecksum": hashlib.md5(data).hexdigest()})
            print("  inceleme görseli yüklendi")

        for l in call("GET", f"/subscriptions/{sid}/subscriptionLocalizations?limit=50")["data"]:
            print("  dil:", l["attributes"].get("locale"), l["attributes"].get("state"))
        av = call("GET", f"/subscriptions/{sid}/subscriptionAvailability", ok_fail=True)
        print("  satış:", bool(av and av.get("data")))
        print("  özellikler:", json.dumps(call("GET", f"/subscriptions/{sid}")["data"]["attributes"], ensure_ascii=False)[:600])
        st = call("GET", f"/subscriptions/{sid}")["data"]["attributes"].get("state")
        print(f"  durum: {st}")
        if os.environ.get("SUBMIT_SUBS") == "1" and st == "READY_TO_SUBMIT":
            call("POST", "/subscriptionSubmissions", {"data": {"type": "subscriptionSubmissions",
                 "relationships": {"subscription": {"data": {"type": "subscriptions", "id": sid}}}}}, ok_fail=True)
            print("  incelemeye eklendi")


if __name__ == "__main__":
    main()
