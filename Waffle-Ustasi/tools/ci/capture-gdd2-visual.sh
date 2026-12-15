#!/usr/bin/env bash
# Independent visual capture for GDD v2 stage 1; no Android/iOS build or production signing.
set -euo pipefail
project="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$project"
work="$(mktemp -d "${RUNNER_TEMP:-/tmp}/waffle-visual.XXXXXXXX")"
trap 'rm -rf -- "$work"' EXIT
export XDG_CONFIG_HOME="$work/config" XDG_DATA_HOME="$work/data" XDG_CACHE_HOME="$work/cache"
mkdir -p "$XDG_CONFIG_HOME" "$XDG_DATA_HOME" "$XDG_CACHE_HOME"
version=4.7.2
archive="Godot_v${version}-stable_linux.x86_64.zip"
url="https://github.com/godotengine/godot-builds/releases/download/${version}-stable/$archive"
expected=cadd3204e728a35d3f13adb7fd0d7902636b79f6b95c40c265eb73b6c35329e4
curl --fail --location --retry 3 --connect-timeout 20 --max-time 540 "$url" --output "$work/$archive"
printf '%s  %s\n' "$expected" "$work/$archive" | sha256sum -c -
python3 - "$work/$archive" "$work/godot" <<'PY'
import pathlib, shutil, sys, zipfile
with zipfile.ZipFile(sys.argv[1]) as archive:
    with archive.open("Godot_v4.7.2-stable_linux.x86_64") as src, open(sys.argv[2], "wb") as dst:
        shutil.copyfileobj(src,dst)
pathlib.Path(sys.argv[2]).chmod(0o755)
PY
godot="$work/godot"
"$godot" --version
"$godot" --headless --path "$project" --editor --import --quit
"$godot" --headless --path "$project" --script tests/test_gdd2_visual.gd | tee "$work/test.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$work/test.log"; then exit 3; fi
out="$project/build/gdd2-visual"
mkdir -p "$out"
[[ -x "$(command -v xvfb-run)" ]]
# Xvfb's normal authenticated local display; llvmpipe on CI, no screenshots from a mockup.
LIBGL_ALWAYS_SOFTWARE=1 timeout 90 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
  "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
  --resolution 1920x1080 --script tools/capture_visual_v2.gd -- "$out" 2>&1 | tee "$out/render.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/render.log"; then exit 3; fi
test -s "$out/Waffle-Ustasi-GDD2-Gercek-Oyun-Ekrani.png"
grep -F 'CAPTURE:' "$out/render.log"
(cd "$out" && sha256sum Waffle-Ustasi-GDD2-Gercek-Oyun-Ekrani.png > sha256.txt)
printf 'Source commit: %s\nActual Godot desktop viewport; prepared later-day QA fixture. Not an Android/iOS device screenshot.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
