#!/usr/bin/env python3
"""App Store Connect: Plus abonelik fiyatlarını ayarlar.
Her abonelik için: ABD fiyatı taban alınır, Apple'ın eşdeğer fiyatları (equalizations) tüm ülkelere yazılır,
sonra Türkiye fiyatı ayrıca ayarlanır. Ortam: ASC_KEY_ID, ASC_ISSUER_ID, KEY_PATH, APP_ID, GROUP_ID.
"""
import datetime, os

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
    """ülke → güncel (başlangıç tarihi olmayan) fiyat"""
    out = {}
    for r in pages(f"/v1/subscriptions/{sub}/prices?include=subscriptionPricePoint,territory&limit=200"):
        inc = {i["id"]: i for i in r.get("included", []) if i["type"] == "subscriptionPricePoints"}
        for p in r["data"]:
            pp = inc.get(p["relationships"]["subscriptionPricePoint"]["data"]["id"], {})
            out[p["relationships"]["territory"]["data"]["id"]] = float(pp.get("attributes", {}).get("customerPrice") or 0)
    return out


def pp_price(pp_id):
    return float(call("GET", f"/v1/subscriptionPricePoints/{pp_id}")["data"]["attributes"]["customerPrice"])


DATES = [(datetime.date.today() + datetime.timedelta(days=n)).isoformat() for n in (2, 3)]  # Apple: en erken 2 gün sonra


def set_price(sub, terr, pp, new, old):
    """Onaylı abonelikte fiyat değişikliği tarihli girilir. Artışta mevcut aboneler eski fiyatında kalır."""
    if abs(new - old) < 0.001:
        return True
    for d in DATES:
        body = {"data": {"type": "subscriptionPrices",
                "attributes": {"startDate": d, "preserveCurrentPrice": new > old},
                "relationships": {"subscription": rel("subscriptions", sub),
                                  "subscriptionPricePoint": rel("subscriptionPricePoints", pp),
                                  "territory": rel("territories", terr)}}}
        if call("POST", "/v1/subscriptionPrices", body, ok_fail=True):
            return True
    return False


for sub, (usd, tl) in TARGET.items():
    existing = current_prices(sub)
    base = price_point(sub, "USA", usd)
    plan = {"USA": (base, float(usd))}
    for r in pages(f"/v1/subscriptionPricePoints/{base}/equalizations?include=territory&limit=200"):
        for p in r["data"]:
            plan[p["relationships"]["territory"]["data"]["id"]] = (p["id"], float(p["attributes"]["customerPrice"]))
    plan["TUR"] = (price_point(sub, "TUR", tl), float(tl))
    ok = sum(set_price(sub, t, pp, new, existing.get(t, 0.0)) for t, (pp, new) in plan.items())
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
# çalıştırma: 3
