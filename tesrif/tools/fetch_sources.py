#!/usr/bin/env python3
"""catalog/sources.json içindeki kaynak görselleri Wikimedia Commons'tan catalog/src/ klasörüne indirir (depoya girmez)."""
import json, os, subprocess, time
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__))); OUT = os.path.join(ROOT, "catalog/src"); os.makedirs(OUT, exist_ok=True)
for k, v in json.load(open(os.path.join(ROOT, "catalog/sources.json"))).items():
    f = f"{OUT}/{k}.jpg"
    if os.path.exists(f): continue
    url = f"https://thumb.wikimedia.org/wikipedia/commons/thumb/{v['yol']}/{v['genislik']}px-{v['yol'].split('/')[-1]}"
    for n in range(5):
        c = subprocess.run(["curl", "-s", "-m", "60", "-A", "photo-catalog-builder/1.0", "-o", f + ".tmp", "-w", "%{http_code}", url], capture_output=True, text=True).stdout
        if c == "200": break
        time.sleep(10)
    else: raise SystemExit(f"{k}: HTTP {c}")
    im = Image.open(f + ".tmp").convert("RGB")
    if "kirp" in v: x, y, x2, y2 = v["kirp"]; im = im.crop((round(x * im.width), round(y * im.height), round(x2 * im.width), round(y2 * im.height)))
    im.save(f, quality=95); os.remove(f + ".tmp"); print(k, im.size); time.sleep(.3)
