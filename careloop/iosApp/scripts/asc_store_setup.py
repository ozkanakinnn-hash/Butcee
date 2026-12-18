#!/usr/bin/env python3
"""CareLoop: App Store Connect mağaza bilgileri (yalnız Türkçe), ekran görüntüleri, yapı bağlama ve TestFlight iç test grubu.
İncelemeye GÖNDERMEZ. Yaş derecelendirmesi ve App Privacy anketi kullanıcıya bırakılır.

Ortam: ASC_KEY_ID, ASC_ISSUER_ID, KEY_PATH, BUNDLE_ID, META (json), SHOTS_DIR (png klasörü), VERSION (ör. 1.0.0)
"""
import glob, hashlib, json, os, sys, time, urllib.error, urllib.request
import jwt

API = "https://api.appstoreconnect.apple.com/v1"


def token():
    now = int(time.time())
    return jwt.encode({"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 1100, "aud": "appstoreconnect-v1"},
                      open(os.environ["KEY_PATH"]).read(), algorithm="ES256",
                      headers={"kid": os.environ["ASC_KEY_ID"], "typ": "JWT"})


def call(method, path, body=None, ok_fail=False):
    req = urllib.request.Request(path if path.startswith("http") else API + path, method=method,
                                 data=json.dumps(body).encode() if body is not None else None,
                                 headers={"Authorization": "Bearer " + token(), "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req) as r:
            data = r.read()
            return json.loads(data) if data else {}
    except urllib.error.HTTPError as e:
        msg = f"API hatası {e.code} ({method} {path}): {e.read().decode(errors='replace')[:6000]}"
        if ok_fail:
            print("UYARI:", msg); return None
        sys.exit(msg)


def patch(kind, id_, attrs):
    return call("PATCH", f"/{kind}/{id_}", {"data": {"type": kind, "id": id_, "attributes": attrs}})


def upload(set_id, path):
    data = open(path, "rb").read()
    res = call("POST", "/appScreenshots", {"data": {"type": "appScreenshots",
               "attributes": {"fileName": os.path.basename(path), "fileSize": len(data)},
               "relationships": {"appScreenshotSet": {"data": {"type": "appScreenshotSets", "id": set_id}}}}})["data"]
    for op in res["attributes"]["uploadOperations"]:
        chunk = data[op["offset"]:op["offset"] + op["length"]]
        r = urllib.request.Request(op["url"], method=op["method"], data=chunk,
                                   headers={h["name"]: h["value"] for h in op.get("requestHeaders", [])})
        urllib.request.urlopen(r).read()
    patch("appScreenshots", res["id"], {"uploaded": True, "sourceFileChecksum": hashlib.md5(data).hexdigest()})
    return res["id"]


def set_screens(loc_id, files):
    sets = call("GET", f"/appStoreVersionLocalizations/{loc_id}/appScreenshotSets")["data"]
    s = next((x for x in sets if x["attributes"]["screenshotDisplayType"] == "APP_IPHONE_67"), None)
    if not s:
        s = call("POST", "/appScreenshotSets", {"data": {"type": "appScreenshotSets",
                 "attributes": {"screenshotDisplayType": "APP_IPHONE_67"},
                 "relationships": {"appStoreVersionLocalization": {"data": {"type": "appStoreVersionLocalizations", "id": loc_id}}}}})["data"]
    for o in call("GET", f"/appScreenshotSets/{s['id']}/appScreenshots")["data"]:
        call("DELETE", f"/appScreenshots/{o['id']}")
    return [upload(s["id"], f) for f in files]


def upload_locales(ldir, info, ver, locs, is_update):
    info_locs = {l["attributes"]["locale"]: l for l in call("GET", f"/appInfos/{info['id']}/appInfoLocalizations")["data"]}
    ver_locs = {l["attributes"]["locale"]: l for l in locs}
    all_ids = []
    for mf in sorted(glob.glob(os.path.join(ldir, "metadata_*.json"))):
        loc = os.path.basename(mf)[len("metadata_"):-5]
        m = json.load(open(mf))
        ia = {"name": m["name"], "subtitle": m["subtitle"], "privacyPolicyUrl": m["privacyPolicyUrl"]}
        if loc in info_locs:
            r = call("PATCH", f"/appInfoLocalizations/{info_locs[loc]['id']}", {"data": {"type": "appInfoLocalizations", "id": info_locs[loc]["id"], "attributes": ia}}, ok_fail=True)
        else:
            r = call("POST", "/appInfoLocalizations", {"data": {"type": "appInfoLocalizations", "attributes": dict(ia, locale=loc),
                     "relationships": {"appInfo": {"data": {"type": "appInfos", "id": info["id"]}}}}}, ok_fail=True)
        if r is None:  # ad başka uygulamada kullanılıyorsa sade "CareLoop" + dil eki dene
            ia["name"] = "CareLoop " + m["subtitle"][: 30 - 9]
            if loc in info_locs:
                call("PATCH", f"/appInfoLocalizations/{info_locs[loc]['id']}", {"data": {"type": "appInfoLocalizations", "id": info_locs[loc]["id"], "attributes": ia}}, ok_fail=True)
            else:
                call("POST", "/appInfoLocalizations", {"data": {"type": "appInfoLocalizations", "attributes": dict(ia, locale=loc),
                     "relationships": {"appInfo": {"data": {"type": "appInfos", "id": info["id"]}}}}}, ok_fail=True)
        va = {k: m[k] for k in ("description", "keywords", "promotionalText", "supportUrl", "marketingUrl")}
        if is_update and m.get("whatsNew"):
            va["whatsNew"] = m["whatsNew"]
        if loc in ver_locs:
            vl = ver_locs[loc]
            call("PATCH", f"/appStoreVersionLocalizations/{vl['id']}", {"data": {"type": "appStoreVersionLocalizations", "id": vl["id"], "attributes": va}}, ok_fail=True)
        else:
            vl = call("POST", "/appStoreVersionLocalizations", {"data": {"type": "appStoreVersionLocalizations", "attributes": dict(va, locale=loc),
                      "relationships": {"appStoreVersion": {"data": {"type": "appStoreVersions", "id": ver["id"]}}}}}, ok_fail=True)
            vl = vl and vl["data"]
        if not vl:
            print("Dil eklenemedi:", loc); continue
        files = sorted(glob.glob(os.path.join(ldir, loc, "*.png")))
        all_ids += set_screens(vl["id"], files)
        print("Dil yüklendi:", loc, len(files), "görsel")
    for _ in range(60):
        st = [(call("GET", f"/appScreenshots/{i}")["data"]["attributes"].get("assetDeliveryState") or {}).get("state") for i in all_ids]
        if all(x in ("COMPLETE", "FAILED") for x in st):
            break
        time.sleep(5)
    print("Diğer dillerin görselleri:", {x: st.count(x) for x in set(st)} if all_ids else "yok")


def main():
    meta = json.load(open(os.environ["META"]))
    vs = os.environ["VERSION"]
    app = call("GET", f"/apps?filter[bundleId]={os.environ['BUNDLE_ID']}")["data"]
    if not app:
        sys.exit("Uygulama kaydı yok")
    app_id = app[0]["id"]; print("Uygulama:", app[0]["attributes"]["name"], app[0]["attributes"]["primaryLocale"])

    # 0) Yayındaki sürümden sonra yeni sürüm gerekiyorsa önce onu aç (uygulama bilgisi ancak o zaman düzenlenir)
    vlist = call("GET", f"/apps/{app_id}/appStoreVersions?filter[platform]=IOS&limit=10")["data"]
    editable = [v for v in vlist if v["attributes"].get("appStoreState") in
                ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED")]
    if not editable and vs not in [v["attributes"]["versionString"] for v in vlist]:
        call("POST", "/appStoreVersions", {"data": {"type": "appStoreVersions",
             "attributes": {"versionString": vs, "platform": "IOS", "releaseType": "AFTER_APPROVAL"},
             "relationships": {"app": {"data": {"type": "apps", "id": app_id}}}}})
        print("Yeni sürüm oluşturuldu:", vs)

    # 1) Uygulama bilgisi: alt başlık, gizlilik adresi, kategori
    infos = call("GET", f"/apps/{app_id}/appInfos")["data"]
    info = next((i for i in infos if i["attributes"].get("appStoreState") in
                 ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED", None)), infos[0])
    for loc in call("GET", f"/appInfos/{info['id']}/appInfoLocalizations")["data"]:
        if loc["attributes"]["locale"].startswith("tr"):
            call("PATCH", f"/appInfoLocalizations/{loc['id']}", {"data": {"type": "appInfoLocalizations", "id": loc["id"],
                 "attributes": {"subtitle": meta["subtitle"], "privacyPolicyUrl": meta["privacyPolicyUrl"]}}}, ok_fail=True)
            print("Alt başlık ve gizlilik adresi yazıldı")
    call("PATCH", f"/appInfos/{info['id']}", {"data": {"type": "appInfos", "id": info["id"], "relationships": {
        "primaryCategory": {"data": {"type": "appCategories", "id": "MEDICAL"}},
        "secondaryCategory": {"data": {"type": "appCategories", "id": "HEALTH_AND_FITNESS"}}}}}, ok_fail=True)

    # 2) Sürüm (ilk kayıtta 1.0 gelir; yapı sürümüyle eşleşmesi için VERSION yapılır)
    versions = call("GET", f"/apps/{app_id}/appStoreVersions?filter[platform]=IOS&limit=10")["data"]
    ver = next((v for v in versions if v["attributes"].get("appStoreState") in
                ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED")), None)
    if not ver:
        live = [v["attributes"]["versionString"] for v in versions]
        if vs in live:
            sys.exit(f"{vs} zaten yayında/incelemede; yeni sürüm için RELEASE_VERSION artırılmalı")
        ver = call("POST", "/appStoreVersions", {"data": {"type": "appStoreVersions",
                   "attributes": {"versionString": vs, "platform": "IOS", "releaseType": "AFTER_APPROVAL"},
                   "relationships": {"app": {"data": {"type": "apps", "id": app_id}}}}})["data"]
        print("Yeni sürüm oluşturuldu:", vs)
        infos = call("GET", f"/apps/{app_id}/appInfos")["data"]
        info = next((i for i in infos if i["attributes"].get("appStoreState") in
                     ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED", None)), info)
    if ver["attributes"]["versionString"] != vs:
        patch("appStoreVersions", ver["id"], {"versionString": vs})
    patch("appStoreVersions", ver["id"], {"copyright": meta["copyright"]})
    print("Sürüm:", vs)

    # 3) Türkçe sürüm metinleri
    locs = call("GET", f"/appStoreVersions/{ver['id']}/appStoreVersionLocalizations")["data"]
    tr = next((l for l in locs if l["attributes"]["locale"].startswith("tr")), None)
    attrs = {k: meta[k] for k in ("description", "keywords", "promotionalText", "supportUrl", "marketingUrl")}
    is_update = any(v["attributes"].get("appStoreState") in ("READY_FOR_SALE", "REPLACED_WITH_NEW_VERSION") for v in versions)
    if is_update and meta.get("whatsNew"):
        attrs["whatsNew"] = meta["whatsNew"]
    if tr:
        patch("appStoreVersionLocalizations", tr["id"], attrs)
    else:
        tr = call("POST", "/appStoreVersionLocalizations", {"data": {"type": "appStoreVersionLocalizations",
                  "attributes": dict(attrs, locale="tr"),
                  "relationships": {"appStoreVersion": {"data": {"type": "appStoreVersions", "id": ver["id"]}}}}})["data"]
    print("Türkçe açıklama yazıldı")

    # 4) Ekran görüntüleri (6,9" = APP_IPHONE_67)
    files = sorted(glob.glob(os.path.join(os.environ["SHOTS_DIR"], "*.png")))
    sets = call("GET", f"/appStoreVersionLocalizations/{tr['id']}/appScreenshotSets")["data"]
    s = next((x for x in sets if x["attributes"]["screenshotDisplayType"] == "APP_IPHONE_67"), None)
    if not s:
        s = call("POST", "/appScreenshotSets", {"data": {"type": "appScreenshotSets",
                 "attributes": {"screenshotDisplayType": "APP_IPHONE_67"},
                 "relationships": {"appStoreVersionLocalization": {"data": {"type": "appStoreVersionLocalizations", "id": tr["id"]}}}}})["data"]
    for o in call("GET", f"/appScreenshotSets/{s['id']}/appScreenshots")["data"]:
        call("DELETE", f"/appScreenshots/{o['id']}")
    ids = [upload(s["id"], f) for f in files]
    for _ in range(40):
        st = [(call("GET", f"/appScreenshots/{i}")["data"]["attributes"].get("assetDeliveryState") or {}).get("state") for i in ids]
        if all(x in ("COMPLETE", "FAILED") for x in st):
            break
        time.sleep(5)
    print("Ekran görüntüleri:", st)

    # 4b) Diğer diller (LOCALES_DIR/metadata_<locale>.json + LOCALES_DIR/<locale>/*.png)
    ldir = os.environ.get("LOCALES_DIR")
    if ldir and os.path.isdir(ldir):
        upload_locales(ldir, info, ver, locs, is_update)

    # 5) İnceleme notu (iletişim bilgileri kullanıcıya bırakılır)
    det = call("GET", f"/appStoreVersions/{ver['id']}/appStoreReviewDetail").get("data")
    rattrs = {"notes": meta["reviewNotes"], "demoAccountRequired": False}
    if det:
        call("PATCH", f"/appStoreReviewDetails/{det['id']}", {"data": {"type": "appStoreReviewDetails", "id": det["id"], "attributes": rattrs}}, ok_fail=True)
    else:
        call("POST", "/appStoreReviewDetails", {"data": {"type": "appStoreReviewDetails", "attributes": rattrs,
             "relationships": {"appStoreVersion": {"data": {"type": "appStoreVersions", "id": ver["id"]}}}}}, ok_fail=True)
    print("İnceleme notu adımı bitti (iletişim bilgisi yoksa Apple reddeder; kullanıcı App Review Information bölümünü doldurur)")

    # 6) Yapıyı bekle, şifreleme beyanı, sürüme bağla
    best = None
    for _ in range(60):
        b = call("GET", f"/builds?filter[app]={app_id}&filter[preReleaseVersion.version]={vs}&sort=-uploadedDate&limit=1")["data"]
        if b:
            st = b[0]["attributes"].get("processingState"); print("Yapı", b[0]["attributes"]["version"], st)
            if st == "VALID":
                best = b[0]; break
            if st in ("FAILED", "INVALID"):
                sys.exit("Yapı işlenemedi")
        else:
            print("Yapı henüz görünmüyor…")
        time.sleep(60)
    if not best:
        sys.exit("Yapı 60 dakikada işlenmedi")
    if best["attributes"].get("usesNonExemptEncryption") is None:
        patch("builds", best["id"], {"usesNonExemptEncryption": False})
    call("PATCH", f"/appStoreVersions/{ver['id']}/relationships/build", {"data": {"type": "builds", "id": best["id"]}}, ok_fail=True)
    print("Sürüme bağlanan yapı:", best["attributes"]["version"])

    # 7) TestFlight iç test grubu + hesap sahibi test kullanıcısı
    groups = call("GET", f"/apps/{app_id}/betaGroups")["data"]
    g = next((x for x in groups if x["attributes"]["name"] == "Ekip"), None)
    if not g:
        g = call("POST", "/betaGroups", {"data": {"type": "betaGroups", "attributes": {"name": "Ekip", "isInternalGroup": True,
                 "hasAccessToAllBuilds": True},
                 "relationships": {"app": {"data": {"type": "apps", "id": app_id}}}}}, ok_fail=True)
        g = g and g["data"]
    if g:
        users = call("GET", "/users?limit=50", ok_fail=True) or {"data": []}
        for u in users["data"]:
            a = u["attributes"]
            if "ACCOUNT_HOLDER" in a.get("roles", []) or "ADMIN" in a.get("roles", []):
                call("POST", "/betaTesters", {"data": {"type": "betaTesters", "attributes": {
                     "email": a["username"], "firstName": a.get("firstName", ""), "lastName": a.get("lastName", "")},
                     "relationships": {"betaGroups": {"data": [{"type": "betaGroups", "id": g["id"]}]}}}}, ok_fail=True)
                print("TestFlight test kullanıcısı eklendi (hesap sahibi)")
                break
    print("Bitti. İncelemeye gönderilmedi.")


if __name__ == "__main__":
    main()
