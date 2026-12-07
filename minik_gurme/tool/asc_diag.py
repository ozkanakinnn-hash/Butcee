#!/usr/bin/env python3
"""Tanı: abonelik grubu ve taslak gönderim öğelerinin ilişkilerini yazdırır (değişiklik yapmaz)."""
import json, os, sys
sys.path.insert(0, os.path.dirname(__file__))
os.environ.setdefault("VERSION", "1.0.1")
import importlib.util
spec = importlib.util.spec_from_file_location("p", os.path.join(os.path.dirname(__file__), "asc_prepare_submission.py"))
src = open(spec.origin).read().split("# 1) Grup görünen adı")[0]
exec(src)
g = call("GET", f"/v1/subscriptionGroups/{GROUP}")
print("GRUP:", json.dumps(g["data"].get("relationships", {}), indent=1)[:3000])
for path in [f"/v1/subscriptionGroups/{GROUP}/subscriptionGroupVersions", f"/v1/subscriptionGroups/{GROUP}/versions"]:
    print(path, json.dumps(call("GET", path, ok_fail=True), indent=1)[:1500])
subs = call("GET", f"/v1/reviewSubmissions?filter[app]={APP}&filter[platform]=IOS")["data"]
for s in subs:
    if s["attributes"]["state"] == "READY_FOR_REVIEW":
        for i in call("GET", f"/v1/reviewSubmissions/{s['id']}/items")["data"]:
            print("ÖĞE:", json.dumps(i, indent=1)[:2500])
