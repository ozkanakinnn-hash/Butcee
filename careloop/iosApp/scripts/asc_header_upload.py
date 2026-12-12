#!/usr/bin/env python3
"""CareLoop: ürün sayfası Header (3840×1646) ve Search Results (1920×1280) görsellerini App Asset Library ile
sürümün Türkçe sayfasına yerleştirir. İncelemeye göndermez.
Ortam: ASC_KEY_ID, ASC_ISSUER_ID, KEY_PATH, BUNDLE_ID, HEADER_PNG, SEARCH_PNG
"""
import hashlib, json, os, sys, time, urllib.error, urllib.request
import jwt

API = "https://api.appstoreconnect.apple.com"


def token():
    now = int(time.time())
    return jwt.encode({"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 1100, "aud": "appstoreconnect-v1"},
                      open(os.environ["KEY_PATH"]).read(), algorithm="ES256", headers={"kid": os.environ["ASC_KEY_ID"], "typ": "JWT"})


def call(method, path, body=None, soft=False):
    req = urllib.request.Request(API + path, method=method, data=json.dumps(body).encode() if body is not None else None,
                                 headers={"Authorization": "Bearer " + token(), "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req) as r:
            d = r.read(); return json.loads(d) if d else {}
    except urllib.error.HTTPError as e:
        msg = f"API {e.code} {method} {path}: {e.read().decode(errors='replace')[:1500]}"
        if soft:
            print("  ", msg); return None
        sys.exit(msg)


def library_id(app_id):
    for p in (f"/v1/apps/{app_id}/appAssetLibrary", f"/v1/apps/{app_id}/assetLibrary",
              f"/v1/apps/{app_id}?include=appAssetLibrary", f"/v1/apps/{app_id}?include=assetLibrary"):
        r = call("GET", p, soft=True)
        if not r:
            continue
        d = r.get("data")
        if isinstance(d, dict) and d.get("type") == "appAssetLibraries":
            return d["id"]
        for inc in r.get("included", []):
            if inc["type"] == "appAssetLibraries":
                return inc["id"]
        rel = (d or {}).get("relationships", {}) if isinstance(d, dict) else {}
        for k in ("appAssetLibrary", "assetLibrary"):
            x = (rel.get(k) or {}).get("data")
            if x:
                return x["id"]
    sys.exit("Uygulamanın Asset Library kimliği bulunamadı")


def upload_image(lib, path, ref):
    data = open(path, "rb").read()
    res = None
    for cat in ("CREATIVE_ASSETS", "CREATIVE_ASSET", "PRODUCT_PAGE"):
        res = call("POST", "/v1/appAssetLibraryImages", {"data": {"type": "appAssetLibraryImages",
                   "attributes": {"category": cat, "fileName": os.path.basename(path), "fileSize": len(data), "referenceName": ref},
                   "relationships": {"assetLibrary": {"data": {"type": "appAssetLibraries", "id": lib}}}}}, soft=True)
        if res:
            print("  kategori:", cat); break
    if not res:
        sys.exit("Görsel kaydı oluşturulamadı")
    img = res["data"]
    for op in img["attributes"].get("uploadOperations") or []:
        chunk = data[op["offset"]:op["offset"] + op["length"]]
        r = urllib.request.Request(op["url"], method=op["method"], data=chunk,
                                   headers={h["name"]: h["value"] for h in op.get("requestHeaders", [])})
        urllib.request.urlopen(r).read()
    call("PATCH", f"/v1/appAssetLibraryImages/{img['id']}", {"data": {"type": "appAssetLibraryImages", "id": img["id"],
         "attributes": {"uploaded": True}}})
    for _ in range(40):
        a = call("GET", f"/v1/appAssetLibraryImages/{img['id']}")["data"]["attributes"]
        st = (a.get("assetDeliveryState") or {}).get("state")
        if st in ("COMPLETE", "FAILED", None):
            break
        time.sleep(5)
    print("  yükleme durumu:", st, (a.get("assetDeliveryState") or {}).get("errors"))
    if st == "FAILED":
        sys.exit("Görsel işlenemedi")
    return img["id"]


def main():
    app = call("GET", f"/v1/apps?filter[bundleId]={os.environ['BUNDLE_ID']}")["data"][0]
    versions = call("GET", f"/v1/apps/{app['id']}/appStoreVersions?filter[platform]=IOS&limit=10")["data"]
    ver = next(v for v in versions if v["attributes"].get("appStoreState") in
               ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED"))
    loc = next(l for l in call("GET", f"/v1/appStoreVersions/{ver['id']}/appStoreVersionLocalizations")["data"]
               if l["attributes"]["locale"].startswith("tr"))
    lib = library_id(app["id"]); print("Asset Library:", lib)
    for kind, env, ref in (("PRODUCT_PAGE_HEADER_ASSET", "HEADER_PNG", "CareLoop header TR"),
                           ("APP_STORE_SEARCH_RESULTS_ASSET", "SEARCH_PNG", "CareLoop search TR")):
        print(kind)
        img = upload_image(lib, os.environ[env], ref)
        ok = call("POST", "/v1/appAssetLibraryPlacements", {"data": {"type": "appAssetLibraryPlacements",
                  "attributes": {"placementType": kind, "placementGroup": "DEFAULT_PROFILE"},
                  "relationships": {"image": {"data": {"type": "appAssetLibraryImages", "id": img}},
                                    "appStoreVersionLocalization": {"data": {"type": "appStoreVersionLocalizations", "id": loc["id"]}}}}}, soft=True)
        print("  yerleştirildi" if ok else "  yerleştirilemedi (yukarıdaki hata)")
    print("Bitti. İncelemeye gönderilmedi.")


if __name__ == "__main__":
    main()
