#!/usr/bin/env bash
# Waffle Ustası derleme betiği.
#   tools/yayin/derle.sh test  CIKTI.apk            -> Google TEST reklamlı deneme APK'sı
#   tools/yayin/derle.sh yayin CIKTI.aab            -> mağaza paketi (data/ads.json kimlikleri şart)
#   tools/yayin/derle.sh yayin CIKTI.aab reklamsiz  -> reklam kitaplığı olmadan mağaza paketi
# Yayın imzası ortamdan okunur: KEYSTORE_PATH, KEY_ALIAS, KEYSTORE_PASSWORD.
# Çalışma kopyasına dokunmaz; geçici bir kopyada derler.
set -euo pipefail
mode="$1"; out="$(realpath -m "$2")"; opt="${3:-}"
project="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
godot="${GODOT:-godot}"
work="$(mktemp -d "${TMPDIR:-/tmp}/waffle.XXXXXX")"
trap 'rm -rf -- "$work"' EXIT
tar -C "$project" --exclude=./build --exclude=./android --exclude=./docs --exclude=./design --exclude=./addons/admob/ios -cf - . | tar -C "$work" -xf -
cd "$work"
case "$mode" in
  test) preset="Waffle Test Reklamli"; flag=--export-debug ;;
  yayin) preset="Waffle Yayin"; flag=--export-release
    : "${KEYSTORE_PATH:?}" "${KEY_ALIAS:?}" "${KEYSTORE_PASSWORD:?}"
    export GODOT_ANDROID_KEYSTORE_RELEASE_PATH="$KEYSTORE_PATH" GODOT_ANDROID_KEYSTORE_RELEASE_USER="$KEY_ALIAS" GODOT_ANDROID_KEYSTORE_RELEASE_PASSWORD="$KEYSTORE_PASSWORD" ;;
  *) echo "test ya da yayin yazın" >&2; exit 2 ;;
esac
python3 - "$mode" "$opt" <<'PY'
import json,re,sys
mode,opt=sys.argv[1:]
ads=json.load(open("data/ads.json"))["android"]
cfg=open("project.godot",encoding="utf-8").read()
if mode=="yayin" and opt=="reklamsiz":
    json.dump({"android":{"app_id":"","rewarded":""},"ios":{"app_id":"","rewarded":""}},open("data/ads.json","w"))
elif mode=="yayin":
    demo="ca-app-pub-3940256099942544"
    if not re.fullmatch(r"ca-app-pub-\d{16}~\d{8,12}",ads["app_id"]) or not re.fullmatch(r"ca-app-pub-\d{16}/\d{8,12}",ads["rewarded"]) or demo in ads["app_id"]+ads["rewarded"]:
        sys.exit("data/ads.json: Android reklam kimlikleri eksik ya da hatalı (app_id '~', rewarded '/' içerir).")
    if ads["app_id"].split("~")[0]!=ads["rewarded"].split("/")[0]:
        sys.exit("Uygulama ve reklam birimi kimliği farklı AdMob hesaplarına ait.")
    for kind in ("interstitial","open"):
        unit=ads.get(kind,"")
        if not unit: print("UYARI: Android",kind,"kimliği boş; o reklam gösterilmez.")
        elif not re.fullmatch(r"ca-app-pub-\d{16}/\d{8,12}",unit) or unit.split("/")[0]!=ads["app_id"].split("~")[0]:
            sys.exit(f"data/ads.json: Android {kind} kimliği hatalı.")
    cfg=re.sub(r'(general/android/app_id=)"[^"]*"',lambda m:m.group(1)+'"'+ads["app_id"]+'"',cfg)
    open("project.godot","w",encoding="utf-8").write(cfg)
PY
if [[ "$opt" == reklamsiz ]]; then
  rm -rf addons/admob
  # İnternet izni yalnızca reklam için var.
  python3 - <<'PY'
s=open("export_presets.cfg",encoding="utf-8").read()
i=s.index('name="Waffle Yayin"'); s=s[:i]+s[i:].replace("permissions/internet=true","permissions/internet=false")
open("export_presets.cfg","w",encoding="utf-8").write(s)
PY
else
  if [[ -f addons/admob/plugin.cfg ]]; then python3 tools/install_admob.py --native-only --platform android --enable
  else python3 tools/install_admob.py --native --platform android --enable; fi
fi
"$godot" --headless --path . --import >import.log 2>&1 || { tail -40 import.log; exit 3; }
mkdir -p "$(dirname "$out")"
"$godot" --headless --path . --install-android-build-template $flag "$preset" "$out"
test -s "$out"
echo "TAMAM: $out ($(du -h "$out" | cut -f1))"
