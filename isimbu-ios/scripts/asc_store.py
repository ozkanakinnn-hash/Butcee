#!/usr/bin/env python3
"""İşimBu: App Store Connect kayıtları (abonelikler, sürüm, inceleme) — API ile, tekrar çalıştırılabilir.

Komutlar (isimbu-ios/asc/COMMAND dosyasındaki satır):
  status                       → grup/abonelik/sürüm/yapı durumunu yazar
  subs                         → abonelik grubu, 2 abonelik, yerelleştirme, fiyat, erişilebilirlik, yıllıkta 7 gün deneme
  shots <klasör>               → abonelik inceleme ekran görüntüsü (paywall.png) yükler
  release <sürüm> <yapı no>    → sürüm + metinler + yapı + inceleme notu + abonelikler → incelemeye gönderir

Ortam: ASC_KEY_ID, ASC_ISSUER_ID, KEY_PATH. Gizli değer yazdırılmaz.
"""
import hashlib, json, os, sys, time, urllib.error, urllib.parse, urllib.request

import jwt  # PyJWT

API = "https://api.appstoreconnect.apple.com"
APP_ID = "6843996854"
GROUP_REF = "İşimBu Pro"
SUBS = [
    # productId, ad, süre, seviye, ABD fiyatı, TR fiyatı
    ("siparis_defteri_pro_yearly", "Pro Yearly", "ONE_YEAR", 1, "34.99", "1399"),
    ("siparis_defteri_pro_monthly", "Pro Monthly", "ONE_MONTH", 2, "4.99", "149.99"),
]
LOC = {
    "tr": {
        "group": "İşimBu Pro",
        "siparis_defteri_pro_monthly": ("Pro Aylık", "Sınırsız sipariş ve ürün şablonu, CSV dışa aktarma."),
        "siparis_defteri_pro_yearly": ("Pro Yıllık", "Sınırsız sipariş ve şablon, CSV. 7 gün ücretsiz deneme."),
    },
    "en-US": {
        "group": "MyBiz Pro",
        "siparis_defteri_pro_monthly": ("Pro Monthly", "Unlimited orders and product templates, CSV export."),
        "siparis_defteri_pro_yearly": ("Pro Yearly", "Unlimited orders and templates, CSV. 7-day free trial."),
    },
}
EXCLUDED_TERRITORIES = {"CHN"}  # Çin anakarası ayrı izin istiyor; uygulama da orada satışta değil


