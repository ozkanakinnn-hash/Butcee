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
        msg = f"API hatası {e.code} ({method} {path}): {e.read().decode(errors='replace')[:1200]}"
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


def main():
    meta = json.load(open(os.environ["META"]))
    vs = os.environ["VERSION"]
    app = call("GET", f"/apps?filter[bundleId]={os.environ['BUNDLE_ID']}")["data"]
    if not app:
        sys.exit("Uygulama kaydı yok")
    app_id = app[0]["id"]; print("Uygulama:", app[0]["attributes"]["name"], app[0]["attributes"]["primaryLocale"])

    # 1) Uygulama bilgisi: alt başlık, gizlilik adresi, kategori
    infos = call("GET", f"/apps/{app_id}/appInfos")["data"]
    info = next((i for i in infos if i["attributes"].get("appStoreState") in
                 ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED", None)), infos[0])
    for loc in call("GET", f"/appInfos/{info['id']}/appInfoLocalizations")["data"]:
        if loc["attributes"]["locale"].startswith("tr"):
            patch("appInfoLocalizations", loc["id"], {"subtitle": meta["subtitle"], "privacyPolicyUrl": meta["privacyPolicyUrl"]})
            print("Alt başlık ve gizlilik adresi yazıldı")
    call("PATCH", f"/appInfos/{info['id']}", {"data": {"type": "appInfos", "id": info["id"], "relationships": {
        "primaryCategory": {"data": {"type": "appCategories", "id": "MEDICAL"}},
        "secondaryCategory": {"data": {"type": "appCategories", "id": "HEALTH_AND_FITNESS"}}}}}, ok_fail=True)

    # 2) Sürüm (ilk kayıtta 1.0 gelir; yapı sürümüyle eşleşmesi için VERSION yapılır)
    versions = call("GET", f"/apps/{app_id}/appStoreVersions?filter[platform]=IOS&limit=10")["data"]
    ver = next((v for v in versions if v["attributes"].get("appStoreState") in
                ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED")), None)
    if not ver:
        sys.exit("Düzenlenebilir sürüm yok")
    if ver["attributes"]["versionString"] != vs:
        patch("appStoreVersions", ver["id"], {"versionString": vs})
    patch("appStoreVersions", ver["id"], {"copyright": meta["copyright"]})
    print("Sürüm:", vs)

    # 3) Türkçe sürüm metinleri
    locs = call("GET", f"/appStoreVersions/{ver['id']}/appStoreVersionLocalizations")["data"]
    tr = next((l for l in locs if l["attributes"]["locale"].startswith("tr")), None)
    attrs = {k: meta[k] for k in ("description", "keywords", "promotionalText", "supportUrl", "marketingUrl")}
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
