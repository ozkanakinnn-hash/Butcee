#!/usr/bin/env python3
"""Hazır sürümü App Review'a gönderir. YALNIZCA kullanıcı açıkça "gönder" dediğinde çalıştırılır.
Yalnız BUNDLE_ID uygulamasının VERSION sürümüne dokunur. Yayın elle: onaydan sonra kendiliğinden çıkmaz."""
import os, sys, time
from asc_api import app_record, call

VERSION = os.environ["VERSION"]
app = app_record() or sys.exit("UYGULAMA_KAYDI_YOK")
aid = app["id"]
v = next((x for x in call("GET", f"/apps/{aid}/appStoreVersions?filter[platform]=IOS&limit=5")["data"]
          if x["attributes"]["versionString"] == VERSION), None) or sys.exit("SURUM_YOK")
state = v["attributes"]["appStoreState"]
build = call("GET", f"/appStoreVersions/{v['id']}/build").get("data")
print("DURUM önce:", VERSION, state, "| yapı", build and build["attributes"]["version"], "| yayın", v["attributes"]["releaseType"])
if state != "PREPARE_FOR_SUBMISSION": sys.exit("Sürüm gönderilebilir durumda değil")
if not build or build["attributes"]["processingState"] != "VALID": sys.exit("Geçerli yapı bağlı değil")
if v["attributes"]["releaseType"] != "MANUAL": sys.exit("Yayın türü elle değil")

subs = call("GET", f"/reviewSubmissions?filter[app]={aid}&filter[platform]=IOS&filter[state]=READY_FOR_REVIEW")["data"]
sub = subs[0] if subs else call("POST", "/reviewSubmissions", {"data": {"type": "reviewSubmissions", "attributes": {"platform": "IOS"},
      "relationships": {"app": {"data": {"type": "apps", "id": aid}}}}})["data"]
if not call("GET", f"/reviewSubmissions/{sub['id']}/items")["data"]:
    call("POST", "/reviewSubmissionItems", {"data": {"type": "reviewSubmissionItems", "relationships": {
        "reviewSubmission": {"data": {"type": "reviewSubmissions", "id": sub["id"]}},
        "appStoreVersion": {"data": {"type": "appStoreVersions", "id": v["id"]}}}}})
    print("DURUM sürüm gönderime eklendi")
r = call("PATCH", f"/reviewSubmissions/{sub['id']}", {"data": {"type": "reviewSubmissions", "id": sub["id"], "attributes": {"submitted": True}}})["data"]
print("DURUM gönderim:", r["attributes"]["state"])
for _ in range(6):
    s = call("GET", f"/appStoreVersions/{v['id']}")["data"]["attributes"]["appStoreState"]
    if s != "PREPARE_FOR_SUBMISSION": break
    time.sleep(5)
print("DURUM sonra:", VERSION, s)
