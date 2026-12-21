#!/usr/bin/env bash
# Explicit QA-only build. Never signs a store release or changes a root workflow.
# Called by the existing Waffle visual job ONLY for the authorized QA marker.
set -euo pipefail
project="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
godot="$(realpath "$1")"
out="$(realpath "$2")"
mode="${3:-beta1}"
case "$mode" in
  beta1) ver=0.9.0-beta.1; code=11; offline_preset="Android GDD2 Beta 1 Offline Debug"; native_preset="Android Debug" ;;
  classic) ver=0.9.0-beta.2; code=12; offline_preset="Android Classic Layout QA Offline Debug"; native_preset="Android Classic Layout QA AdMob Debug" ;;
  gestures) ver=0.9.0-beta.3; code=13; offline_preset="Android Counter Gestures QA Offline Debug"; native_preset="Android Counter Gestures QA AdMob Debug" ;;
  v123) ver=1.0.23-test; code=43; offline_preset="Android Waffle Full Test Offline Debug"; native_preset="Android Waffle Reward QA AdMob Debug" ;;
  *) echo "Unknown QA build variant: $mode" >&2; exit 2 ;;
esac
beta="beta1"
[[ "$mode" != classic ]] || beta="beta2"
[[ "$mode" != gestures ]] || beta="beta3"
base="waffle-ustasi-v09-$beta"
report="Waffle-v09-$beta"
offline_id="com.waffleustasi.game.offline.gdd2$beta"
native_id="com.waffleustasi.game.adstest.gdd2$beta"
if [[ "$mode" == v123 ]]; then
  base="Waffle-Ustasi-v1.0.23"; report="$base"; native_id="com.waffleustasi.game.qa.ads.v123"
fi

work="$(mktemp -d "${RUNNER_TEMP:-/tmp}/waffle-beta1.XXXXXXXX")"
trap 'rm -rf -- "$work"' EXIT
export XDG_CONFIG_HOME="$work/config" XDG_DATA_HOME="$work/data" XDG_CACHE_HOME="$work/cache"
mkdir -p "$XDG_CONFIG_HOME/godot" "$XDG_DATA_HOME/godot" "$XDG_CACHE_HOME" "$out"
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-/usr/local/lib/android/sdk}}"
java=""
# Godot's Gradle 8.11.1 template cannot run on the runner's JDK 25.
# Prefer the runner's supported JDK 17; allow JDK 21 as a fallback.
for candidate in "${JAVA_HOME_17_X64:-}" /usr/lib/jvm/temurin-17-jdk-amd64 /usr/lib/jvm/java-17-openjdk-amd64 "${JAVA_HOME_21_X64:-}" /usr/lib/jvm/temurin-21-jdk-amd64 "${JAVA_HOME:-}"; do
  [[ -x "$candidate/bin/javac" && -x "$candidate/bin/keytool" ]] || continue
  if "$candidate/bin/java" -version 2>&1 | grep -Eq 'version "(17|21)([."]|$)'; then java="$candidate"; break; fi
done
if [[ -z "$java" ]]; then
  # Hosted Ubuntu runner only, not the user's machine.
  sudo apt-get update
  sudo apt-get install -y --no-install-recommends openjdk-17-jdk-headless
  java=/usr/lib/jvm/java-17-openjdk-amd64
fi
[[ -d "$sdk" && -x "$java/bin/javac" && -x "$java/bin/keytool" ]]
export ANDROID_HOME="$sdk" ANDROID_SDK_ROOT="$sdk" JAVA_HOME="$java"
export PATH="$java/bin:$PATH"
export GRADLE_OPTS="-Dorg.gradle.java.home=$java"
"$JAVA_HOME/bin/java" -version
sdkmanager="$sdk/cmdline-tools/latest/bin/sdkmanager"
if [[ ! -x "$sdk/build-tools/36.1.0/apksigner" || ! -f "$sdk/platforms/android-36/android.jar" || ! -x "$sdk/platform-tools/adb" ]]; then
  [[ -x "$sdkmanager" ]]
  "$sdkmanager" --sdk_root="$sdk" --install "platform-tools" "platforms;android-36" "build-tools;36.1.0" </dev/null
fi
bt="$sdk/build-tools/36.1.0"
[[ -x "$bt/aapt" && -x "$bt/apksigner" && -x "$bt/zipalign" ]]
version=4.7.2
templates="Godot_v${version}-stable_export_templates.tpz"
url="https://github.com/godotengine/godot-builds/releases/download/${version}-stable/$templates"
digest=f298490b8d44d934be425a5a65a51bf15f422428b229a06a6e11d9ffea248011
curl --fail --location --retry 2 --connect-timeout 20 --max-time 300 "$url" --output "$work/$templates"
printf '%s  %s\n' "$digest" "$work/$templates" | sha256sum -c -
template_path="$XDG_DATA_HOME/godot/export_templates/${version}.stable"
mkdir -p "$template_path"
python3 - "$work/$templates" "$template_path" <<'PY'
import pathlib, shutil, sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as archive:
    for name in ("android_debug.apk","android_source.zip","version.txt"):
        matches=[n for n in archive.namelist() if n in (name,f"templates/{name}")]
        if len(matches)!=1: raise SystemExit(f"Missing or duplicate official member {name}")
        with archive.open(matches[0]) as src, (pathlib.Path(sys.argv[2])/name).open("wb") as dst:
            shutil.copyfileobj(src,dst)
