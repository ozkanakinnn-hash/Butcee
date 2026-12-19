#!/usr/bin/env python3
"""Açık (reddedilmiş / bekleyen) iOS inceleme gönderimini iptal eder; uygulamayı silebilmek için gerekir.
Yalnız kullanıcı açıkça istediğinde çalıştırılır. Uygulamayı silmez."""
import os
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from asc_metadata import call, find_app  # noqa: E402

OPEN = {"READY_FOR_REVIEW", "WAITING_FOR_REVIEW", "IN_REVIEW", "UNRESOLVED_ISSUES"}


def target_app():
    """docs/appstore/asc-yukle.txt içinde "app=<ad parçası>" varsa o uygulama, yoksa BUNDLE_ID."""
    line = (Path(__file__).parent.parent / "docs/appstore/asc-yukle.txt").read_text(encoding="utf-8")
    want = next((w[4:] for w in line.split() if w.startswith("app=")), None)
    if not want:
        return find_app(os.environ.get("BUNDLE_ID", "akin.ai2"))
    apps = call("GET", "/apps", params={"limit": 200, "fields[apps]": "name,bundleId"})["data"]
    hits = [a for a in apps if want.lower() in a["attributes"]["name"].lower().replace(" ", "")]
    for a in apps:
        print("hesaptaki uygulama:", a["attributes"]["name"], a["attributes"]["bundleId"])
    if len(hits) != 1:
        sys.exit(f"'{want}' için tek uygulama bulunamadı ({len(hits)} eşleşme); hiçbir şey yapılmadı.")
    print("hedef:", hits[0]["attributes"]["name"], hits[0]["attributes"]["bundleId"])
    return hits[0]["id"]


def main():
    app = target_app()
    subs = call("GET", "/reviewSubmissions", params={"filter[app]": app, "limit": 50})["data"]
    for s in subs:
        st = s["attributes"].get("state")
        print("gönderim", s["id"], st)
        if st in OPEN:
            call("PATCH", f"/reviewSubmissions/{s['id']}",
                 {"data": {"type": "reviewSubmissions", "id": s["id"], "attributes": {"canceled": True}}})
            after = call("GET", f"/reviewSubmissions/{s['id']}")["data"]["attributes"].get("state")
            print("  iptal sonrası:", after)
        try:
            for it in call("GET", f"/reviewSubmissions/{s['id']}/items")["data"]:
                print("  öğe", it["id"], it["attributes"].get("state"))
        except Exception as e:  # noqa: BLE001
            print("  öğeler okunamadı:", e)
    # Silmeyi engelleyebilecek diğer kayıtlar: sürümler, uygulama içi ürünler, abonelik grupları
    for v in call("GET", f"/apps/{app}/appStoreVersions", params={"limit": 20})["data"]:
        a = v["attributes"]
        print("sürüm", a.get("versionString"), a.get("platform"), a.get("appStoreState"), a.get("appVersionState"))
    for path in ("inAppPurchasesV2", "subscriptionGroups"):
        try:
            for p in call("GET", f"/apps/{app}/{path}", params={"limit": 50})["data"]:
                print(path, p["attributes"].get("productId") or p["attributes"].get("referenceName"), p["attributes"].get("state"))
        except Exception as e:  # noqa: BLE001
            print(path, "okunamadı:", e)


if __name__ == "__main__":
    main()
