#!/usr/bin/env python3
"""Mağaza metinleri, görseller, kategori, yaş, fiyat, ülkeler, inceleme notu, yapı bağlama. İncelemeye GÖNDERMEZ.
Günlük herkese açık: iletişim bilgileri yazdırılmaz. Ortam: BUNDLE_ID, VERSION + asc_api.
MAGAZA: metin.json ve tr/ en-US/ görsel klasörü (başka oyunlar için; reklam yok sayılır)."""
import glob, hashlib, json, os, sys, time, urllib.request
from asc_api import app_record, call

HERE = os.path.dirname(os.path.abspath(__file__)); SHOP = os.environ.get("MAGAZA") or os.path.join(HERE, "..", "magaza")
META = json.load(open(os.path.join(SHOP, "metin.json"))); VERSION = os.environ["VERSION"]
# Oyunun kendi data/ads.json dosyası: MAGAZA=<oyun>/ios/magaza. Dosya ya da kimlik yoksa sürüm reklamsızdır.
_ads = os.path.join(os.environ.get("MAGAZA") or os.path.join(HERE, "..", "magaza"), "..", "..", "data", "ads.json")
ADS = os.path.isfile(_ads) and bool(json.load(open(_ads))["ios"]["rewarded"])
CAT = META.get("categories", ["GAMES", "GAMES_SIMULATION", "GAMES_CASUAL"])
EDITABLE = ("PREPARE_FOR_SUBMISSION", "DEVELOPER_REJECTED", "REJECTED", "METADATA_REJECTED")
problems = []


def body(kind, attrs=None, id_=None, **rel):
    d = {"type": kind}
    if id_: d["id"] = id_
    if attrs is not None: d["attributes"] = attrs
    if rel: d["relationships"] = {k: {"data": {"type": t, "id": i}} for k, (t, i) in rel.items()}
    return {"data": d}


def soft(label, *a):
    r = call(*a, soft=True)
    if r is None: problems.append(label)
    return r


app = app_record()
if not app: sys.exit("UYGULAMA_KAYDI_YOK")
aid = app["id"]; print("Uygulama:", app["attributes"]["name"], app["attributes"]["primaryLocale"])

# 0) Sürüm kaydı en önce: yayındaki uygulamada düzenlenebilir uygulama bilgisi ancak yeni sürümle oluşur
ver = next((v for v in call("GET", f"/apps/{aid}/appStoreVersions?filter[platform]=IOS&limit=10")["data"] if v["attributes"]["appStoreState"] in EDITABLE), None)
va = {"versionString": VERSION, "copyright": META["copyright"], "releaseType": "MANUAL"}
if ver: call("PATCH", f"/appStoreVersions/{ver['id']}", body("appStoreVersions", va, ver["id"]))
else: ver = call("POST", "/appStoreVersions", body("appStoreVersions", dict(va, platform="IOS"), app=("apps", aid)))["data"]
print("Sürüm:", VERSION, ver["attributes"]["appStoreState"])

# 1) Uygulama bilgisi
info = None
for _ in range(12):
    info = next((i for i in call("GET", f"/apps/{aid}/appInfos")["data"] if i["attributes"].get("appStoreState") in EDITABLE + (None,)), None)
    if info: break
    time.sleep(5)
if not info: sys.exit("DUZENLENEBILIR_BILGI_YOK")
have = {l["attributes"]["locale"]: l["id"] for l in call("GET", f"/appInfos/{info['id']}/appInfoLocalizations")["data"]}
for loc in ("tr", "en-US"):
    m = META[loc]; a = {k: m[k] for k in ("name", "subtitle", "privacyPolicyUrl")}
    if loc in have: soft(f"{loc} ad", "PATCH", f"/appInfoLocalizations/{have[loc]}", body("appInfoLocalizations", a, have[loc]))
    else: soft(f"{loc} ad", "POST", "/appInfoLocalizations", body("appInfoLocalizations", dict(a, locale=loc), appInfo=("appInfos", info["id"])))
soft("kategori", "PATCH", f"/appInfos/{info['id']}", body("appInfos", None, info["id"], primaryCategory=("appCategories", CAT[0]),
     primarySubcategoryOne=("appCategories", CAT[1]), primarySubcategoryTwo=("appCategories", CAT[2])))
soft("içerik hakları", "PATCH", f"/apps/{aid}", body("apps", {"contentRightsDeclaration": "DOES_NOT_USE_THIRD_PARTY_CONTENT"}, aid))

