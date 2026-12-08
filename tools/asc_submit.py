#!/usr/bin/env python3
"""Düzenlenebilir iOS sürümünü incelemeye gönderir (yalnız kullanıcı açıkça istediğinde çalıştırın).

1) İnceleme notuna 4.3 yanıtını ekler.
2) Açık (reddedilmiş/çözülmemiş) inceleme gönderimini bulur; yoksa yenisini oluşturur.
3) Sürümü gönderime ekler / çözüldü işaretler ve gönderir.
"""
import json
import os
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from asc_metadata import call, find_app, find_version  # noqa: E402


def main():
    meta = json.loads(Path("docs/appstore/metadata.json").read_text())
    app = find_app(os.environ.get("BUNDLE_ID", "akin.ai2"))
    ver = find_version(app, os.environ.get("VERSION", "1.0.1"))
    b = call("GET", f"/appStoreVersions/{ver}/build")["data"]
    print("Sürüm:", ver, "| yapı:", b and b["attributes"]["version"])
    if not b:
        sys.exit("Sürüme bağlı yapı yok; gönderilmedi.")

    d = call("GET", f"/appStoreVersions/{ver}/appStoreReviewDetail")["data"]
    call("PATCH", f"/appStoreReviewDetails/{d['id']}", {"data": {"type": "appStoreReviewDetails", "id": d["id"],
         "attributes": {"notes": meta["reviewNotesWithReply"]}}})
    print("İnceleme notu + 4.3 yanıtı yazıldı")

    subs = call("GET", "/reviewSubmissions", params={"filter[app]": app, "filter[platform]": "IOS", "limit": 20})["data"]
    for s in subs:
        print("  gönderim", s["id"], s["attributes"].get("state"))
    open_states = ("UNRESOLVED_ISSUES", "READY_FOR_REVIEW")
    sub = next((s for s in subs if s["attributes"].get("state") in open_states), None)
    if not sub:
        sub = call("POST", "/reviewSubmissions", {"data": {"type": "reviewSubmissions", "attributes": {"platform": "IOS"},
                   "relationships": {"app": {"data": {"type": "apps", "id": app}}}}})["data"]
        print("  yeni gönderim:", sub["id"])
    sid = sub["id"]

    items = call("GET", f"/reviewSubmissions/{sid}/items", params={"include": "appStoreVersion"})["data"]
    have = False
    for it in items:
        rel = it.get("relationships", {}).get("appStoreVersion", {}).get("data")
        st = it["attributes"].get("state")
        print("  öğe", it["id"], st, rel and rel["id"])
        if rel and rel["id"] == ver:
            have = True
            if st not in ("READY_FOR_REVIEW", "ACCEPTED", "APPROVED"):
                try:
                    call("PATCH", f"/reviewSubmissionItems/{it['id']}", {"data": {"type": "reviewSubmissionItems",
                         "id": it["id"], "attributes": {"resolved": True}}})
                    print("  öğe çözüldü olarak işaretlendi")
                except RuntimeError as e:
                    print("  öğe işaretlenemedi:", str(e)[:300])
    if not have:
        call("POST", "/reviewSubmissionItems", {"data": {"type": "reviewSubmissionItems",
             "relationships": {"reviewSubmission": {"data": {"type": "reviewSubmissions", "id": sid}},
                               "appStoreVersion": {"data": {"type": "appStoreVersions", "id": ver}}}}})
        print("  sürüm gönderime eklendi")

    call("PATCH", f"/reviewSubmissions/{sid}", {"data": {"type": "reviewSubmissions", "id": sid,
         "attributes": {"submitted": True}}})
    s = call("GET", f"/reviewSubmissions/{sid}")["data"]["attributes"]
    v = call("GET", f"/appStoreVersions/{ver}")["data"]["attributes"]
    print("GÖNDERİLDİ. Gönderim durumu:", s.get("state"), "| sürüm durumu:", v.get("appStoreState"))


if __name__ == "__main__":
    main()
