#!/usr/bin/env python3
"""Açık (reddedilmiş / bekleyen) iOS inceleme gönderimini iptal eder; uygulamayı silebilmek için gerekir.
Yalnız kullanıcı açıkça istediğinde çalıştırılır. Uygulamayı silmez."""
import os
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from asc_metadata import call, find_app  # noqa: E402

OPEN = {"READY_FOR_REVIEW", "WAITING_FOR_REVIEW", "IN_REVIEW", "UNRESOLVED_ISSUES"}


def main():
    app = find_app(os.environ.get("BUNDLE_ID", "akin.ai2"))
    subs = call("GET", "/reviewSubmissions", params={"filter[app]": app, "filter[platform]": "IOS", "limit": 20})["data"]
    for s in subs:
        st = s["attributes"].get("state")
        print("gönderim", s["id"], st)
        if st in OPEN:
            call("PATCH", f"/reviewSubmissions/{s['id']}",
                 {"data": {"type": "reviewSubmissions", "id": s["id"], "attributes": {"canceled": True}}})
            after = call("GET", f"/reviewSubmissions/{s['id']}")["data"]["attributes"].get("state")
            print("  iptal sonrası:", after)


if __name__ == "__main__":
    main()
