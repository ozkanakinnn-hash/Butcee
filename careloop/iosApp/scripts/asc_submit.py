#!/usr/bin/env python3
"""App Store incelemesine gönderim: zorunlu alanları denetler, sürümü incelemeye gönderir.
Ortam: ASC_KEY_ID, ASC_ISSUER_ID, KEY_PATH, BUNDLE_ID, VERSION. Zaten gönderilmişse bir şey yapmaz."""
import os, time, sys
sys.path.insert(0, os.path.dirname(__file__))
from asc_store_setup import call

vs = os.environ["VERSION"]
app = call("GET", f"/apps?filter[bundleId]={os.environ['BUNDLE_ID']}")["data"][0]
aid = app["id"]
ver = call("GET", f"/apps/{aid}/appStoreVersions?filter[versionString]={vs}&filter[platform]=IOS")["data"][0]
vid, state = ver["id"], ver["attributes"]["appStoreState"]
print("Sürüm", vs, "durum:", state)
if state == "WAITING_FOR_REVIEW" and os.environ.get("RESUBMIT_WITH_SUBS") == "1":
    # Abonelikleri içeren taslak varken sürüm tek başına gönderildiyse: geri çek, birlikte gönder
    rss = call("GET", f"/reviewSubmissions?filter[app]={aid}&limit=10")["data"]
    draft = [r for r in rss if r["attributes"]["state"] == "READY_FOR_REVIEW"]
    waiting = [r for r in rss if r["attributes"]["state"] == "WAITING_FOR_REVIEW"]
    if draft and waiting:
        for w in waiting:
            call("PATCH", f"/reviewSubmissions/{w['id']}", {"data": {"type": "reviewSubmissions", "id": w["id"], "attributes": {"canceled": True}}})
            print("Tek başına gönderim geri çekildi:", w["id"][:8])
        for _ in range(40):
            time.sleep(15)
            state = call("GET", f"/appStoreVersions/{vid}")["data"]["attributes"]["appStoreState"]
            print("  sürüm durumu:", state)
            if state in ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED"):
                break
if state not in ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED"):
    print("Sürüm gönderilebilir durumda değil ya da zaten gönderilmiş; çıkılıyor."); sys.exit(0)

def fill_contact_and_rights():
    """Eksik iletişim bilgilerini aynı hesaptaki başka bir uygulamanın inceleme bilgilerinden kopyalar;
    içerik hakları beyanını 'üçüncü taraf içerik yok' olarak ayarlar (kullanıcı isteğiyle)."""
    rd = call("GET", f"/appStoreVersions/{vid}/appStoreReviewDetail", ok_fail=True)
    cur = ((rd or {}).get("data") or {})
    cattrs = cur.get("attributes", {}) if cur else {}
    keys = ["contactFirstName", "contactLastName", "contactPhone", "contactEmail"]
    if not all(cattrs.get(k) for k in keys):
        src = None
        for other in call("GET", "/apps?limit=50")["data"]:
            if other["id"] == aid: continue
            for v in call("GET", f"/apps/{other['id']}/appStoreVersions?limit=5")["data"]:
                d = call("GET", f"/appStoreVersions/{v['id']}/appStoreReviewDetail", ok_fail=True)
                a = (((d or {}).get("data") or {}).get("attributes")) or {}
                if all(a.get(k) for k in keys):
                    src = a; break
            if src: break
        if src:
            vals = {k: src[k] for k in keys}
            print("İletişim bilgileri başka uygulamadan kopyalandı:", vals["contactFirstName"], vals["contactLastName"])
            if cur:
                call("PATCH", f"/appStoreReviewDetails/{cur['id']}", {"data": {"type": "appStoreReviewDetails", "id": cur["id"], "attributes": vals}})
            else:
                call("POST", "/appStoreReviewDetails", {"data": {"type": "appStoreReviewDetails", "attributes": vals,
                    "relationships": {"appStoreVersion": {"data": {"type": "appStoreVersions", "id": vid}}}}})
        else:
            print("Başka uygulamada tam iletişim bilgisi bulunamadı.")
    if not app["attributes"].get("contentRightsDeclaration"):
        call("PATCH", f"/apps/{aid}", {"data": {"type": "apps", "id": aid,
            "attributes": {"contentRightsDeclaration": "DOES_NOT_USE_THIRD_PARTY_CONTENT"}}})
        app["attributes"]["contentRightsDeclaration"] = "DOES_NOT_USE_THIRD_PARTY_CONTENT"

