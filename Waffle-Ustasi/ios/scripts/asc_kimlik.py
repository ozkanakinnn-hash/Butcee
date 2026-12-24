#!/usr/bin/env python3
"""Bundle kimliğini (yoksa) kaydeder. Uygulama kaydı API ile açılamaz: kullanıcı New App ile açar."""
import os

from asc_api import BUNDLE, call

have = [b for b in call("GET", f"/bundleIds?filter[identifier]={BUNDLE}&limit=200")["data"] if b["attributes"]["identifier"] == BUNDLE]
if not have:
    call("POST", "/bundleIds", {"data": {"type": "bundleIds", "attributes": {"identifier": BUNDLE, "name": os.environ.get("BUNDLE_NAME", "Waffle Ustasi"), "platform": "IOS"}}})
print("DURUM kimlik hazır:", BUNDLE)
