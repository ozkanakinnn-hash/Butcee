#!/usr/bin/env python3
"""Ayaz'ı App Review'a gönderir: uygulama sürümü + satın alma ürünü AYNI gönderimde. YALNIZ kullanıcı açıkça onayladıysa çalıştırılır.
İkisi birden gönderimde değilse göndermez. Yayın elledir: onaydan sonra kendiliğinden çıkmaz."""
import json, os, sys, time
from asc_api import app_record, call

HERE = os.path.dirname(os.path.abspath(__file__)); SHOP = os.environ["SHOP"]; VERSION = os.environ["VERSION"]
URUN = json.load(open(os.path.join(SHOP, "metin.json")))["urun"]["kimlik"]; YAPI = open(os.path.join(HERE, "EN_AZ_YAPI")).read().strip()
V2 = "https://api.appstoreconnect.apple.com/v2"; rel = lambda t, i: {"data": {"type": t, "id": i}}
app = app_record()
if not app or not app["attributes"]["name"].startswith("Ayaz"): sys.exit("DURDU: Ayaz kaydı bulunamadı")
aid = app["id"]

# 1) Ön koşullar
v = next((x for x in call("GET", f"/apps/{aid}/appStoreVersions?filter[platform]=IOS&limit=5")["data"] if x["attributes"]["versionString"] == VERSION), None) or sys.exit("DURDU: sürüm yok")
b = call("GET", f"/appStoreVersions/{v['id']}/build").get("data"); a = v["attributes"]
print("DURUM önce:", VERSION, a["appStoreState"], "| yapı", b and b["attributes"]["version"], "| yayın", a["releaseType"])
if a["appStoreState"] not in ("PREPARE_FOR_SUBMISSION", "READY_FOR_REVIEW", "DEVELOPER_REJECTED"): sys.exit("DURDU: sürüm gönderilebilir durumda değil")
if not b or b["attributes"]["version"] != YAPI or b["attributes"]["processingState"] != "VALID": sys.exit("DURDU: beklenen yapı bağlı değil")
if a["releaseType"] != "MANUAL": sys.exit("DURDU: yayın türü elle değil")
p = next((x for x in call("GET", f"/apps/{aid}/inAppPurchasesV2?limit=50")["data"] if x["attributes"]["productId"] == URUN), None) or sys.exit("DURDU: ürün yok")
pv = call("GET", f"{V2}/inAppPurchases/{p['id']}/versions")["data"]
print("DURUM ürün:", URUN, p["attributes"]["state"], "| ürün sürümleri", [x["attributes"].get("state") for x in pv])
u = next((x for x in pv if x["attributes"].get("state") in ("PREPARE_FOR_SUBMISSION", "READY_FOR_REVIEW", "DEVELOPER_REJECTED")), None) or sys.exit("DURDU: gönderilebilir ürün sürümü yok")

# 2) Taslak gönderim: önce uygulama sürümü, sonra ürün
S = call("GET", f"/reviewSubmissions?filter[app]={aid}&filter[platform]=IOS&filter[state]=READY_FOR_REVIEW")["data"]
s = S[0] if S else call("POST", "/reviewSubmissions", {"data": {"type": "reviewSubmissions", "attributes": {"platform": "IOS"}, "relationships": {"app": rel("apps", aid)}}})["data"]
def icerik():
    R = call("GET", f"/reviewSubmissions/{s['id']}/items?include=appStoreVersion,inAppPurchaseVersion")["data"]
    return {(k, d["id"]) for x in R for k in ("appStoreVersion", "inAppPurchaseVersion") for d in [(x["relationships"].get(k) or {}).get("data")] if d}
ISTENEN = [("appStoreVersion", "appStoreVersions", v["id"]), ("inAppPurchaseVersion", "inAppPurchaseVersions", u["id"])]
for k, t, i in ISTENEN:
    if (k, i) not in icerik():
        call("POST", "/reviewSubmissionItems", {"data": {"type": "reviewSubmissionItems", "relationships": {"reviewSubmission": rel("reviewSubmissions", s["id"]), k: rel(t, i)}}}); print("DURUM gönderime eklendi:", k)
E = icerik(); eksik = [k for k, _, i in ISTENEN if (k, i) not in E]
if eksik or len(E) != 2: sys.exit(f"DURDU: gönderimde beklenen iki öğe yok ({eksik}, {len(E)}); GÖNDERİLMEDİ")

# 3) Gönder ve doğrula
r = call("PATCH", f"/reviewSubmissions/{s['id']}", {"data": {"type": "reviewSubmissions", "id": s["id"], "attributes": {"submitted": True}}})["data"]
print("DURUM gönderim:", r["attributes"]["state"])
for _ in range(8):
    x = call("GET", f"/appStoreVersions/{v['id']}")["data"]["attributes"]["appStoreState"]; y = call("GET", f"{V2}/inAppPurchases/{p['id']}")["data"]["attributes"]["state"]
    if x == y == "WAITING_FOR_REVIEW": break
    time.sleep(6)
print("DURUM sonra: sürüm", x, "| ürün", y)