# 2) Yaş: şiddet, kumar, sohbet, web erişimi, kullanıcı içeriği yok
decl = call("GET", f"/appInfos/{info['id']}/ageRatingDeclaration")["data"]
ENUMS = {"alcoholTobaccoOrDrugUseOrReferences", "contests", "gamblingSimulated", "gunsOrOtherWeapons", "medicalOrTreatmentInformation",
         "profanityOrCrudeHumor", "sexualContentGraphicAndNudity", "sexualContentOrNudity", "horrorOrFearThemes", "matureOrSuggestiveThemes",
         "violenceCartoonOrFantasy", "violenceRealistic", "violenceRealisticProlongedGraphicOrSadistic"}
SKIP = ("kidsAgeBand", "developerAgeRatingInfoUrl", "seventeenPlus", "gracRatingClassificationNumber")
ages = {k: "NONE" if k in ENUMS else False for k in decl["attributes"] if k not in SKIP and "Override" not in k}
if "advertising" in ages: ages["advertising"] = ADS
soft("yaş", "PATCH", f"/ageRatingDeclarations/{decl['id']}", body("ageRatingDeclarations", ages, decl["id"]))
left = [k for k, v in call("GET", f"/appInfos/{info['id']}/ageRatingDeclaration")["data"]["attributes"].items() if v is None and k in ages]
print("Yaş beyanı, boş kalan:", left)

# 3) Fiyat: ücretsiz; ülkeler: Çin anakarası hariç (oyun lisansı ister)
if not (call("GET", f"/apps/{aid}/appPriceSchedule?include=manualPrices", soft=True) or {}).get("included"):
    pt = call("GET", f"/apps/{aid}/appPricePoints?filter[territory]=USA&limit=200")["data"]
    free = next(p["id"] for p in pt if float(p["attributes"]["customerPrice"]) == 0)
    b = body("appPriceSchedules", None, None, app=("apps", aid), baseTerritory=("territories", "USA"))
    b["data"]["relationships"]["manualPrices"] = {"data": [{"type": "appPrices", "id": "${p}"}]}
    b["included"] = [{"type": "appPrices", "id": "${p}", "attributes": {"startDate": None},
                      "relationships": {"appPricePoint": {"data": {"type": "appPricePoints", "id": free}}}}]
    print("Fiyat ücretsiz:", bool(soft("fiyat", "POST", "/appPriceSchedules", b)))
if not (call("GET", f"/apps/{aid}/appAvailabilityV2", soft=True) or {}).get("data"):
    ts = [t["id"] for t in call("GET", "/territories?limit=200")["data"]]
    b = body("appAvailabilities", {"availableInNewTerritories": True}, None, app=("apps", aid))
    b["data"]["relationships"]["territoryAvailabilities"] = {"data": [{"type": "territoryAvailabilities", "id": "${%s}" % t} for t in ts]}
    b["included"] = [{"type": "territoryAvailabilities", "id": "${%s}" % t, "attributes": {"available": t != "CHN"},
                      "relationships": {"territory": {"data": {"type": "territories", "id": t}}}} for t in ts]
    print("Ülkeler:", len(ts), bool(soft("ülkeler", "POST", "https://api.appstoreconnect.apple.com/v2/appAvailabilities", b)))

