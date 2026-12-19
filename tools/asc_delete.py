#!/usr/bin/env python3
"""Kullanıcının açıkça istediği, hiç yayınlanmamış uygulamaları API ile silmeyi dener.
Hedefler asc-yukle.txt içindeki "app=<ad parçası>" ile verilir; her biri tek uygulamaya eşleşmelidir."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from asc_metadata import call  # noqa: E402
from asc_cancel import target_app  # noqa: E402

line = (Path(__file__).parent.parent / "docs/appstore/asc-yukle.txt").read_text(encoding="utf-8")
wants = [w[4:] for w in line.split() if w.startswith("app=")]
if not wants:
    sys.exit("Hedef verilmedi; hiçbir şey yapılmadı.")


def attempt(method, path, label):
    try:
        call(method, path)
        print(f"  {label}: BAŞARILI")
        return True
    except SystemExit as e:
        print(f"  {label}: olmadı -> {str(e)[:300]}")
    except Exception as e:  # noqa: BLE001
        print(f"  {label}: olmadı -> {str(e)[:300]}")
    return False


for w in wants:
    app = target_app(w)
    a = call("GET", f"/apps/{app}")["data"]["attributes"]
    print("UYGULAMA:", a["name"], a["bundleId"])
    vs = call("GET", f"/apps/{app}/appStoreVersions", params={"limit": 20})["data"]
    if any(v["attributes"].get("appStoreState") in ("READY_FOR_SALE", "READY_FOR_DISTRIBUTION") for v in vs):
        print("  Yayında sürümü var; dokunulmadı.")
        continue
    for v in vs:
        attempt("DELETE", f"/appStoreVersions/{v['id']}",
                f"sürüm {v['attributes'].get('versionString')} ({v['attributes'].get('appStoreState')}) silme")
    attempt("DELETE", f"/apps/{app}", "uygulama kaydını silme")