PY
keystore="$work/debug.keystore"
"$java/bin/keytool" -genkeypair -keystore "$keystore" -storepass android -keypass android \
  -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 365 \
  -dname "CN=Waffle Ustasi QA Beta 1,O=Android Debug,C=US" -storetype JKS -noprompt
python3 - "$XDG_CONFIG_HOME/godot/editor_settings-4.7.tres" "$java" "$sdk" "$keystore" <<'PY'
import json,pathlib,sys
path,java,sdk,keystore=sys.argv[1:]
settings={"export/android/java_sdk_path":java,"export/android/android_sdk_path":sdk,
          "export/android/debug_keystore":keystore,"export/android/debug_keystore_pass":"android"}
pathlib.Path(path).write_text('[gd_resource type="EditorSettings" format=3]\n\n[resource]\n'+
    ''.join(f'{k} = {json.dumps(v)}\n' for k,v in settings.items()),encoding="utf-8")
PY
verify(){
  local apk="$1" package="$2" mode="$3"
  "$bt/apksigner" verify --verbose "$apk" || return 4
  "$bt/zipalign" -c 4 "$apk" || return 4
  local badging permissions
  badging="$("$bt/aapt" dump badging "$apk")" || return 4
  permissions="$("$bt/aapt" dump permissions "$apk")" || return 4
  grep -F "package: name='$package' versionCode='$code' versionName='$ver'" <<< "$badging" || return 4
  grep -F "'arm64-v8a'" <<< "$badging" || return 4
  grep -F "'armeabi-v7a'" <<< "$badging" || return 4
  if [[ "$mode" == "offline" ]]; then
    if grep -Fq "android.permission.INTERNET" <<< "$permissions"; then return 4; fi
  else
    grep -F "android.permission.INTERNET" <<< "$permissions" || return 4
    "$bt/aapt" dump xmltree "$apk" AndroidManifest.xml > "$work/manifest.txt" || return 4
    grep -F 'com.google.android.gms.ads.APPLICATION_ID' "$work/manifest.txt" || return 4
    grep -F 'ca-app-pub-3940256099942544~3347511713' "$work/manifest.txt" || return 4
    # Poing v5.1.0 uses Google's Next-Gen SDK (not the legacy GMS path).
    # Assert actual DEX class definitions and every bridge's registration.
    for plugin in PoingGodotAdMob PoingGodotAdMobRewardedAd PoingGodotAdMobConsentInformation PoingGodotAdMobUserMessagingPlatform; do
      grep -F "org.godotengine.plugin.v2.$plugin" "$work/manifest.txt" || return 4
    done
    python3 "$project/tools/verify_admob_dex.py" "$apk" || return 4
  fi
  printf '%s\n%s\n' "$badging" "$permissions"
}
cd "$project"
if [[ "$mode" != v123 ]]; then
offline="$work/$base-offline.apk"
python3 tools/build_android_alpha4.py --godot "$godot" --sdk "$sdk" --java-home "$java" --templates "$template_path" --preset "$offline_preset" --build --output "$offline"
{
  echo "Source commit: ${GITHUB_SHA:-local}"
  echo "Godot: $("$godot" --version)"
  verify "$offline" "$offline_id" offline
  echo "Offline APK is signed and aligned. No internet permission or AdMob runtime."
  echo "Physical installation, FPS, audio and touch NOT verified."
} > "$work/offline-validation.txt"
mv "$offline" "$out/"
mv "$work/offline-validation.txt" "$out/$report-offline-validation.txt"
(cd "$out" && sha256sum "$base-offline.apk" > $report-offline.sha256)
echo "OFFLINE_BUILD=verified" > "$out/$report-build-status.txt"
else
  echo "OFFLINE_BUILD=separate_verified_job" > "$out/$report-build-status.txt"
fi

# Native SDK build is isolated from the offline project and its artifacts.
# A network/Gradle/time-limit failure leaves the validated offline APK intact.
native_project="$work/native-project"
mkdir -p "$native_project"
tar --exclude='./.godot' --exclude='./build' --exclude='./docs' --exclude='./design' --exclude='./android' -cf - . | tar -xf - -C "$native_project"
native="$work/$base-admob-test.apk"
if (
  set -e
  cd "$native_project"
  if [[ -f addons/admob/plugin.cfg ]]; then
    python3 tools/install_admob.py --native-only --enable || exit 5
  else
    python3 tools/install_admob.py --native --enable || exit 5
  fi
  "$godot" --headless --path . --editor --import --quit || exit 5
  timeout 420 "$godot" --headless --path . --install-android-build-template --export-debug "$native_preset" "$native"
) > "$out/$report-admob-build.log" 2>&1 && (
  set -e
  {
    echo "Source commit: ${GITHUB_SHA:-local}"
    verify "$native" "$native_id" native || { cat "$work/native-validation.txt" >> "$out/$report-admob-build.log"; exit 4; }
    echo "Demo SDK compiled; no production ads. Device advertisement display NOT verified."
  } > "$work/native-validation.txt"
); then
  mv "$native" "$out/"
  mv "$work/native-validation.txt" "$out/$report-admob-validation.txt"
  (cd "$out" && sha256sum "$base-admob-test.apk" > $report-admob.sha256)
  echo "ADMOB_BUILD=verified" >> "$out/$report-build-status.txt"
else
  echo "ADMOB_BUILD=not_verified (see $report-admob-build.log)" >> "$out/$report-build-status.txt"
fi
cat "$out/$report-build-status.txt"

