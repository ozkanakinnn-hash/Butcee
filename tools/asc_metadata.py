#!/usr/bin/env python3
"""App Store Connect API ile sürüm metinlerini, ekran görüntülerini ve inceleme notunu günceller.

İNCELEMEYE GÖNDERMEZ. Yalnızca düzenlenebilir durumdaki sürümü (ör. PREPARE_FOR_SUBMISSION) değiştirir.
Ortam: ASC_KEY_ID, ASC_ISSUER_ID, KEY_PATH (.p8), BUNDLE_ID, VERSION, BUILD (ops.), SHOTS (framed klasörü)
"""
import hashlib
import json
import os
import sys
import time
from pathlib import Path

import jwt
import requests

API = "https://api.appstoreconnect.apple.com/v1"
EDITABLE = {"PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED", "INVALID_BINARY"}
LOCALES = {"tr": "tr", "en-US": "en"}  # ASC dili -> framed alt klasörü
DISPLAY = "APP_IPHONE_67"  # 6,9" (1320x2868) bu kümeye yüklenir


def token():
    key = Path(os.environ["KEY_PATH"]).read_text()
    now = int(time.time())
    return jwt.encode({"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 1100, "aud": "appstoreconnect-v1"},
                      key, algorithm="ES256", headers={"kid": os.environ["ASC_KEY_ID"], "typ": "JWT"})


S = requests.Session()


def call(method, path, body=None, params=None, ok=(200, 201, 204)):
    S.headers["Authorization"] = "Bearer " + token()
    url = path if path.startswith("http") else API + path
    r = S.request(method, url, json=body, params=params, timeout=120)
    if r.status_code not in ok:
        raise RuntimeError(f"{method} {path} -> {r.status_code}: {r.text[:800]}")
    return r.json() if r.content else {}


def find_app(bundle):
    d = call("GET", "/apps", params={"filter[bundleId]": bundle})["data"]
    if not d:
        sys.exit(f"Uygulama bulunamadı: {bundle}")
    return d[0]["id"]


def find_version(app, version):
    vs = call("GET", f"/apps/{app}/appStoreVersions", params={"filter[platform]": "IOS", "limit": 20})["data"]
    for v in vs:
        a = v["attributes"]
        print(f"  sürüm {a['versionString']}: {a['appStoreState']}")
    cand = [v for v in vs if v["attributes"]["appStoreState"] in EDITABLE]
    exact = [v for v in cand if v["attributes"]["versionString"] == version]
    if exact:
        return exact[0]["id"]
    if cand:
        v = cand[0]
        print(f"  {version} yok; düzenlenebilir sürüm {v['attributes']['versionString']} -> {version} yapılıyor")
        call("PATCH", f"/appStoreVersions/{v['id']}", {"data": {"type": "appStoreVersions", "id": v["id"],
             "attributes": {"versionString": version}}})
        return v["id"]
    sys.exit("Düzenlenebilir (gönderilmemiş) bir iOS sürümü yok.")


def attach_build(app, ver, build):
    if not build:
        return
    for i in range(40):
        bs = call("GET", "/builds", params={"filter[app]": app, "filter[version]": build, "limit": 5})["data"]
        st = bs[0]["attributes"]["processingState"] if bs else "YOK"
        print(f"  yapı {build}: {st}")
        if st == "VALID":
            call("PATCH", f"/appStoreVersions/{ver}/relationships/build", {"data": {"type": "builds", "id": bs[0]["id"]}})
            print(f"  yapı {build} sürüme bağlandı")
            return
        if st in ("FAILED", "INVALID"):
            print("  ::warning::yapı işlenemedi, bağlanmadı")
            return
        time.sleep(45)
    print("  ::warning::yapı henüz işlenmedi; App Store Connect'te elle seçin")


def patch_loc(kind, lid, attrs):
    """Alanları güncelle; reddedilen alan (ör. ilk sürümde whatsNew) atlanır."""
    attrs = {k: v for k, v in attrs.items() if v}
    while attrs:
        try:
            call("PATCH", f"/{kind}/{lid}", {"data": {"type": kind, "id": lid, "attributes": attrs}})
            print(f"    güncellendi: {', '.join(attrs)}")
            return
        except RuntimeError as e:
            msg = str(e)
            bad = next((k for k in attrs if k in msg), None)
            if not bad:
                raise
            print(f"    atlandı ({bad}): {msg[:200]}")
            attrs.pop(bad)


def texts(app, ver, meta):
    vlocs = {l["attributes"]["locale"]: l["id"] for l in call("GET", f"/appStoreVersions/{ver}/appStoreVersionLocalizations")["data"]}
    infos = call("GET", f"/apps/{app}/appInfos")["data"]
    live = {"READY_FOR_DISTRIBUTION", "READY_FOR_SALE", "REPLACED_WITH_NEW_INFO"}
    info = next((i for i in infos if (i["attributes"].get("state") or i["attributes"].get("appStoreState")) not in live), infos[0])
    ilocs = {l["attributes"]["locale"]: l["id"] for l in call("GET", f"/appInfos/{info['id']}/appInfoLocalizations")["data"]}
    print("  mevcut diller:", sorted(vlocs), "| uygulama bilgisi:", sorted(ilocs))
    for loc in LOCALES:
        m = meta[loc]
        if loc not in vlocs:
            if loc not in ilocs:
                print(f"  {loc} uygulama bilgisinde yok; atlanıyor (önce App Store Connect'te dili ekleyin)")
                continue
            d = call("POST", "/appStoreVersionLocalizations", {"data": {"type": "appStoreVersionLocalizations",
                     "attributes": {"locale": loc}, "relationships": {"appStoreVersion": {"data": {"type": "appStoreVersions", "id": ver}}}}})
            vlocs[loc] = d["data"]["id"]
        print(f"  [{loc}] sürüm metinleri")
        patch_loc("appStoreVersionLocalizations", vlocs[loc],
                  {k: m.get(k) or meta.get(k) for k in ("description", "keywords", "promotionalText", "whatsNew", "supportUrl", "marketingUrl")})
        if loc in ilocs:
            print(f"  [{loc}] alt başlık")
            patch_loc("appInfoLocalizations", ilocs[loc], {"subtitle": m["subtitle"]})
    return vlocs


def upload_shot(set_id, f: Path):
    data = f.read_bytes()
    d = call("POST", "/appScreenshots", {"data": {"type": "appScreenshots",
             "attributes": {"fileName": f.name, "fileSize": len(data)},
             "relationships": {"appScreenshotSet": {"data": {"type": "appScreenshotSets", "id": set_id}}}}})["data"]
    for op in d["attributes"]["uploadOperations"]:
        hdr = {h["name"]: h["value"] for h in op.get("requestHeaders", [])}
        chunk = data[op["offset"]:op["offset"] + op["length"]]
        r = requests.request(op["method"], op["url"], headers=hdr, data=chunk, timeout=300)
        r.raise_for_status()
    call("PATCH", f"/appScreenshots/{d['id']}", {"data": {"type": "appScreenshots", "id": d["id"],
         "attributes": {"uploaded": True, "sourceFileChecksum": hashlib.md5(data).hexdigest()}}})
    return d["id"]


def screenshots(vlocs, root: Path):
    for loc, folder in LOCALES.items():
        files = sorted((root / folder).glob("*.png"))
        if loc not in vlocs or not files:
            print(f"  [{loc}] görüntü yok/dil yok, atlandı")
            continue
        sets = call("GET", f"/appStoreVersionLocalizations/{vlocs[loc]}/appScreenshotSets")["data"]
        # Eski boyut kümeleri (6,1"/6,5"/5,5" vb.) dolu kalırsa Apple o cihazlarda eski görüntüyü gösterir:
        # yalnız 6,9" kalsın, diğer iPhone boyutları otomatik küçültülsün.
        for st in sets:
            t = st["attributes"]["screenshotDisplayType"]
            if t.startswith("APP_IPHONE") and t != DISPLAY:
                call("DELETE", f"/appScreenshotSets/{st['id']}")
                print(f"  [{loc}] eski küme silindi: {t}")
        sid = next((s["id"] for s in sets if s["attributes"]["screenshotDisplayType"] == DISPLAY), None)
        if not sid:
            sid = call("POST", "/appScreenshotSets", {"data": {"type": "appScreenshotSets",
                       "attributes": {"screenshotDisplayType": DISPLAY},
                       "relationships": {"appStoreVersionLocalization": {"data": {"type": "appStoreVersionLocalizations", "id": vlocs[loc]}}}}})["data"]["id"]
        old = call("GET", f"/appScreenshotSets/{sid}/appScreenshots")["data"]
        for o in old:
            call("DELETE", f"/appScreenshots/{o['id']}")
        print(f"  [{loc}] eski {len(old)} görüntü silindi; {len(files)} yükleniyor")
        ids = [upload_shot(sid, f) for f in files]
        call("PATCH", f"/appScreenshotSets/{sid}/relationships/appScreenshots",
             {"data": [{"type": "appScreenshots", "id": i} for i in ids]})
        # İşlenmeyi bekle
        for _ in range(30):
            st = [s["attributes"]["assetDeliveryState"]["state"] for s in call("GET", f"/appScreenshotSets/{sid}/appScreenshots")["data"]]
            if all(x == "COMPLETE" for x in st):
                break
            if any(x == "FAILED" for x in st):
                print("  ::warning::bazı görüntüler işlenemedi:", st)
                break
            time.sleep(10)
        print(f"  [{loc}] görüntüler: {st}")


def review_notes(ver, notes):
    try:
        d = call("GET", f"/appStoreVersions/{ver}/appStoreReviewDetail")["data"]
    except RuntimeError as e:
        print("  inceleme bilgisi okunamadı:", str(e)[:200])
        return
    if not d:
        print("  inceleme bilgisi yok (iletişim bilgileri girilmemiş); not atlandı")
        return
    call("PATCH", f"/appStoreReviewDetails/{d['id']}", {"data": {"type": "appStoreReviewDetails", "id": d["id"],
         "attributes": {"notes": notes, "demoAccountRequired": False}}})
    print("  inceleme notu güncellendi")


def categories(app, meta):
    infos = call("GET", f"/apps/{app}/appInfos")["data"]
    live = {"READY_FOR_DISTRIBUTION", "READY_FOR_SALE", "REPLACED_WITH_NEW_INFO"}
    info = next((i for i in infos if (i["attributes"].get("state") or i["attributes"].get("appStoreState")) not in live), infos[0])
    rel = {k: {"data": {"type": "appCategories", "id": meta[k]}} for k in ("primaryCategory", "secondaryCategory") if meta.get(k)}
    if rel:
        call("PATCH", f"/appInfos/{info['id']}", {"data": {"type": "appInfos", "id": info["id"], "relationships": rel}})
        print("  kategori:", meta.get("primaryCategory"), "/", meta.get("secondaryCategory"))


def main():
    meta = json.loads(Path("docs/appstore/metadata.json").read_text())
    app = find_app(os.environ.get("BUNDLE_ID", "akin.ai2"))
    print("Uygulama:", app)
    # Günlük herkese açık: ad yazma, yalnız benzer konulu başka uygulama var mı bak (4.3 yanıtındaki cümle doğru kalsın)
    others = [a["attributes"]["name"].lower() for a in call("GET", "/apps", params={"limit": 50})["data"] if a["id"] != app]
    print("Aynı konuda başka uygulama:", sum(any(w in n for w in ("ezan", "namaz", "vakit", "kıble", "ramazan", "prayer", "quran", "kur")) for n in others))
    ver = find_version(app, os.environ.get("VERSION", "1.0.1"))
    print("Sürüm:", ver)
    vlocs = texts(app, ver, meta)
    categories(app, meta)
    if os.environ.get("SKIP_SHOTS") != "1":
        screenshots(vlocs, Path(os.environ.get("SHOTS", "docs/appstore/framed")))
    review_notes(ver, meta["reviewNotesWithReply"])
    attach_build(app, ver, os.environ.get("BUILD", ""))
    print("Bitti. İncelemeye GÖNDERİLMEDİ.")


if __name__ == "__main__":
    main()
