#!/usr/bin/env python3
"""Günlük analiz raporunu (ONGOING) açar; açıksa dokunmaz. Kullanıcı onayıyla bir kez çalıştırılır.
Apple, uzun süre okunmayan raporu durdurur (stoppedDueToInactivity); o zaman yeniden çalıştır."""
from asc_api import app_record, call

aid = app_record()["id"]


def active():
    rows = call("GET", f"/apps/{aid}/analyticsReportRequests?filter[accessType]=ONGOING")["data"]
    return next((r for r in rows if not r["attributes"].get("stoppedDueToInactivity")), None)


r = active()
print("DURUM önce:", "açık" if r else "kapalı")
if not r:
    call("POST", "/analyticsReportRequests", {"data": {"type": "analyticsReportRequests", "attributes": {"accessType": "ONGOING"},
         "relationships": {"app": {"data": {"type": "apps", "id": aid}}}}})
    r = active()
print("DURUM sonra:", r and (r["id"], r["attributes"]))
for x in call("GET", f"/analyticsReportRequests/{r['id']}/reports?limit=200")["data"]:
    if "crash" in x["attributes"]["name"].lower(): print("DURUM rapor:", x["attributes"]["name"], x["attributes"].get("category"))
