#!/usr/bin/env python3
"""Ayaz'ın bekleyen App Review başvurusunu geri çeker (sürüm ve ürün birlikte). YALNIZ kullanıcı istediğinde çalıştırılır; hiçbir şey göndermez."""
import sys, time
from asc_api import app_record, call
app = app_record()
if not app or not app["attributes"]["name"].startswith("Ayaz"): sys.exit("DURDU: Ayaz kaydı bulunamadı")
aid = app["id"]; durum = lambda: [(s["id"], s["attributes"]["state"]) for s in call("GET", f"/reviewSubmissions?filter[app]={aid}&filter[platform]=IOS")["data"]]
A = durum(); print("DURUM başvurular:", [x for _, x in A])
B = [i for i, x in A if x == "WAITING_FOR_REVIEW"]
if len(B) != 1: sys.exit("DURDU: sırada bekleyen tek başvuru yok; dokunulmadı")
call("PATCH", f"/reviewSubmissions/{B[0]}", {"data": {"type": "reviewSubmissions", "id": B[0], "attributes": {"canceled": True}}})
for _ in range(20):
    x = dict(durum()).get(B[0])
    if x != "CANCELING": break
    time.sleep(6)
print("DURUM başvuru:", x)
for v in call("GET", f"/apps/{aid}/appStoreVersions?filter[platform]=IOS&limit=3")["data"]: print("DURUM sürüm", v["attributes"]["versionString"], v["attributes"]["appStoreState"])
for p in call("GET", f"/apps/{aid}/inAppPurchasesV2?limit=5")["data"]:
    V = call("GET", f"https://api.appstoreconnect.apple.com/v2/inAppPurchases/{p['id']}/versions")["data"]
    print("DURUM ürün", p["attributes"]["productId"], p["attributes"]["state"], [y["attributes"].get("state") for y in V])
