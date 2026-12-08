#!/usr/bin/env python3
"""App Store Connect: Plus abonelik fiyatlarını ayarlar.
Her abonelik için: ABD fiyatı taban alınır, Apple'ın eşdeğer fiyatları (equalizations) tüm ülkelere yazılır,
sonra Türkiye fiyatı ayrıca ayarlanır. Ortam: ASC_KEY_ID, ASC_ISSUER_ID, KEY_PATH, APP_ID, GROUP_ID.
"""
import os

os.environ.setdefault("VERSION", "1.0.1")
src = open(os.path.join(os.path.dirname(__file__), "asc_prepare_submission.py")).read().split("# 1) Grup görünen adı")[0]
exec(src)

# abonelik Apple kimliği → (ABD fiyatı, Türkiye fiyatı)
TARGET = {"6844099777": ("4.99", "149.99"),     # Plus Aylık
          "6844096994": ("29.99", "1299.99")}   # Plus Yıllık


def pages(url):
    while url:
        r = call("GET", url)
        yield r
        nxt = r.get("links", {}).get("next")
        url = nxt.replace(API, "") if nxt else None


def price_point(sub, terr, price):
    for r in pages(f"/v1/subscriptions/{sub}/pricePoints?filter[territory]={terr}&limit=200"):
        for p in r["data"]:
            if p["attributes"]["customerPrice"] == price:
                return p["id"]
    raise SystemExit(f"{sub} {terr} {price} fiyat noktası yok")


def current_prices(sub):
    out = {}
    for r in pages(f"/v1/subscriptions/{sub}/prices?include=territory&limit=200"):
        for p in r["data"]:
            out.setdefault(p["relationships"]["territory"]["data"]["id"], []).append(p["id"])
    return out


def set_price(sub, terr, pp, existing):
    body = {"data": {"type": "subscriptionPrices", "attributes": {"preserveCurrentPrice": False},
            "relationships": {"subscription": rel("subscriptions", sub),
                              "subscriptionPricePoint": rel("subscriptionPricePoints", pp),
                              "territory": rel("territories", terr)}}}
    if call("POST", "/v1/subscriptionPrices", body, ok_fail=True):
        return True
    # Onaylanmamış üründe eski kayıt çakışırsa silip yeniden dene
    for pid in existing.get(terr, []):
        call("DELETE", f"/v1/subscriptionPrices/{pid}", ok_fail=True)
    return bool(call("POST", "/v1/subscriptionPrices", body, ok_fail=True))


for sub, (usd, tl) in TARGET.items():
    existing = current_prices(sub)
    base = price_point(sub, "USA", usd)
    plan = {"USA": base}
    for r in pages(f"/v1/subscriptionPricePoints/{base}/equalizations?include=territory&limit=200"):
        for p in r["data"]:
            plan[p["relationships"]["territory"]["data"]["id"]] = p["id"]
    plan["TUR"] = price_point(sub, "TUR", tl)
    ok = sum(set_price(sub, t, pp, existing) for t, pp in plan.items())
    print(f"{sub}: {ok}/{len(plan)} ülke ayarlandı (ABD ${usd}, Türkiye ₺{tl})")

# Kontrol
for sub in TARGET:
    seen = {}
    for r in pages(f"/v1/subscriptions/{sub}/prices?include=subscriptionPricePoint,territory&limit=200"):
        inc = {i["id"]: i for i in r.get("included", []) if i["type"] == "subscriptionPricePoints"}
        for p in r["data"]:
            t = p["relationships"]["territory"]["data"]["id"]
            pp = inc.get(p["relationships"]["subscriptionPricePoint"]["data"]["id"], {})
            seen.setdefault(t, []).append((p["attributes"].get("startDate"), pp.get("attributes", {}).get("customerPrice")))
    print(sub, {t: seen.get(t) for t in ("TUR", "USA", "DEU", "GBR")})
