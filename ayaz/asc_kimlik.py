#!/usr/bin/env python3
"""Bundle kimliğini kaydeder. Kimlik önceden varsa ve Ayaz'a ait değilse durur: başka uygulamanın kimliğine el sürülmez.
Uygulama kaydı API ile açılamaz: kullanıcı New App ile açar."""
import sys
from asc_api import BUNDLE, app_record, call

have = [b for b in call("GET", f"/bundleIds?filter[identifier]={BUNDLE}&limit=200")["data"] if b["attributes"]["identifier"] == BUNDLE]
app = app_record()
if app and not app["attributes"]["name"].startswith("Ayaz"): sys.exit(f"DURDU: {BUNDLE} başka bir uygulamada kullanılıyor")
if have and not have[0]["attributes"]["name"].startswith("Ayaz"): sys.exit(f"DURDU: {BUNDLE} başka bir adla kayıtlı")
if not have:
    call("POST", "/bundleIds", {"data": {"type": "bundleIds", "attributes": {"identifier": BUNDLE, "name": "Ayaz", "platform": "IOS"}}})
print("DURUM kimlik hazır:", BUNDLE)
