#!/usr/bin/env bash
# Isolated Waffle Ustasi offline test build for a Linux x86_64 GitHub-hosted runner.
set -euo pipefail
project="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$project"
version=4.7.2
tag="${version}-stable"
base="https://github.com/godotengine/godot-builds/releases/download/$tag"
engine="Godot_v${version}-stable_linux.x86_64.zip"
templates="Godot_v${version}-stable_export_templates.tpz"
engine_sha=cadd3204e728a35d3f13adb7fd0d7902636b79f6b95c40c265eb73b6c35329e4
templates_sha=f298490b8d44d934be425a5a65a51bf15f422428b229a06a6e11d9ffea248011
work="$(mktemp -d "${RUNNER_TEMP:-/tmp}/waffle-alpha4.XXXXXXXX")"
trap 'rm -rf -- "$work"' EXIT
export XDG_CONFIG_HOME="$work/config" XDG_DATA_HOME="$work/data" XDG_CACHE_HOME="$work/cache"
mkdir -p "$XDG_CONFIG_HOME/godot" "$XDG_DATA_HOME/godot" "$XDG_CACHE_HOME"
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
java="${JAVA_HOME:-}"
[[ -d "$sdk" && -x "$java/bin/javac" && -x "$java/bin/keytool" ]] || {
  echo "Complete JDK and Android SDK must be prepared by the runner" >&2; exit 2;
}
export ANDROID_SDK_ROOT="$sdk" ANDROID_HOME="$sdk"

download_verified() {
  local filename="$1" sha="$2"
  curl --fail --location --retry 3 --connect-timeout 20 --max-time 540 \
    "$base/$filename" --output "$work/$filename"
  printf '%s  %s\n' "$sha" "$work/$filename" | sha256sum -c -
}
# Digests pinned to official godotengine/godot-builds release 4.7.2-stable.
download_verified "$engine" "$engine_sha"
download_verified "$templates" "$templates_sha"
template_path="$XDG_DATA_HOME/godot/export_templates/${version}.stable"
mkdir -p "$template_path"
python3 - "$work/$engine" "$work/$templates" "$work" "$template_path" "$version" <<'PY'
import pathlib, shutil, sys, zipfile
engine, template, work, dest, version = sys.argv[1:]
work, dest = pathlib.Path(work), pathlib.Path(dest)
bin_name = f"Godot_v{version}-stable_linux.x86_64"
with zipfile.ZipFile(engine) as z:
    with z.open(bin_name) as source, (work / "godot").open("wb") as target:
        shutil.copyfileobj(source, target)
(work / "godot").chmod(0o755)
with zipfile.ZipFile(template) as z:
    for name in ("android_debug.apk", "version.txt"):
        # Extract exact known release members only. No arbitrary archive paths.
        matches = [member for member in z.namelist() if member == f"templates/{name}" or member == name]
        if len(matches) != 1:
            raise SystemExit(f"Expected one official export-template member: {name}")
        with z.open(matches[0]) as source, (dest / name).open("wb") as target:
            shutil.copyfileobj(source, target)
print("Verified official engine and Android debug template installed in isolated runner directory.")
PY
godot="$work/godot"
"$godot" --version
# Dedicated ephemeral test key. Never use store/release keys or repo secrets.
keystore="$work/waffle-debug.keystore"
"$java/bin/keytool" -genkeypair -keystore "$keystore" -storepass android -keypass android \
  -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 365 \
  -dname "CN=Waffle Ustasi Offline Test,O=Android Debug,C=US" -storetype JKS -noprompt
python3 - "$XDG_CONFIG_HOME/godot/editor_settings-4.7.tres" "$java" "$sdk" "$keystore" <<'PY'
import json, pathlib, sys
path, java, sdk, keystore = sys.argv[1:]
settings = {
    "export/android/java_sdk_path": java,
    "export/android/android_sdk_path": sdk,
    "export/android/debug_keystore": keystore,
    "export/android/debug_keystore_pass": "android",
}
text = "[gd_resource type=\"EditorSettings\" format=3]\n\n[resource]\n"
text += "".join(f"{k} = {json.dumps(v)}\n" for k, v in settings.items())
pathlib.Path(path).write_text(text, encoding="utf-8")
PY
python3 tools/build_android_alpha4.py --godot "$godot" --sdk "$sdk" --java-home "$java" --templates "$template_path"
# Import once; verify the high-value runtime test suites using the downloaded engine.
"$godot" --headless --path "$project" --editor --import --quit
for test in test_variety_traffic test_first_day_guide test_release_ads test_rewards_v122 test_ads test_dynamic_waffle test_equipment_v121 test_ui_v123 test_progression test_purchase_refill_v120 test_reference_counter test_stability_trace test_mobile_v106 test_playability_v105 test_game test_playfield test_phase8_art test_phase8_motion test_phase8_characters test_phase8_polish test_mobile test_full_revision test_five_systems test_kitchen_stage1 test_shop_stage2 test_customer_stage3 test_audio_stage4 test_remaining_stages test_branding; do
  log="$work/$test.log"
  if ! timeout 240 "$godot" --headless --path "$project" --script "tests/$test.gd" > "$log" 2>&1; then
    cat "$log"; exit 3
  fi
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$log"; then cat "$log"; exit 3; fi
  grep 'RESULT:' "$log"
done
python3 -m unittest discover -s tests -p test_android_preflight.py
output="$project/build/Waffle-Ustasi-v1.1.0-offline-test.apk"
python3 tools/build_android_alpha4.py --godot "$godot" --sdk "$sdk" --java-home "$java" --templates "$template_path" --preset "Android Waffle Full Test Offline Debug" --build --output "$output"
# Verify release labels and offline settings in the actual APK, not just the preset.
aapt="$(find "$sdk/build-tools" -mindepth 2 -maxdepth 2 -type f -name aapt -print | sort -V | tail -n 1)"
[[ -x "$aapt" ]]
badging="$("$aapt" dump badging "$output")"
permissions="$("$aapt" dump permissions "$output")"
grep -F "package: name='com.waffleustasi.game.qa.v123' versionCode='45' versionName='1.1.0-test'" <<< "$badging"
grep -F "'arm64-v8a'" <<< "$badging"
grep -F "'armeabi-v7a'" <<< "$badging"
if grep -Fq "android.permission.INTERNET" <<< "$permissions"; then
  echo "Offline APK unexpectedly has internet permission" >&2; exit 4
fi
{
  echo "Source commit: ${GITHUB_SHA:-local}"
  echo "Godot: $("$godot" --version)"
  echo "Offline test APK: $badging"
  echo "$permissions"
  echo "APK signature and ZIP alignment verified by build_android_alpha4.py."
  echo "Physical installation, audio, touch, FPS and gameplay NOT tested."
} > "$project/build/Waffle-Ustasi-v1.1.0-offline-test-validation.txt"
(cd "$project/build" && sha256sum "$(basename "$output")" > Waffle-Ustasi-v1.1.0-offline-test.sha256)
echo "Offline QA APK built and verified; simulated ads and coupon are QA-only."


