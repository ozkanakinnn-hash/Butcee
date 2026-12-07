#!/usr/bin/env python3
"""App Store Connect: iOS sürümünü ve Plus abonelik grubunu incelemeye HAZIRLAR (göndermez).
- Abonelik grubunun görünen adı (tr, en-US) yoksa eklenir
- Sürüm notu (boşsa) ve açıklamaya Koşullar/Gizlilik linkleri (yoksa) eklenir
- Taslak gönderime grup ve sürüm eklenir; durum yazdırılır
SUBMIT=1 ise (kullanıcı isteğiyle) gönderim incelemeye yollanır; değilse "Submit for Review"a kullanıcı basar.
Ortam: ASC_KEY_ID, ASC_ISSUER_ID, KEY_PATH, APP_ID, VERSION, GROUP_ID
"""
import json, os, sys, time, urllib.error, urllib.request

import jwt

API = "https://api.appstoreconnect.apple.com"
APP, VER, GROUP = os.environ["APP_ID"], os.environ["VERSION"], os.environ["GROUP_ID"]
SITE = "https://ozkanakinnn-hash.github.io/Butcee/minik-gurme/"
NOTES = {
    "tr": "• Minik Gurme Plus: haftalık menü planlayıcı, doktor raporu (PDF), birden fazla bebek ve toplulukta sınırsız yorum. "
          "Yıllık planda 7 gün ücretsiz deneme.\n• 15 yeni tarif (6–8. ay)\n• 100 Gıda işaretleme, haftalık menü ve öneriler düzeltildi",
    "en": "• Minik Gurme Plus: weekly meal planner, doctor report (PDF), multiple babies and unlimited community comments. "
          "7-day free trial on the yearly plan.\n• 15 new recipes (months 6–8)\n• Fixes for 100 Foods check-off, weekly menu and suggestions",
}
LINKS = {
    "tr": f"\n\nKullanım Koşulları: {SITE}kosullar.html\nGizlilik Politikası: {SITE}gizlilik.html",
    "en": f"\n\nTerms of Use: {SITE}terms.html\nPrivacy Policy: {SITE}privacy.html",
}


def token():
    now = int(time.time())
    return jwt.encode({"iss": os.environ["ASC_ISSUER_ID"], "iat": now, "exp": now + 1100, "aud": "appstoreconnect-v1"},
                      open(os.environ["KEY_PATH"]).read(), algorithm="ES256",
                      headers={"kid": os.environ["ASC_KEY_ID"], "typ": "JWT"})


def call(method, path, body=None, ok_fail=False):
    req = urllib.request.Request(API + path, method=method, data=json.dumps(body).encode() if body is not None else None,
                                 headers={"Authorization": "Bearer " + token(), "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(req) as r:
            d = r.read()
            return json.loads(d) if d else {}
    except urllib.error.HTTPError as e:
        print(f"!! {e.code} {method} {path}: {e.read().decode(errors='replace')[:2000]}")
        if ok_fail:
            return None
        sys.exit(1)


def rel(t, i):
    return {"data": {"type": t, "id": i}}


# 1) Grup görünen adı
have = {l["attributes"]["locale"] for l in call("GET", f"/v1/subscriptionGroups/{GROUP}/subscriptionGroupLocalizations")["data"]}
print("Grup dilleri:", sorted(have))
for loc in ("tr", "en-US"):
    if loc not in have:
        call("POST", "/v1/subscriptionGroupLocalizations", {"data": {"type": "subscriptionGroupLocalizations",
             "attributes": {"locale": loc, "name": "Minik Gurme Plus"},
             "relationships": {"subscriptionGroup": rel("subscriptionGroups", GROUP)}}}, ok_fail=True)
        print("Grup dili eklendi:", loc)

# 2) Sürüm notu ve linkler
vs = call("GET", f"/v1/apps/{APP}/appStoreVersions?filter[versionString]={VER}&filter[platform]=IOS")["data"]
if not vs:
    sys.exit(f"Sürüm {VER} bulunamadı")
vid = vs[0]["id"]
print("Sürüm:", VER, vs[0]["attributes"].get("appStoreState"))
b = call("GET", f"/v1/appStoreVersions/{vid}/build", ok_fail=True)
print("Bağlı yapı:", b and b.get("data") and b["data"]["attributes"]["version"])
for l in call("GET", f"/v1/appStoreVersions/{vid}/appStoreVersionLocalizations")["data"]:
    a = l["attributes"]
    k = "tr" if a["locale"].startswith("tr") else "en"
    upd = {}
    if not (a.get("whatsNew") or "").strip():
        upd["whatsNew"] = NOTES[k]
    desc = a.get("description") or ""
    if "kosullar.html" not in desc and "terms.html" not in desc and len(desc) + len(LINKS[k]) <= 4000:
        upd["description"] = desc.rstrip() + LINKS[k]
    if upd:
        call("PATCH", f"/v1/appStoreVersionLocalizations/{l['id']}",
             {"data": {"type": "appStoreVersionLocalizations", "id": l["id"], "attributes": upd}}, ok_fail=True)
    print("Dil", a["locale"], "güncellendi:", list(upd) or "-")

# 3) Taslak gönderime grup ve sürüm
subs = call("GET", f"/v1/reviewSubmissions?filter[app]={APP}&filter[platform]=IOS")["data"]
draft = next((s for s in subs if s["attributes"]["state"] == "READY_FOR_REVIEW"), None)
if not draft:
    sys.exit("Taslak gönderim bulunamadı (App Store Connect'te bir aboneliğe 'Add for Review' deyin)")
sid = draft["id"]
print("Taslak gönderim:", sid)
# Yeni grup: grubun sürümü (subscriptionGroupVersions) abonelikle aynı gönderimde olmalı
for gv in call("GET", f"/v1/subscriptionGroups/{GROUP}/versions")["data"]:
    if gv["attributes"].get("state") == "PREPARE_FOR_SUBMISSION":
        r = call("POST", "/v1/reviewSubmissionItems", {"data": {"type": "reviewSubmissionItems", "relationships": {
                 "reviewSubmission": rel("reviewSubmissions", sid), "subscriptionGroupVersion": rel("subscriptionGroupVersions", gv["id"])}}},
                 ok_fail=True)
        print("Grup sürümü gönderime eklendi:" if r else "Grup sürümü eklenemedi:", gv["id"])
call("POST", "/v1/reviewSubmissionItems", {"data": {"type": "reviewSubmissionItems", "relationships": {
     "reviewSubmission": rel("reviewSubmissions", sid), "appStoreVersion": rel("appStoreVersions", vid)}}}, ok_fail=True)
items = call("GET", f"/v1/reviewSubmissions/{sid}/items")["data"]
print("Gönderimdeki öğeler:", len(items))
for i in items:
    kinds = [n for n, x in i.get("relationships", {}).items() if isinstance(x, dict) and x.get("data")]
    print("  ", i["attributes"].get("state"), kinds)
if os.environ.get("SUBMIT") == "1":
    # Kullanıcı açıkça istediğinde (ASC_PREPARE içinde SUBMIT=1) gönderim incelemeye yollanır
    r = call("PATCH", f"/v1/reviewSubmissions/{sid}",
             {"data": {"type": "reviewSubmissions", "id": sid, "attributes": {"submitted": True}}}, ok_fail=True)
    print("GÖNDERİM DURUMU:", r["data"]["attributes"]["state"] if r else "HATA (yukarıda)")
    if not r:
        sys.exit(1)
else:
    print("HAZIR: App Store Connect › Draft Submissions › Submit for Review")