# 4) Sürüm metinleri ve görseller
vid = ver["id"]
# "Yenilikler" ilk sürümde yazılamaz, güncellemede zorunludur
UPDATE = any(v["id"] != vid for v in call("GET", f"/apps/{aid}/appStoreVersions?filter[platform]=IOS&limit=10")["data"])
have = {l["attributes"]["locale"]: l["id"] for l in call("GET", f"/appStoreVersions/{vid}/appStoreVersionLocalizations")["data"]}
shots = []
for loc in ("tr", "en-US"):
    a = {k: META[loc][k] for k in ("description", "keywords", "promotionalText", "supportUrl", "marketingUrl")}
    if UPDATE: a["whatsNew"] = META[loc]["whatsNew"]
    if loc in have: call("PATCH", f"/appStoreVersionLocalizations/{have[loc]}", body("appStoreVersionLocalizations", a, have[loc])); lid = have[loc]
    else: lid = call("POST", "/appStoreVersionLocalizations", body("appStoreVersionLocalizations", dict(a, locale=loc), appStoreVersion=("appStoreVersions", vid)))["data"]["id"]
    s = next((x["id"] for x in call("GET", f"/appStoreVersionLocalizations/{lid}/appScreenshotSets")["data"] if x["attributes"]["screenshotDisplayType"] == "APP_IPHONE_67"), None)
    s = s or call("POST", "/appScreenshotSets", body("appScreenshotSets", {"screenshotDisplayType": "APP_IPHONE_67"}, appStoreVersionLocalization=("appStoreVersionLocalizations", lid)))["data"]["id"]
    files = sorted(glob.glob(os.path.join(SHOP, loc, "*.png")) + glob.glob(os.path.join(SHOP, loc, "*.jpg"))); assert files
    sums = [hashlib.md5(open(f, "rb").read()).hexdigest() for f in files]
    old = call("GET", f"/appScreenshotSets/{s}/appScreenshots")["data"]
    if [o["attributes"].get("sourceFileChecksum") for o in old] == sums: print(loc, "görselleri güncel"); shots += [o["id"] for o in old]; continue
    for o in old: call("DELETE", f"/appScreenshots/{o['id']}")
    for f, md5 in zip(files, sums):
        data = open(f, "rb").read()
        r = call("POST", "/appScreenshots", body("appScreenshots", {"fileName": f"{loc}-{os.path.basename(f)}", "fileSize": len(data)}, appScreenshotSet=("appScreenshotSets", s)))["data"]
        for op in r["attributes"]["uploadOperations"]:
            urllib.request.urlopen(urllib.request.Request(op["url"], method=op["method"], data=data[op["offset"]:op["offset"] + op["length"]],
                                   headers={h["name"]: h["value"] for h in op.get("requestHeaders", [])})).read()
        call("PATCH", f"/appScreenshots/{r['id']}", body("appScreenshots", {"uploaded": True, "sourceFileChecksum": md5}, r["id"])); shots.append(r["id"])
    print(loc, len(files), "görsel gönderildi")
for _ in range(40):
    st = [(call("GET", f"/appScreenshots/{i}")["data"]["attributes"].get("assetDeliveryState") or {}).get("state") for i in shots]
    if all(x in ("COMPLETE", "FAILED") for x in st): break
    time.sleep(6)
print("Görseller:", {x: st.count(x) for x in set(st)})
if set(st) != {"COMPLETE"}: problems.append("görseller")

# 5) İnceleme bilgisi: iletişim, hesaptaki başka bir uygulamanın kaydından alınır, yazdırılmaz
KEYS = ("contactFirstName", "contactLastName", "contactPhone", "contactEmail")
det = (call("GET", f"/appStoreVersions/{vid}/appStoreReviewDetail", soft=True) or {}).get("data")
contact = {k: det["attributes"].get(k) for k in KEYS} if det else {}
if not all(contact.get(k) for k in KEYS):
    for other in call("GET", "/apps?limit=50")["data"]:
        for v in call("GET", f"/apps/{other['id']}/appStoreVersions?filter[platform]=IOS&limit=3")["data"]:
            d = (call("GET", f"/appStoreVersions/{v['id']}/appStoreReviewDetail", soft=True) or {}).get("data")
            if d and all(d["attributes"].get(k) for k in KEYS): contact = {k: d["attributes"][k] for k in KEYS}; break
        else: continue
        break
ok = all(contact.get(k) for k in KEYS); print("İnceleme iletişim bilgisi:", "tamam" if ok else "EKSİK")
if not ok: problems.append("iletişim bilgisi"); contact = {}
ra = dict(contact, demoAccountRequired=False, notes=META["reviewNotesAds" if ADS else "reviewNotes"])
if det: call("PATCH", f"/appStoreReviewDetails/{det['id']}", body("appStoreReviewDetails", ra, det["id"]))
else: call("POST", "/appStoreReviewDetails", body("appStoreReviewDetails", ra, appStoreVersion=("appStoreVersions", vid)))

# 6) İşlenmiş yapıyı sürüme bağla
build = None
for _ in range(45):
    b = call("GET", f"/builds?filter[app]={aid}&filter[preReleaseVersion.version]={VERSION}&sort=-uploadedDate&limit=1")["data"]
    st = b[0]["attributes"]["processingState"] if b else "YOK"; print("Yapı:", b and b[0]["attributes"]["version"], st)
    if st == "VALID": build = b[0]; break
    if st in ("FAILED", "INVALID"): break
    time.sleep(60)
if build:
    call("PATCH", f"/appStoreVersions/{vid}/relationships/build", {"data": {"type": "builds", "id": build["id"]}}); print("Sürüme bağlanan yapı:", build["attributes"]["version"])
else: problems.append("yapı")
print("DURUM eksikler:", problems or "yok", "| İncelemeye GÖNDERİLMEDİ")
sys.exit(1 if problems else 0)
