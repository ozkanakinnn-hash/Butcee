#!/usr/bin/env python3
"""Kullanıcının açıkça istediği uygulamaların TestFlight build'lerini "süresi dolmuş" yapar (geri alınamaz).
Hedefler asc-yukle.txt içindeki "app=<ad parçası>" ile verilir."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from asc_metadata import call  # noqa: E402
from asc_cancel import target_app  # noqa: E402

line = (Path(__file__).parent.parent / "docs/appstore/asc-yukle.txt").read_text(encoding="utf-8")
wants = [w[4:] for w in line.split() if w.startswith("app=")]
if not wants:
    sys.exit("Hedef verilmedi; hiçbir şey yapılmadı.")

for w in wants:
    app = target_app(w)
    print("UYGULAMA:", call("GET", f"/apps/{app}")["data"]["attributes"]["name"])
    for b in call("GET", "/builds", params={"filter[app]": app, "limit": 200})["data"]:
        v = b["attributes"].get("version")
        if b["attributes"].get("expired"):
            print(f"  yapı {v}: zaten süresi dolmuş")
            continue
        try:
            call("PATCH", f"/builds/{b['id']}", {"data": {"type": "builds", "id": b["id"], "attributes": {"expired": True}}})
            print(f"  yapı {v}: EXPIRE EDİLDİ")
        except Exception as e:  # noqa: BLE001
            print(f"  yapı {v}: olmadı -> {str(e)[:200]}")