def token():
    now = int(time.time())
    return jwt.encode({"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 1100, "aud": "appstoreconnect-v1"},
                      open(os.environ["KEY_PATH"]).read(), algorithm="ES256",
                      headers={"kid": os.environ["ASC_KEY_ID"], "typ": "JWT"})


def call(method, path, body=None, ok_codes=(), quiet=False):
    url = path if path.startswith("http") else API + path
    req = urllib.request.Request(url, method=method, data=json.dumps(body).encode() if body is not None else None,
                                 headers={"Authorization": "Bearer " + token(), "Content-Type": "application/json"})
    for attempt in range(4):
        try:
            with urllib.request.urlopen(req) as r:
                data = r.read()
                return json.loads(data) if data else {}
        except urllib.error.HTTPError as e:
            msg = e.read().decode(errors="replace")
            if e.code == 429 or e.code >= 500:
                time.sleep(5 * (attempt + 1)); continue
            if e.code in ok_codes:
                if not quiet: print(f"  (geçildi {e.code}: {msg[:900]})")
                return None
            raise SystemExit(f"API hatası {e.code} ({method} {path}): {msg}")
    raise SystemExit(f"API yanıt vermedi ({method} {path})")


def get_all(path):
    out, url = [], path
    while url:
        r = call("GET", url)
        out += r.get("data", [])
        url = r.get("links", {}).get("next")
    return out


def rel(type_, id_):
    return {"data": {"type": type_, "id": id_}}


# ---------------------------------------------------------------- status
def status():
    print("== Abonelik grupları")
    for g in get_all(f"/v1/apps/{APP_ID}/subscriptionGroups?limit=50"):
        print(" ", g["id"], g["attributes"]["referenceName"])
        for s in get_all(f"/v1/subscriptionGroups/{g['id']}/subscriptions?limit=50"):
            a = s["attributes"]
            print("   ", s["id"], a.get("productId"), a.get("state"), a.get("subscriptionPeriod"))
    print("== Sürümler")
    for v in get_all(f"/v1/apps/{APP_ID}/appStoreVersions?limit=10"):
        a = v["attributes"]
        print(" ", v["id"], a["versionString"], a.get("appStoreState") or a.get("appVersionState"))
    print("== Son yapılar")
    r = call("GET", f"/v1/builds?filter[app]={APP_ID}&sort=-uploadedDate&limit=6&include=preReleaseVersion")
    pre = {i["id"]: i["attributes"]["version"] for i in r.get("included", [])}
    for b in r["data"]:
        a = b["attributes"]
        pv = pre.get(b["relationships"]["preReleaseVersion"]["data"]["id"], "?")
        print(" ", b["id"], pv, a["version"], a["processingState"])


# ---------------------------------------------------------------- subs
def ensure_group():
    for g in get_all(f"/v1/apps/{APP_ID}/subscriptionGroups?limit=50"):
        if g["attributes"]["referenceName"] == GROUP_REF:
            return g["id"]
    r = call("POST", "/v1/subscriptionGroups", {"data": {"type": "subscriptionGroups",
             "attributes": {"referenceName": GROUP_REF}, "relationships": {"app": rel("apps", APP_ID)}}})
    print("grup oluşturuldu")
    return r["data"]["id"]


def ensure_group_locs(gid):
    have = {l["attributes"]["locale"] for l in get_all(f"/v1/subscriptionGroups/{gid}/subscriptionGroupLocalizations?limit=50")}
    for loc, t in LOC.items():
        if loc in have: continue
        call("POST", "/v1/subscriptionGroupLocalizations", {"data": {"type": "subscriptionGroupLocalizations",
             "attributes": {"name": t["group"], "locale": loc},
             "relationships": {"subscriptionGroup": rel("subscriptionGroups", gid)}}})
        print("grup yerelleştirmesi:", loc)


def ensure_sub(gid, pid, name, period, level):
    for s in get_all(f"/v1/subscriptionGroups/{gid}/subscriptions?limit=50"):
        if s["attributes"]["productId"] == pid:
            return s["id"]
    r = call("POST", "/v1/subscriptions", {"data": {"type": "subscriptions", "attributes": {
        "name": name, "productId": pid, "subscriptionPeriod": period, "familySharable": False, "groupLevel": level,
        "reviewNote": "Unlocks unlimited active orders (free: 15) and product templates (free: 3) plus CSV export. "
                      "Paywall: Settings > MyBiz Pro, or tap + when 15 active orders exist."},
        "relationships": {"group": rel("subscriptionGroups", gid)}}})
    print("abonelik oluşturuldu:", pid)
    return r["data"]["id"]


def ensure_sub_locs(sid, pid):
    have = {l["attributes"]["locale"] for l in get_all(f"/v1/subscriptions/{sid}/subscriptionLocalizations?limit=50")}
    for loc, t in LOC.items():
        if loc in have: continue
        n, d = t[pid]
        call("POST", "/v1/subscriptionLocalizations", {"data": {"type": "subscriptionLocalizations",
             "attributes": {"name": n, "description": d, "locale": loc},
             "relationships": {"subscription": rel("subscriptions", sid)}}})
        print("  yerelleştirme:", pid, loc)


def territories():
    return [t["id"] for t in get_all("/v1/territories?limit=200")]


def find_point(sid, territory, price):
    for p in get_all(f"/v1/subscriptions/{sid}/pricePoints?filter[territory]={territory}&limit=200"):
        if abs(float(p["attributes"]["customerPrice"]) - float(price)) < 0.001:
            return p["id"]
    raise SystemExit(f"{territory} için {price} fiyat noktası bulunamadı")


def set_price(pid, territory, price):
    """Tek ülkenin fiyatını değiştirir (ör. set_price siparis_defteri_pro_yearly TUR 1399)."""
    gid = ensure_group()
    sid = next(s["id"] for s in get_all(f"/v1/subscriptionGroups/{gid}/subscriptions?limit=50")
               if s["attributes"]["productId"] == pid)
    pts = get_all(f"/v1/subscriptions/{sid}/pricePoints?filter[territory]={territory}&limit=200")
    near = sorted(pts, key=lambda p: abs(float(p["attributes"]["customerPrice"]) - float(price)))[:3]
    print("  en yakın fiyat noktaları:", [p["attributes"]["customerPrice"] for p in near])
    point = near[0]
    for old in get_all(f"/v1/subscriptions/{sid}/prices?filter[territory]={territory}&limit=50"):
        call("DELETE", f"/v1/subscriptionPrices/{old['id']}", ok_codes=(403, 404, 409))
    call("POST", "/v1/subscriptionPrices", {"data": {"type": "subscriptionPrices",
         "attributes": {"preserveCurrentPrice": False},
         "relationships": {"subscription": rel("subscriptions", sid),
                           "subscriptionPricePoint": rel("subscriptionPricePoints", point["id"]),
                           "territory": rel("territories", territory)}}}, ok_codes=(409,))
    cur = get_all(f"/v1/subscriptions/{sid}/prices?filter[territory]={territory}&include=subscriptionPricePoint&limit=50")
    print(f"  {pid} {territory} fiyat kayıtları: {len(cur)}; seçilen {point['attributes']['customerPrice']}")


def ensure_prices(sid, pid, usd, try_):
    existing = call("GET", f"/v1/subscriptions/{sid}/prices?limit=1")
    if existing.get("data"):
        print("  fiyatlar zaten var:", pid); return
    usa = find_point(sid, "USA", usd)
    eq = get_all(f"/v1/subscriptionPricePoints/{usa}/equalizations?limit=200&include=territory")
    points = {"USA": usa}
    for p in eq:
        t = p["relationships"]["territory"]["data"]["id"]
        points[t] = p["id"]
    points["TUR"] = find_point(sid, "TUR", try_)
    n = 0
    for t, point in sorted(points.items()):
        if t in EXCLUDED_TERRITORIES: continue
        r = call("POST", "/v1/subscriptionPrices", {"data": {"type": "subscriptionPrices",
                 "attributes": {"preserveCurrentPrice": False},
                 "relationships": {"subscription": rel("subscriptions", sid),
                                   "subscriptionPricePoint": rel("subscriptionPricePoints", point),
                                   "territory": rel("territories", t)}}}, ok_codes=(409,), quiet=n > 0 or t != "AFG")
        n += r is not None
        if r is None and t == "AFG": print("  (ilk fiyat hatası yukarıda)")
    print(f"  fiyat: {pid} {n} ülke (ABD {usd} $, TR {try_} ₺)")


def ensure_availability(sid, pid, terr):
    r = call("GET", f"/v1/subscriptions/{sid}/subscriptionAvailability", ok_codes=(404,), quiet=True)
    if r and r.get("data"):
        print("  erişilebilirlik zaten var:", pid); return
    avail = [{"type": "territories", "id": t} for t in terr if t not in EXCLUDED_TERRITORIES]
    call("POST", "/v1/subscriptionAvailabilities", {"data": {"type": "subscriptionAvailabilities",
         "attributes": {"availableInNewTerritories": True},
         "relationships": {"subscription": rel("subscriptions", sid), "availableTerritories": {"data": avail}}}})
    print(f"  erişilebilirlik: {pid} {len(avail)} ülke")


def ensure_trial(sid, pid, terr):
    have = get_all(f"/v1/subscriptions/{sid}/introductoryOffers?limit=200&include=territory")
    done = {o["relationships"]["territory"]["data"]["id"] for o in have if o.get("relationships", {}).get("territory", {}).get("data")}
    n = 0
    for t in terr:
        if t in EXCLUDED_TERRITORIES or t in done: continue
        r = call("POST", "/v1/subscriptionIntroductoryOffers", {"data": {"type": "subscriptionIntroductoryOffers",
                 "attributes": {"duration": "ONE_WEEK", "offerMode": "FREE_TRIAL", "numberOfPeriods": 1},
                 "relationships": {"subscription": rel("subscriptions", sid), "territory": rel("territories", t)}}},
                 ok_codes=(409,), quiet=True)
        n += r is not None
    print(f"  deneme: {pid} 7 gün ücretsiz, {n} yeni ülke")


def subs():
    gid = ensure_group()
    ensure_group_locs(gid)
    terr = territories()
    for pid, name, period, level, usd, try_ in SUBS:
        sid = ensure_sub(gid, pid, name, period, level)
        ensure_sub_locs(sid, pid)
        ensure_prices(sid, pid, usd, try_)
        ensure_availability(sid, pid, terr)
        if period == "ONE_YEAR":
            ensure_trial(sid, pid, terr)
    status()


# ---------------------------------------------------------------- shots
def upload_asset(create_path, type_, rel_name, rel_type, rel_id, path):
    data = open(path, "rb").read()
    r = call("POST", create_path, {"data": {"type": type_, "attributes": {"fileName": os.path.basename(path), "fileSize": len(data)},
             "relationships": {rel_name: rel(rel_type, rel_id)}}})
    aid = r["data"]["id"]
    for op in r["data"]["attributes"]["uploadOperations"]:
        chunk = data[op["offset"]:op["offset"] + op["length"]]
        req = urllib.request.Request(op["url"], method=op["method"], data=chunk,
                                     headers={h["name"]: h["value"] for h in op.get("requestHeaders", [])})
        urllib.request.urlopen(req).read()
    call("PATCH", f"{create_path}/{aid}", {"data": {"type": type_, "id": aid,
         "attributes": {"uploaded": True, "sourceFileChecksum": hashlib.md5(data).hexdigest()}}})
    return aid


def shots(folder):
    gid = ensure_group()
    for s in get_all(f"/v1/subscriptionGroups/{gid}/subscriptions?limit=50"):
        sid = s["id"]
        cur = call("GET", f"/v1/subscriptions/{sid}/appStoreReviewScreenshot", ok_codes=(404,), quiet=True)
        if cur and cur.get("data"):
            call("DELETE", f"/v1/subscriptionAppStoreReviewScreenshots/{cur['data']['id']}", ok_codes=(404, 409))
        upload_asset("/v1/subscriptionAppStoreReviewScreenshots", "subscriptionAppStoreReviewScreenshots",
                     "subscription", "subscriptions", sid, os.path.join(folder, "paywall.png"))
        print("inceleme görüntüsü yüklendi:", s["attributes"]["productId"])


# ---------------------------------------------------------------- release
WHATS_NEW = {
    "tr": "İşimBu Pro geldi: sınırsız aktif sipariş ve ürün şablonu, CSV dışa aktarma. Yıllık planda 7 gün ücretsiz deneme. "
          "Önceki sürümü kullananlara 1 ay Pro hediye. Ayrıca iPad desteği ve takvim düzeltmeleri.",
    "en-US": "MyBiz Pro is here: unlimited active orders and product templates, CSV export. 7-day free trial on the yearly plan. "
             "Existing users get 1 month of Pro as a gift. Also iPad support and calendar fixes.",
}
TERMS = {
    "tr": "\n\nİŞİMBU PRO\nÜcretsiz sürümde 15 aktif sipariş ve 3 ürün şablonu vardır. Pro aylık veya yıllık otomatik yenilenen aboneliktir; "
          "yıllık planda 7 gün ücretsiz deneme vardır. Ödeme satın alma onayında Apple hesabından alınır. Abonelik, dönem bitiminden en az "
          "24 saat önce iptal edilmezse kendiliğinden yenilenir; App Store hesap ayarlarından yönetilebilir veya iptal edilebilir.\n"
          "Kullanım Koşulları: https://www.apple.com/legal/internet-services/itunes/dev/stdeula/\n"
          "Gizlilik Politikası: https://ozkanakinnn-hash.github.io/Butcee/isimbu/privacy-policy.html",
    "en-US": "\n\nMYBIZ PRO\nThe free version includes 15 active orders and 3 product templates. Pro is an auto-renewing monthly or yearly "
             "subscription; the yearly plan includes a 7-day free trial. Payment is charged to your Apple Account at confirmation of purchase. "
             "The subscription renews automatically unless cancelled at least 24 hours before the end of the period; manage or cancel it in "
             "your App Store account settings.\n"
             "Terms of Use: https://www.apple.com/legal/internet-services/itunes/dev/stdeula/\n"
             "Privacy Policy: https://ozkanakinnn-hash.github.io/Butcee/isimbu/privacy-policy.html",
}
REVIEW_NOTES = """No login is required. All data is stored locally on the device. The app works on iPhone and iPad.

NEW IN 1.1 - MyBiz Pro (auto-renewable subscriptions in group "İşimBu Pro"): siparis_defteri_pro_monthly and siparis_defteri_pro_yearly (7-day free trial).
Free: up to 15 active orders and 3 product templates. Pro: unlimited, plus CSV export.
Paywall: Settings > MyBiz Pro (top card). It also opens when you tap + with 15 active orders, or add a 4th product template.
The paywall shows Restore Purchases, Manage Subscription, Terms of Use (Apple standard EULA) and Privacy Policy.
Users who already had data from version 1.0 receive a one-time 1-month Pro gift (no purchase needed); fresh installs do not.

Key features (unchanged from 1.0):
1. Order from a message: Orders tab > + > "Fill from message". Paste the sample message below.
2. Daily capacity: Settings > Daily capacity. The calendar marks full days; new orders suggest the next free day.
3. Customer status card: open an order > "Share status card".
4. Materials and recipes: Settings > Materials, then Settings > Product templates > Recipe.
Currency can be changed in Settings > Currency.

Sample message:
Merhaba, cumartesi saat 14:00'e 2 adet doğum günü pastası ve 12 adet kurabiye istiyorum. Tel: 0532 418 27 90 Adres: Moda Mah. Gül Sok. No: 7 Kadıköy"""


def ensure_version(vs):
    for v in get_all(f"/v1/apps/{APP_ID}/appStoreVersions?limit=20"):
        if v["attributes"]["versionString"] == vs:
            return v["id"]
    r = call("POST", "/v1/appStoreVersions", {"data": {"type": "appStoreVersions",
             "attributes": {"platform": "IOS", "versionString": vs, "releaseType": "AFTER_APPROVAL"},
             "relationships": {"app": rel("apps", APP_ID)}}})
    print("sürüm oluşturuldu:", vs)
    return r["data"]["id"]


def update_texts(vid):
    for l in get_all(f"/v1/appStoreVersions/{vid}/appStoreVersionLocalizations?limit=50"):
        loc = l["attributes"]["locale"]
        key = "tr" if loc.startswith("tr") else "en-US"
        desc = l["attributes"].get("description") or ""
        attrs = {"whatsNew": WHATS_NEW[key]}
        if "stdeula" not in desc:
            attrs["description"] = (desc.rstrip() + TERMS[key])[:4000]
        call("PATCH", f"/v1/appStoreVersionLocalizations/{l['id']}", {"data": {"type": "appStoreVersionLocalizations",
             "id": l["id"], "attributes": attrs}})
        print("metin güncellendi:", loc)


def attach_build(vid, vs, build_no):
    for i in range(30):
        r = call("GET", f"/v1/builds?filter[app]={APP_ID}&filter[version]={build_no}&filter[preReleaseVersion.version]={vs}&limit=1")
        if r["data"] and r["data"][0]["attributes"]["processingState"] == "VALID":
            bid = r["data"][0]["id"]
            call("PATCH", f"/v1/appStoreVersions/{vid}/relationships/build", {"data": {"type": "builds", "id": bid}})
            print("yapı bağlandı:", vs, build_no)
            return
        print("  yapı bekleniyor…", r["data"][0]["attributes"]["processingState"] if r["data"] else "yok")
        time.sleep(60)
    raise SystemExit("Yapı işlenmedi (30 dk)")


def review_detail(vid):
    prev = None
    for v in get_all(f"/v1/apps/{APP_ID}/appStoreVersions?limit=20"):
        if v["id"] == vid: continue
        d = call("GET", f"/v1/appStoreVersions/{v['id']}/appStoreReviewDetail", ok_codes=(404,), quiet=True)
        if d and d.get("data"): prev = d["data"]["attributes"]; break
    keys = ["contactFirstName", "contactLastName", "contactPhone", "contactEmail"]
    attrs = {k: prev.get(k) for k in keys} if prev else {}
    attrs.update({"demoAccountRequired": False, "notes": REVIEW_NOTES})
    cur = call("GET", f"/v1/appStoreVersions/{vid}/appStoreReviewDetail", ok_codes=(404,), quiet=True)
    if cur and cur.get("data"):
        call("PATCH", f"/v1/appStoreReviewDetails/{cur['data']['id']}", {"data": {"type": "appStoreReviewDetails",
             "id": cur["data"]["id"], "attributes": attrs}})
    else:
        call("POST", "/v1/appStoreReviewDetails", {"data": {"type": "appStoreReviewDetails", "attributes": attrs,
             "relationships": {"appStoreVersion": rel("appStoreVersions", vid)}}})
    print("inceleme notu yazıldı")


def submit(vid):
    gid = ensure_group()
    for s in get_all(f"/v1/subscriptionGroups/{gid}/subscriptions?limit=50"):
        st = s["attributes"].get("state")
        print("abonelik", s["attributes"]["productId"], st)
        if st in ("READY_TO_SUBMIT", "DEVELOPER_ACTION_NEEDED", "REJECTED"):
            call("POST", "/v1/subscriptionSubmissions", {"data": {"type": "subscriptionSubmissions",
                 "relationships": {"subscription": rel("subscriptions", s["id"])}}}, ok_codes=(409,))
    open_subs = [r for r in get_all(f"/v1/apps/{APP_ID}/reviewSubmissions?filter[platform]=IOS&limit=20")
                 if r["attributes"].get("state") in ("READY_FOR_REVIEW",)]
    rsid = open_subs[0]["id"] if open_subs else call("POST", "/v1/reviewSubmissions", {"data": {"type": "reviewSubmissions",
           "attributes": {"platform": "IOS"}, "relationships": {"app": rel("apps", APP_ID)}}})["data"]["id"]
    call("POST", "/v1/reviewSubmissionItems", {"data": {"type": "reviewSubmissionItems",
         "relationships": {"reviewSubmission": rel("reviewSubmissions", rsid), "appStoreVersion": rel("appStoreVersions", vid)}}},
         ok_codes=(409,))
    r = call("PATCH", f"/v1/reviewSubmissions/{rsid}", {"data": {"type": "reviewSubmissions", "id": rsid,
             "attributes": {"submitted": True}}})
    print("İNCELEMEYE GÖNDERİLDİ:", r["data"]["attributes"].get("state"))


def release(vs, build_no):
    vid = ensure_version(vs)
    update_texts(vid)
    attach_build(vid, vs, build_no)
    review_detail(vid)
    submit(vid)
    status()


def add_missing(territory):
    """Satışa açık olmasa bile Apple'ın fiyat istediği ülkeye ABD fiyatının karşılığını ekler."""
    gid = ensure_group()
    for s in get_all(f"/v1/subscriptionGroups/{gid}/subscriptions?limit=50"):
        sid, pid = s["id"], s["attributes"]["productId"]
        usd = next(x[4] for x in SUBS if x[0] == pid)
        usa = find_point(sid, "USA", usd)
        eq = [p for p in get_all(f"/v1/subscriptionPricePoints/{usa}/equalizations?limit=200&include=territory")
              if p["relationships"]["territory"]["data"]["id"] == territory]
        if not eq:
            print("  karşılık yok:", territory); continue
        call("POST", "/v1/subscriptionPrices", {"data": {"type": "subscriptionPrices",
             "attributes": {"preserveCurrentPrice": False},
             "relationships": {"subscription": rel("subscriptions", sid),
                               "subscriptionPricePoint": rel("subscriptionPricePoints", eq[0]["id"]),
                               "territory": rel("territories", territory)}}}, ok_codes=(409,))
        print(f"  {pid} {territory} fiyatı eklendi")
    subsubmit()


def fullsubmit(vs):
    vid = ensure_version(vs)
    gid = ensure_group()
    subs_ = get_all(f"/v1/subscriptionGroups/{gid}/subscriptions?limit=50")
    open_subs = [r for r in get_all(f"/v1/apps/{APP_ID}/reviewSubmissions?filter[platform]=IOS&limit=20")
                 if r["attributes"].get("state") == "READY_FOR_REVIEW"]
    rsid = open_subs[0]["id"] if open_subs else call("POST", "/v1/reviewSubmissions", {"data": {"type": "reviewSubmissions",
           "attributes": {"platform": "IOS"}, "relationships": {"app": rel("apps", APP_ID)}}})["data"]["id"]
    print("paket:", rsid)
    call("POST", "/v1/reviewSubmissionItems", {"data": {"type": "reviewSubmissionItems",
         "relationships": {"reviewSubmission": rel("reviewSubmissions", rsid), "appStoreVersion": rel("appStoreVersions", vid)}}},
         ok_codes=(409, 422))
    ok = 0
    for sub in subs_:
        # 1) sürüm pakete girdikten sonra abonelik gönderimi
        r = call("POST", "/v1/subscriptionSubmissions", {"data": {"type": "subscriptionSubmissions",
                 "relationships": {"subscription": rel("subscriptions", sub["id"])}}}, ok_codes=(409, 422, 403))
        if r is None:
            # 2) paket öğesi olarak abonelik
            r = call("POST", "/v1/reviewSubmissionItems", {"data": {"type": "reviewSubmissionItems",
                     "relationships": {"reviewSubmission": rel("reviewSubmissions", rsid),
                                       "subscription": rel("subscriptions", sub["id"])}}}, ok_codes=(409, 422, 403))
        print("abonelik", sub["attributes"]["productId"], "EKLENDİ" if r is not None else "eklenemedi")
        ok += r is not None
    items = get_all(f"/v1/reviewSubmissions/{rsid}/items?limit=50")
    print("paket öğeleri:", len(items))
    for sub in get_all(f"/v1/subscriptionGroups/{gid}/subscriptions?limit=50"):
        print("  durum", sub["attributes"]["productId"], sub["attributes"]["state"])
    if ok == len(subs_):
        r = call("PATCH", f"/v1/reviewSubmissions/{rsid}", {"data": {"type": "reviewSubmissions", "id": rsid,
                 "attributes": {"submitted": True}}})
        print("İNCELEMEYE GÖNDERİLDİ:", r["data"]["attributes"].get("state"))
    else:
        print("GÖNDERİLMEDİ: abonelikler pakete girmedi")
    status()


def groupsubmit():
    gid = ensure_group()
    r = call("POST", "/v1/subscriptionGroupSubmissions", {"data": {"type": "subscriptionGroupSubmissions",
             "relationships": {"subscriptionGroup": rel("subscriptionGroups", gid)}}}, ok_codes=(409, 422, 403))
    print("grup gönderimi:", "EKLENDİ" if r is not None else "eklenemedi")
    for rs in get_all(f"/v1/apps/{APP_ID}/reviewSubmissions?filter[platform]=IOS&limit=20"):
        print("paket", rs["id"], rs["attributes"].get("state"))


def trysubmit():
    gid = ensure_group()
    for sub in get_all(f"/v1/subscriptionGroups/{gid}/subscriptions?limit=50"):
        print("abonelik", sub["attributes"]["productId"], sub["attributes"]["state"])
    print("grup yerelleştirme:", [(l["attributes"]["locale"], l["attributes"].get("state"))
          for l in get_all(f"/v1/subscriptionGroups/{gid}/subscriptionGroupLocalizations?limit=50")])
    for rs in get_all(f"/v1/apps/{APP_ID}/reviewSubmissions?filter[platform]=IOS&limit=20"):
        st = rs["attributes"].get("state")
        print("paket", rs["id"], st)
        if st == "READY_FOR_REVIEW":
            r = call("PATCH", f"/v1/reviewSubmissions/{rs['id']}", {"data": {"type": "reviewSubmissions", "id": rs["id"],
                     "attributes": {"submitted": True}}}, ok_codes=(409, 422))
            print("İNCELEMEYE GÖNDERİLDİ:" if r else "gönderilemedi", r and r["data"]["attributes"].get("state"))
    status()


def cancel_review():
    for r in get_all(f"/v1/apps/{APP_ID}/reviewSubmissions?filter[platform]=IOS&limit=20"):
        st = r["attributes"].get("state")
        print("gönderim", r["id"], st)
        if st in ("WAITING_FOR_REVIEW", "READY_FOR_REVIEW"):
            x = call("PATCH", f"/v1/reviewSubmissions/{r['id']}", {"data": {"type": "reviewSubmissions", "id": r["id"],
                     "attributes": {"canceled": True}}}, ok_codes=(409,))
            print("  geri çekildi:", x and x["data"]["attributes"].get("state"))
    status()


def subsubmit():
    gid = ensure_group()
    for s in get_all(f"/v1/subscriptionGroups/{gid}/subscriptions?limit=50"):
        print("abonelik", s["attributes"]["productId"], s["attributes"]["state"])
        call("POST", "/v1/subscriptionSubmissions", {"data": {"type": "subscriptionSubmissions",
             "relationships": {"subscription": rel("subscriptions", s["id"])}}}, ok_codes=(409, 422, 403))
    for s in get_all(f"/v1/subscriptionGroups/{gid}/subscriptions?limit=50"):
        print("sonra", s["attributes"]["productId"], s["attributes"]["state"])


def diag():
    gid = ensure_group()
    print("grup yerelleştirmeleri:", [(l["attributes"]["locale"], l["attributes"].get("state"))
          for l in get_all(f"/v1/subscriptionGroups/{gid}/subscriptionGroupLocalizations?limit=50")])
    for s in get_all(f"/v1/subscriptionGroups/{gid}/subscriptions?limit=50"):
        sid = s["id"]
        print("==", s["attributes"])
        print("  yerelleştirme:", [(l["attributes"]["locale"], l["attributes"].get("state"), l["attributes"].get("name"))
              for l in get_all(f"/v1/subscriptions/{sid}/subscriptionLocalizations?limit=50")])
        print("  fiyat sayısı:", len(get_all(f"/v1/subscriptions/{sid}/prices?limit=200")))
        sh = call("GET", f"/v1/subscriptions/{sid}/appStoreReviewScreenshot", ok_codes=(404,), quiet=True)
        print("  inceleme görüntüsü:", sh and sh.get("data") and sh["data"]["attributes"].get("assetDeliveryState"))
        av = call("GET", f"/v1/subscriptions/{sid}/subscriptionAvailability", ok_codes=(404,), quiet=True)
        print("  erişilebilirlik:", av and av.get("data") and av["data"]["attributes"])
        tp = call("GET", f"/v1/subscriptions/{sid}/promotedPurchase", ok_codes=(404,), quiet=True)
    for a in call("GET", f"/v1/apps/{APP_ID}?fields[apps]=name", quiet=True).get("data", {}).items():
        pass


if __name__ == "__main__":
    cmd, args = sys.argv[1], sys.argv[2:]
    {"status": status, "subs": subs, "shots": shots, "release": release, "price": set_price, "diag": diag, "subsubmit": subsubmit, "addprice": add_missing, "cancel": cancel_review, "fullsubmit": fullsubmit, "groupsubmit": groupsubmit, "trysubmit": trysubmit}[cmd](*args)
