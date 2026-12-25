#!/usr/bin/env python3
"""Geçici iOS derleme kopyasını reklama göre hazırlar: ios_reklam.py gercek|deneme|prova|kapali SÜRÜM (depoda çalıştırma).
prova: yayındaki paketin aynısı (gerçek kimlik, release) + deneme betiği; yalnız simülatör, yüklenemez."""
import json, re, shutil, subprocess, sys

mode, version = sys.argv[1:3]
assert mode in ("gercek", "deneme", "prova", "kapali"), mode
DEMO = "ca-app-pub-3940256099942544"
shutil.rmtree("addons/admob", ignore_errors=True)
ads = json.load(open("data/ads.json"))
if mode in ("gercek", "prova"):
    app, unit = ads["ios"]["app_id"], ads["ios"]["rewarded"]
    if not re.fullmatch(r"ca-app-pub-\d{16}~\d{8,12}", app) or not re.fullmatch(r"ca-app-pub-\d{16}/\d{8,12}", unit) or DEMO in app + unit:
        sys.exit("::error::data/ads.json: iOS reklam kimlikleri eksik ya da hatalı (app_id '~', rewarded '/' içerir)")
    if app.split("~")[0] != unit.split("/")[0]:
        sys.exit("::error::iOS uygulama ve reklam birimi farklı yayıncıya ait")
    if app == ads["android"]["app_id"] or unit == ads["android"]["rewarded"]:
        sys.exit("::error::iOS için Android kimliği girilmiş; AdMob'da ayrı iOS uygulaması gerekir")
    for kind in ("interstitial", "open"):
        other = ads["ios"].get(kind, "")
        if not other:
            print(f"::warning::iOS {kind} kimliği boş; o reklam gösterilmez")
        elif not re.fullmatch(r"ca-app-pub-\d{16}/\d{8,12}", other) or other.split("/")[0] != app.split("~")[0]:
            sys.exit(f"::error::iOS {kind} kimliği hatalı")
if mode != "kapali":
    subprocess.run([sys.executable, "tools/install_admob.py", "--native", "--platform", "ios", "--enable"], check=True)
else:
    ads["ios"] = {"app_id": "", "rewarded": ""}
    json.dump(ads, open("data/ads.json", "w"))
cfg = open("project.godot", encoding="utf-8").read()
cfg = re.sub(r'(?m)^config/version=.*$', f'config/version="{version}"', cfg)
if mode in ("gercek", "prova"):
    cfg, n = re.subn(r'(general/ios/app_id=)"[^"]*"', lambda m: f'{m[1]}"{app}"', cfg)
    assert n == 1, n
if mode in ("deneme", "prova"):
    shutil.copy("tools/ci/ios_reklam_deneme.gd", "scripts/ios_reklam_deneme.gd")
    line = 'ReklamDeneme="*res://scripts/ios_reklam_deneme.gd"\n'
    cfg = cfg.replace("[autoload]\n", "[autoload]\n\n" + line, 1) if "[autoload]\n" in cfg else cfg + "\n[autoload]\n\n" + line
open("project.godot", "w", encoding="utf-8").write(cfg)
print("DURUM reklam:", mode)
