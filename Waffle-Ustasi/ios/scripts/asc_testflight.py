#!/usr/bin/env python3
"""Yüklenen yapıyı TestFlight iç testine açar: yapı işlenene kadar bekler, 'Ekip' iç test grubunu kurar,
hesap sahibini ekler, deneme notunu yazar. İncelemeye göndermez. Günlük herkese açıktır: ad/e-posta yazılmaz.
Ortam: BUNDLE_ID, asc_api ortamı, TEST_NOTU (isteğe bağlı), BEKLE_DK (varsayılan 40)."""
import os, sys, time

from asc_api import BUNDLE, app_record, call

app = app_record()
if not app:
    sys.exit("UYGULAMA_KAYDI_YOK: App Store Connect → Apps → + → New App")
aid = app["id"]

# 1) Yapı
son = time.time() + 60 * int(os.environ.get("BEKLE_DK", "40"))
while True:
    builds = call("GET", f"/builds?filter[app]={aid}&sort=-uploadedDate&limit=1")["data"]
    durum = builds[0]["attributes"]["processingState"] if builds else "YOK"
    bek = os.environ.get("BUILD_NUMBER") # yeni yükleme listede görünene kadar eski yapıyla yetinme
    if builds and bek and builds[0]["attributes"]["version"] != bek:
        durum = "ESKİ"
    print("DURUM yapı", builds[0]["attributes"]["version"] if builds else "-", durum, flush=True)
    if durum == "VALID":
        break
    if durum in ("FAILED", "INVALID") or time.time() > son:
        sys.exit("Yapı hazır değil: " + durum)
    time.sleep(60)
build = builds[0]["id"]

# 2) İç test grubu
groups = [g for g in call("GET", f"/betaGroups?filter[app]={aid}&limit=50")["data"] if g["attributes"]["isInternalGroup"]]
if groups:
    group = groups[0]
else:
    group = call("POST", "/betaGroups", {"data": {"type": "betaGroups", "attributes": {
        "name": "Ekip", "isInternalGroup": True, "hasAccessToAllBuilds": True},
        "relationships": {"app": {"data": {"type": "apps", "id": aid}}}}})["data"]
print("DURUM iç test grubu hazır")

# 3) Hesap sahibi
have = len(call("GET", f"/betaGroups/{group['id']}/betaTesters?limit=50")["data"])
if not have:
    for u in call("GET", "/users?limit=100")["data"]:
        a = u["attributes"]
        if "ACCOUNT_HOLDER" not in a.get("roles", []):
            continue
        for gizli in (a["username"], a.get("firstName"), a.get("lastName")):
            if gizli:
                print(f"::add-mask::{gizli}", flush=True)
        r = call("POST", "/betaTesters", {"data": {"type": "betaTesters", "attributes": {
            "email": a["username"], "firstName": a.get("firstName"), "lastName": a.get("lastName")},
            "relationships": {"betaGroups": {"data": [{"type": "betaGroups", "id": group["id"]}]}}}}, soft=True)
        have += bool(r)
print("DURUM testçi sayısı", have)

# 4) Deneme notu
notu = os.environ.get("TEST_NOTU", "").strip()
if notu:
    locs = call("GET", f"/builds/{build}/betaBuildLocalizations")["data"]
    dil = app["attributes"]["primaryLocale"]
    var = next((l for l in locs if l["attributes"]["locale"] == dil), None)
    if var:
        call("PATCH", f"/betaBuildLocalizations/{var['id']}", {"data": {"type": "betaBuildLocalizations", "id": var["id"], "attributes": {"whatsNew": notu}}}, soft=True)
    else:
        call("POST", "/betaBuildLocalizations", {"data": {"type": "betaBuildLocalizations", "attributes": {"locale": dil, "whatsNew": notu},
             "relationships": {"build": {"data": {"type": "builds", "id": build}}}}}, soft=True)
d = call("GET", f"/builds/{build}/buildBetaDetail", soft=True)
print("DURUM TestFlight iç test:", d and d["data"]["attributes"]["internalBuildState"])
