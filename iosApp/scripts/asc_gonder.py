#!/usr/bin/env python3
"""Sürümü ve Tam Sürüm ürününü AYNI gönderime koyar. ISLEM=hazirla yalnız taslak hazırlar, ISLEM=gonder incelemeye gönderir.
Gönderme YALNIZCA kullanıcı açıkça istediğinde. Yayın elle: onaydan sonra kendiliğinden çıkmaz."""
import os, sys, time
from asc_api import API, app_record, call

VERSION = os.environ["VERSION"]; URUN = "akin.ai6.tam"; GONDER = os.environ.get("ISLEM") == "gonder"; V2 = API.replace("/v1", "/v2")
app = app_record() or sys.exit("UYGULAMA_KAYDI_YOK"); aid = app["id"]
v = next((x for x in call("GET", f"/apps/{aid}/appStoreVersions?filter[platform]=IOS&limit=5")["data"] if x["attributes"]["versionString"] == VERSION), None) or sys.exit("SURUM_YOK")
b = (call("GET", f"/appStoreVersions/{v['id']}/build") or {}).get("data")
iap = next((i for i in call("GET", f"/apps/{aid}/inAppPurchasesV2?limit=50")["data"] if i["attributes"]["productId"] == URUN), None) or sys.exit("URUN_YOK")
print("DURUM sürüm:", VERSION, v["attributes"]["appStoreState"], "| yapı", b and b["attributes"]["version"], "| yayın", v["attributes"]["releaseType"], "| ürün", iap["attributes"]["state"])
if v["attributes"]["appStoreState"] not in ("PREPARE_FOR_SUBMISSION", "READY_FOR_REVIEW"): sys.exit("Sürüm gönderilebilir durumda değil")
if not b or b["attributes"]["processingState"] != "VALID": sys.exit("Geçerli yapı bağlı değil")
if v["attributes"]["releaseType"] != "MANUAL": sys.exit("Yayın türü elle değil")
if iap["attributes"]["state"] not in ("READY_TO_SUBMIT", "WAITING_FOR_REVIEW"): sys.exit("Ürün gönderilmeye hazır değil")

iv = call("GET", f"{V2}/inAppPurchases/{iap['id']}/versions")["data"]
iv = next((x for x in iv if x["attributes"]["state"] in ("PREPARE_FOR_SUBMISSION", "READY_FOR_REVIEW")), None) or call("POST", "/inAppPurchaseVersions", {"data": {
    "type": "inAppPurchaseVersions", "relationships": {"inAppPurchase": {"data": {"type": "inAppPurchases", "id": iap["id"]}}}}})["data"]
subs = call("GET", f"/reviewSubmissions?filter[app]={aid}&filter[platform]=IOS&filter[state]=READY_FOR_REVIEW")["data"]
sub = subs[0] if subs else call("POST", "/reviewSubmissions", {"data": {"type": "reviewSubmissions", "attributes": {"platform": "IOS"},
      "relationships": {"app": {"data": {"type": "apps", "id": aid}}}}})["data"]


def icerik():
    r = call("GET", f"/reviewSubmissions/{sub['id']}/items?include=appStoreVersion,inAppPurchaseVersion&limit=50")["data"]
    return {k: d["id"] for x in r for k in ("appStoreVersion", "inAppPurchaseVersion") if (d := (x["relationships"].get(k) or {}).get("data"))}


for k, t, i in (("appStoreVersion", "appStoreVersions", v["id"]), ("inAppPurchaseVersion", "inAppPurchaseVersions", iv["id"])):
    if k not in icerik():
        call("POST", "/reviewSubmissionItems", {"data": {"type": "reviewSubmissionItems", "relationships": {
            "reviewSubmission": {"data": {"type": "reviewSubmissions", "id": sub["id"]}}, k: {"data": {"type": t, "id": i}}}}})
have = icerik(); print("DURUM gönderimdekiler:", sorted(have))
if have != {"appStoreVersion": v["id"], "inAppPurchaseVersion": iv["id"]}: sys.exit("Gönderimde sürüm ve ürün birlikte değil, GÖNDERİLMEDİ")
if not GONDER: print("DURUM taslak hazır, GÖNDERİLMEDİ"); sys.exit()
r = call("PATCH", f"/reviewSubmissions/{sub['id']}", {"data": {"type": "reviewSubmissions", "id": sub["id"], "attributes": {"submitted": True}}})["data"]
print("DURUM gönderim:", r["attributes"]["state"])
for _ in range(12):
    s = call("GET", f"/appStoreVersions/{v['id']}")["data"]["attributes"]["appStoreState"]; p = call("GET", f"{V2}/inAppPurchases/{iap['id']}")["data"]["attributes"]["state"]
    if s == "WAITING_FOR_REVIEW" and p == "WAITING_FOR_REVIEW": break
    time.sleep(5)
print("DURUM sonra: sürüm", s, "| ürün", p)
