#!/usr/bin/env python3
"""Tanı (salt okunur): Plus aboneliklerinin seçili ülkelerdeki güncel fiyatları."""
import json, os, sys
from collections import Counter
os.environ.setdefault("VERSION", "1.0.1")
src = open(os.path.join(os.path.dirname(__file__), "asc_prepare_submission.py")).read().split("# 1) Grup görünen adı")[0]
exec(src)
SUBS = {"aylik": "6844099777", "yillik": "6844096994"}
WATCH = {"TUR", "USA", "CAN", "GBR", "DEU", "FRA", "NLD", "AUS"}
for name, sid in SUBS.items():
    url = f"/v1/subscriptions/{sid}/prices?include=subscriptionPricePoint,territory&limit=200"
    rows, cur = [], {}
    while url:
        r = call("GET", url)
        inc = {(i["type"], i["id"]): i for i in r.get("included", [])}
        for p in r["data"]:
            terr = p["relationships"]["territory"]["data"]["id"]
            pp = inc.get(("subscriptionPricePoints", p["relationships"]["subscriptionPricePoint"]["data"]["id"]), {})
            rows.append((terr, p["attributes"].get("startDate"), pp.get("attributes", {}).get("customerPrice")))
        nxt = r.get("links", {}).get("next")
        url = nxt.replace(API, "") if nxt else None
    print(f"== {name}: {len(rows)} fiyat kaydı")
    for t, d, c in sorted(rows):
        if t in WATCH: print("  ", t, d, c)
    print("   ülke sayısı:", len({t for t, _, _ in rows}))