fill_contact_and_rights()

def fill_age_rating():
    """Yaş sınırı beyanı: CareLoop'ta şiddet/reklam/kumar vb. yok; ilaç takibi = hafif tıbbi bilgi, sağlık konusu var."""
    enums = ["alcoholTobaccoOrDrugUseOrReferences", "contests", "gamblingSimulated", "gunsOrOtherWeapons",
             "horrorOrFearThemes", "matureOrSuggestiveThemes", "medicalOrTreatmentInformation",
             "profanityOrCrudeHumor", "sexualContentGraphicAndNudity", "sexualContentOrNudity",
             "violenceCartoonOrFantasy", "violenceRealistic", "violenceRealisticProlongedGraphicOrSadistic"]
    bools = ["advertising", "ageAssurance", "gambling", "healthOrWellnessTopics", "lootBox", "messagingAndChat",
             "parentalControls", "unrestrictedWebAccess", "userGeneratedContent", "socialMedia", "datingAndRelationships", "sharedLocation", "socialMediaAgeRestricted"]
    override = {"medicalOrTreatmentInformation": "INFREQUENT_OR_MILD", "healthOrWellnessTopics": True}
    infos = call("GET", f"/apps/{aid}/appInfos")["data"]
    info = next((i for i in infos if i["attributes"].get("appStoreState") not in ("READY_FOR_SALE", "REPLACED_WITH_NEW_INFO")), infos[0])
    decl = call("GET", f"/appInfos/{info['id']}/ageRatingDeclaration")["data"]
    cur = decl["attributes"]
    attrs = {}
    for k in enums + bools:
        if cur.get(k) is None:
            attrs[k] = override.get(k, "NONE" if k in enums else False)
    if attrs:
        r = call("PATCH", f"/ageRatingDeclarations/{decl['id']}", {"data": {"type": "ageRatingDeclarations", "id": decl["id"], "attributes": attrs}}, ok_fail=True)
        print("Yaş sınırı beyanı dolduruldu:" if r else "Yaş sınırı beyanı doldurulamadı:", sorted(attrs))
    else:
        print("Yaş sınırı beyanı zaten dolu.")

fill_age_rating()

def ensure_free_pricing():
    """Fiyat belirlenmemişse uygulamayı ÜCRETSİZ yapar (taban bölge: Türkiye)."""
    sched = call("GET", f"/apps/{aid}/appPriceSchedule", ok_fail=True)
    if sched and sched.get("data"):
        mp = call("GET", f"/appPriceSchedules/{sched['data']['id']}/manualPrices", ok_fail=True)
        if mp and mp.get("data"):
            print("Fiyat zaten belirlenmiş."); return
    pts = call("GET", f"/apps/{aid}/appPricePoints?filter[territory]=TUR&limit=5")["data"]
    free = next((p for p in pts if float(p["attributes"].get("customerPrice") or 0) == 0), None)
    if not free:
        print("Ücretsiz fiyat noktası bulunamadı."); return
    r = call("POST", "/appPriceSchedules", {
        "data": {"type": "appPriceSchedules", "relationships": {
            "app": {"data": {"type": "apps", "id": aid}},
            "baseTerritory": {"data": {"type": "territories", "id": "TUR"}},
            "manualPrices": {"data": [{"type": "appPrices", "id": "${p0}"}]}}},
        "included": [{"type": "appPrices", "id": "${p0}", "attributes": {"startDate": None},
                      "relationships": {"appPricePoint": {"data": {"type": "appPricePoints", "id": free["id"]}}}}]}, ok_fail=True)
    print("Fiyat: ücretsiz olarak ayarlandı." if r else "Fiyat ayarlanamadı.")

