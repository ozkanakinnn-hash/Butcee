#!/usr/bin/env python3
"""CareLoop: sürüm ve abonelik durumunu yazdırır (salt okunur)."""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
from asc_store_setup import call  # noqa: E402

app = call("GET", f"/apps?filter[bundleId]={os.environ['BUNDLE_ID']}")["data"][0]
for v in call("GET", f"/apps/{app['id']}/appStoreVersions?filter[platform]=IOS&limit=3")["data"]:
    print("DURUM sürüm", v["attributes"]["versionString"], v["attributes"]["appStoreState"])
for g in call("GET", f"/apps/{app['id']}/subscriptionGroups?limit=10")["data"]:
    for s in call("GET", f"/subscriptionGroups/{g['id']}/subscriptions?limit=10")["data"]:
        print("DURUM abonelik", s["attributes"]["productId"], s["attributes"]["state"])
for rs in call("GET", f"/reviewSubmissions?filter[app]={app['id']}&limit=5")["data"]:
    a = rs["attributes"]
    items = call("GET", f"/reviewSubmissions/{rs['id']}/items?limit=20")["data"]
    kinds = []
    for i in items:
        rel = i.get("relationships") or {}
        kinds.append(",".join(k for k, v in rel.items() if k != "reviewSubmission" and isinstance(v, dict) and v.get("data")) or "?")
    print("DURUM gönderim", rs["id"][:8], a.get("state"), a.get("submittedDate"), kinds, [i["attributes"].get("state") for i in items])
