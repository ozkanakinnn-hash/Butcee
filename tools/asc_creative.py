#!/usr/bin/env python3
"""App Store ürün sayfası "Header" ve "Search Results" görsellerini App Asset Library API ile yükler.

İNCELEMEYE GÖNDERMEZ. tools/asc_metadata.py'deki kimlik doğrulama ve sürüm bulma kullanılır.
Dosyalar: docs/appstore/header/<tr|en>/header_3840x1646.png ve arama_3840x2560.png
"""
import json
import os
import sys
import time
from pathlib import Path

import requests
from PIL import Image

sys.path.insert(0, str(Path(__file__).parent))
from asc_metadata import call, find_app, find_version  # noqa: E402

LOCALES = {"tr": "tr", "en-US": "en"}
FILES = {"header": "header_3840x1646.png", "search": "arama_3840x2560.png"}


def first(d, *keys):
    for k in keys:
        if isinstance(d, dict) and d.get(k) is not None:
            return d[k]
    return None


def refdata():
    d = call("GET", "/appAssetLibraryRefData")["data"]
    d = d[0] if isinstance(d, list) else d
    return d["attributes"]


def pick_types(ref):
    """APP_STORE_VERSIONS özelliğinin desteklediği header ve arama yerleşim türleri."""
    feats = ref.get("features", [])
    asv = next((f for f in feats if first(f, "featureId", "feature", "id") == "APP_STORE_VERSIONS"), None)
    names = []
    if asv:
        for p in asv.get("placementPolicies", []):
            names.append(first(p, "placementType", "type", "name"))
    print("  APP_STORE_VERSIONS yerleşim türleri:", names)
    header = [n for n in names if n and "HEADER" in n] or ["PRODUCT_PAGE_HEADER_ASSET"]
    search = [n for n in names if n and "SEARCH" in n] or ["APP_STORE_SEARCH_RESULTS_ASSET"]
    if not names:
        print("  features örneği:", json.dumps(feats[:2])[:1500])
    return header, search


def groups_for(ref, ptype, spec_id):
    for t in ref.get("placementTypes", []):
        if ptype not in json.dumps(t)[:200]:
            continue
        print(f"  {ptype} kaydı:", json.dumps(t)[:2500])
        out = []
        for m in t.get("specMappings", []):
            g = first(m, "placementGroupId", "placementGroup", "groupId")
            if spec_id in json.dumps(m):
                out.append(g)
        print(f"  {ptype}: specMappings grupları {[first(m, 'placementGroup', 'groupId', 'group') for m in t.get('specMappings', [])]}")
        return out
    return []


def existing(lib, f: Path):
    name = f"Ezan & Vakit {f.parent.name} {f.stem}"
    try:
        imgs = call("GET", f"/appAssetLibraries/{lib}/images", params={"limit": 200})["data"]
    except RuntimeError as e:
        print("  kütüphane listelenemedi:", str(e)[:200])
        return None
    for i in imgs:
        a = i["attributes"]
        if a.get("referenceName") == name and a.get("state") == "PREPARE_FOR_SUBMISSION":
            return i["id"], a["specId"]
    return None


def upload(lib, f: Path):
    got = existing(lib, f)
    if got:
        print(f"  {f}: kütüphanede hazır, yeniden yüklenmedi")
        return got
    data = f.read_bytes()
    d = call("POST", "/appAssetLibraryImages", {"data": {"type": "appAssetLibraryImages",
             "attributes": {"fileName": f.parent.name + "_" + f.name, "fileSize": len(data), "category": "CREATIVE_ASSETS",
                            "referenceName": f"Ezan & Vakit {f.parent.name} {f.stem}"},
             "relationships": {"assetLibrary": {"data": {"type": "appAssetLibraries", "id": lib}}}}})["data"]
    for op in d["attributes"]["uploadOperations"]:
        hdr = {h["name"]: h["value"] for h in op.get("requestHeaders", [])}
        requests.request(op["method"], op["url"], headers=hdr, data=data[op["offset"]:op["offset"] + op["length"]],
                         timeout=300).raise_for_status()
    call("PATCH", f"/appAssetLibraryImages/{d['id']}", {"data": {"type": "appAssetLibraryImages", "id": d["id"],
         "attributes": {"uploaded": True}}})
    for _ in range(60):
        a = call("GET", f"/appAssetLibraryImages/{d['id']}")["data"]["attributes"]
        if a["state"] in ("PREPARE_FOR_SUBMISSION", "FAILED"):
            break
        time.sleep(10)
    print(f"  {f}: {a['state']} spec={a.get('specId')} {a.get('stateDetails') or ''}")
    if a["state"] != "PREPARE_FOR_SUBMISSION":
        raise RuntimeError("görsel işlenemedi")
    return d["id"], a["specId"]


def main():
    root = Path("docs/appstore/header")
    app = find_app(os.environ.get("BUNDLE_ID", "akin.ai2"))
    ver = find_version(app, os.environ.get("VERSION", "1.0.1"))
    lib = call("GET", f"/apps/{app}/assetLibrary")["data"]
    lib = (lib[0] if isinstance(lib, list) else lib)["id"]
    print("Asset Library:", lib)
    ref = refdata()
    htypes, stypes = pick_types(ref)
    for s in ref.get("imageSpecs", []):
        if any(("HEADER" in c or "SEARCH" in c) for c in s.get("compatiblePlacementTypes", [])):
            print("  spec:", s.get("shortName"), s.get("dimensions"), s.get("compatiblePlacementTypes"), "universal" if s.get("universalAsset") else "")
    vlocs = {l["attributes"]["locale"]: l["id"] for l in call("GET", f"/appStoreVersions/{ver}/appStoreVersionLocalizations")["data"]}

    for loc, folder in LOCALES.items():
        if loc not in vlocs:
            continue
        # Bu dildeki eski header/arama yerleşimlerini kaldır
        for p in call("GET", f"/appStoreVersionLocalizations/{vlocs[loc]}/placements", params={"limit": 200})["data"]:
            if p["attributes"]["placementType"] in htypes + stypes:
                call("DELETE", f"/appAssetLibraryPlacements/{p['id']}")
                print(f"  [{loc}] eski yerleşim silindi: {p['attributes']['placementType']} {p['attributes']['placementGroup']}")
        for kind, types in (("header", htypes), ("search", stypes)):
            f = root / folder / FILES[kind]
            img_id, spec = upload(lib, f)
            for pt in types:
                for g in groups_for(ref, pt, spec):
                    try:
                        call("POST", "/appAssetLibraryPlacements", {"data": {"type": "appAssetLibraryPlacements",
                             "attributes": {"placementType": pt, "placementGroup": g},
                             "relationships": {"image": {"data": {"type": "appAssetLibraryImages", "id": img_id}},
                                               "appStoreVersionLocalization": {"data": {"type": "appStoreVersionLocalizations", "id": vlocs[loc]}}}}})
                        print(f"  [{loc}] yerleştirildi: {pt} / {g}")
                    except RuntimeError as e:
                        print(f"  [{loc}] {pt} / {g} yerleştirilemedi: {str(e)[:300]}")
    for loc in LOCALES:
        if loc in vlocs:
            for p in call("GET", f"/appStoreVersionLocalizations/{vlocs[loc]}/placements", params={"limit": 200})["data"]:
                a = p["attributes"]
                if a["placementType"] in htypes + stypes:
                    print(f"  kontrol [{loc}] {a['placementType']} / {a['placementGroup']}: {a['state']}")
    print("Bitti. İncelemeye GÖNDERİLMEDİ.")


if __name__ == "__main__":
    main()