ensure_free_pricing()
missing = []
b = call("GET", f"/appStoreVersions/{vid}/build")["data"]
print("Bağlı yapı:", b and b["attributes"]["version"])
if not b: missing.append("Sürüme bağlı yapı yok")
rd = call("GET", f"/appStoreVersions/{vid}/appStoreReviewDetail", ok_fail=True)
rda = (rd or {}).get("data") or {}
attrs = rda.get("attributes", {}) if rda else {}
for k, label in [("contactFirstName", "İnceleme iletişim adı"), ("contactLastName", "İnceleme iletişim soyadı"),
                 ("contactPhone", "İnceleme iletişim telefonu"), ("contactEmail", "İnceleme iletişim e-postası")]:
    if not attrs.get(k): missing.append(label)
if attrs:
    print("İnceleme notu var mı:", bool(attrs.get("notes")))
cr = app["attributes"].get("contentRightsDeclaration")
print("İçerik hakları beyanı:", cr)
if not cr: missing.append("İçerik hakları beyanı (App Information > Content Rights)")
if missing:
    print("EKSİK ZORUNLU ALANLAR:"); [print(" -", m) for m in missing]
    sys.exit(1)

subs = call("GET", f"/reviewSubmissions?filter[app]={aid}&filter[state]=READY_FOR_REVIEW,WAITING_FOR_REVIEW,IN_REVIEW,UNRESOLVED_ISSUES")["data"]
if any(s["attributes"]["state"] in ("WAITING_FOR_REVIEW", "IN_REVIEW") for s in subs):
    print("Zaten incelemede."); sys.exit(0)
sub = next((s for s in subs if s["attributes"]["state"] in ("READY_FOR_REVIEW", "UNRESOLVED_ISSUES")), None)
if sub is None:
    sub = call("POST", "/reviewSubmissions", {"data": {"type": "reviewSubmissions", "attributes": {"platform": "IOS"},
        "relationships": {"app": {"data": {"type": "apps", "id": aid}}}}})["data"]
items = call("GET", f"/reviewSubmissions/{sub['id']}/items?include=appStoreVersion")["data"]
print("Taslaktaki öğeler:", len(items))
has_ver = any(((i.get("relationships") or {}).get("appStoreVersion") or {}).get("data") for i in items)
subs_in_draft = len(items) >= 2 and not has_ver  # web'den eklenen grup + abonelikler
if not has_ver:
    r = call("POST", "/reviewSubmissionItems", {"data": {"type": "reviewSubmissionItems",
        "relationships": {"reviewSubmission": {"data": {"type": "reviewSubmissions", "id": sub["id"]}},
                          "appStoreVersion": {"data": {"type": "appStoreVersions", "id": vid}}}}}, ok_fail=True)
    if r is None:
        sys.exit("Sürüm gönderime eklenemedi; yukarıdaki Apple hata iletisi eksik alanları listeler.")
# İlk abonelik grubu sürümle birlikte incelemeye gider: sürüm taslağa eklendikten sonra abonelikler eklenir
sub_fail = False
for g in (call("GET", f"/apps/{aid}/subscriptionGroups?limit=50", ok_fail=True) or {}).get("data", []):
    for sb in call("GET", f"/subscriptionGroups/{g['id']}/subscriptions?limit=50")["data"]:
        st = sb["attributes"].get("state")
        print("Abonelik:", sb["attributes"]["productId"], st)
        if st in ("READY_TO_SUBMIT", "MISSING_METADATA") and not subs_in_draft:
            rr = call("POST", "/subscriptionSubmissions", {"data": {"type": "subscriptionSubmissions",
                 "relationships": {"subscription": {"data": {"type": "subscriptions", "id": sb["id"]}}}}}, ok_fail=True)
            print("  incelemeye eklendi" if rr is not None else "  eklenemedi (yukarıdaki uyarı)")
            sub_fail = sub_fail or rr is None
if sub_fail:
    sys.exit("Abonelikler sürüme eklenemedi; sürüm GÖNDERİLMEDİ (taslakta bekliyor).")

r = call("PATCH", f"/reviewSubmissions/{sub['id']}", {"data": {"type": "reviewSubmissions", "id": sub["id"],
    "attributes": {"submitted": True}}}, ok_fail=True)
if r is None:
    sys.exit("Gönderim reddedildi; yukarıdaki Apple hata iletisi eksik alanları listeler.")
print("İNCELEMEYE GÖNDERİLDİ. Durum:", r["data"]["attributes"]["state"])
