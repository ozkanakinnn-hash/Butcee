#!/usr/bin/env python3
"""Salt okunur: yayındaki sürümün çökme, donma, sonlanma verisi ve mağaza yorumları. Günlük herkese açık: kişi bilgisi yazılmaz."""
import json, urllib.error, urllib.request
from asc_api import API, app_record, call, token


def metrics(path):
    req = urllib.request.Request(API + path, headers={"Authorization": "Bearer " + token(), "Accept": "application/vnd.apple.xcode-metrics+json"})
    try:
        return json.loads(urllib.request.urlopen(req).read() or b"{}")
    except urllib.error.HTTPError as e:
        print("  veri okunamadı:", e.code, e.read().decode(errors="replace")[:200]); return {}


app = app_record(); aid = app["id"]
for b in call("GET", f"/builds?filter[app]={aid}&sort=-uploadedDate&limit=4")["data"]:
    n = b["attributes"]["version"]
    d = (call("GET", f"/builds/{b['id']}/diagnosticSignatures?limit=20", soft=True) or {}).get("data")
    print("DURUM yapı", n, "tanı imzası:", "okunamadı" if d is None else len(d))
    for x in d or []: print("   ", x["attributes"].get("diagnosticType"), x["attributes"].get("weight"), str(x["attributes"].get("signature"))[:160])
    m = metrics(f"/builds/{b['id']}/perfPowerMetrics").get("productData", [])
    print("DURUM yapı", n, "performans kaydı:", len(m))
    for p in m:
        for c in p.get("metricCategories", []):
            for k in c.get("metrics", []):
                pts = [(q.get("version"), q.get("value")) for s in k.get("datasets", []) for q in s.get("points", [])]
                print("   ", c.get("identifier"), k.get("identifier"), pts[:6])
f = call("GET", f"/apps/{aid}/betaFeedbackCrashSubmissions?limit=50", soft=True)
print("DURUM TestFlight çökme bildirimi:", "okunamadı" if f is None else len(f["data"]))
r = call("GET", f"/apps/{aid}/customerReviews?sort=-createdDate&limit=20", soft=True)
print("DURUM mağaza yorumu:", "okunamadı" if r is None else len(r["data"]))
for x in (r or {}).get("data", []):
    a = x["attributes"]; print("   ", a["createdDate"][:10], a["territory"], a["rating"], "yıldız |", a.get("title"), "|", (a.get("body") or "")[:300].replace("\n", " "))
q = call("GET", f"/apps/{aid}/analyticsReportRequests", soft=True)
print("DURUM analiz raporu isteği:", "okunamadı" if q is None else [(x["id"], x["attributes"].get("accessType")) for x in q["data"]])
for x in (q or {}).get("data", []):
    for rep in (call("GET", f"/analyticsReportRequests/{x['id']}/reports?filter[name]=App%20Crashes&limit=5", soft=True) or {}).get("data", []):
        inst = (call("GET", f"/analyticsReports/{rep['id']}/instances?limit=10", soft=True) or {}).get("data", [])
        print("   ", rep["attributes"].get("name"), "günlük kayıt:", [(i["attributes"].get("granularity"), i["attributes"].get("processingDate")) for i in inst])
