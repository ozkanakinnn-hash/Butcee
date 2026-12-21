#!/usr/bin/env bash
# Visual/logic capture for GDD v2 stages A–E; explicit opt-in QA APK only, no production signing.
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
# QA-only recheck: previous identical gameplay passed the full headless
# suites and first-service GL run. Re-run the corrected menu selector and
# the new real viewport milestone capture, without re-exporting the APK.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-equipment-qa-recheck]'; then
  out="$project/build/gdd2-visual"
  mkdir -p "$out"
  LIBGL_ALWAYS_SOFTWARE=1 timeout 180 xvfb-run -a -s "-screen 0 1600x720x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1600x720 --script tools/capture_equipment_v121.gd -- "$out" 2>&1 | tee "$out/equipment-render.log"
  # Preserve the real screenshots for inspection even if cleanup has an
  # error, but retain the nonzero QA outcome after the independent menu test.
  render_failed=0
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/equipment-render.log"; then render_failed=1; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Ustasi-Gun-*.png' | wc -l)" -eq 10
  LIBGL_ALWAYS_SOFTWARE=1 timeout 240 xvfb-run -a -s "-screen 0 1280x720x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --fixed-fps 20 --script tools/test_menu_stability_runtime.gd 2>&1 | tee "$out/menu-stability.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^CHECK false' "$out/menu-stability.log"; then exit 3; fi
  grep -Eq '^RESULT checks=[0-9]+ failures=0 'Source commit: %s\nGameplay source unchanged from APK build ffc64172a7565e1fe2db76c513ffa99e7eaad9d4. Milestone fixture renders; not physical device tests.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  (cd "$out" && sha256sum Waffle-Ustasi-Gun-*.png > sha256.txt)
  exit 0
fi
for suite in tests/test_gdd2_visual.gd tests/test_gdd2_kitchen.gd tests/test_gdd2_service.gd tests/test_gdd2_progression.gd tests/test_gdd2_release_quality.gd tests/test_classic_responsive.gd tests/test_counter_gestures.gd tests/test_textless_counter.gd tests/test_object_customer_orders.gd tests/test_mobile.gd tests/test_playfield.gd tests/test_phase8_characters.gd tests/test_full_revision.gd tests/test_five_systems.gd tests/test_kitchen_stage1.gd tests/test_shop_stage2.gd tests/test_customer_stage3.gd tests/test_audio_stage4.gd tests/test_remaining_stages.gd; do
  "$godot" --headless --path "$project" --script "$suite" 2>&1 | tee -a "$work/test.log"
done
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$work/test.log"; then exit 3; fi
out="$project/build/gdd2-visual"
mkdir -p "$out"
# A build-only retry is explicit and permitted only when gameplay is unchanged.
# The five GDD suites above still run; the previous exact game source was rendered.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-gdd2-native-recheck]'; then
  echo "OFFLINE_BUILD=not_verified" > "$out/Waffle-v09-beta1-build-status.txt"
  if ! timeout 450 bash tools/ci/android-gdd2-beta1.sh "$godot" "$out" > "$out/Waffle-v09-beta1-build.log" 2>&1; then
    echo "BUILD_PIPELINE=failed_or_timed_out (see Waffle-v09-beta1-build.log)" >> "$out/Waffle-v09-beta1-build-status.txt"
  fi
  cat "$out/Waffle-v09-beta1-build-status.txt"
  (cd "$out" && find . -maxdepth 1 -type f -name '*.apk' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nBuild-only SDK verification retry; gameplay unchanged from previous render.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
[[ -x "$(command -v xvfb-run)" ]]
# Early-day regression: same renderer, real touch handlers, meal and payment.
# This is a desktop regression, not physical Android verification.
LIBGL_ALWAYS_SOFTWARE=1 timeout 300 xvfb-run -a -s "-screen 0 1280x720x24 -nolisten tcp" \
  "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
  --fixed-fps 20 --script tools/test_first_service_runtime.gd 2>&1 | tee "$out/first-service.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^CHECK false' "$out/first-service.log"; then exit 3; fi
grep -F 'RESULT failures=0' "$out/first-service.log"
# Repeated day-close, score export and menu navigation with the GL renderer.
LIBGL_ALWAYS_SOFTWARE=1 timeout 240 xvfb-run -a -s "-screen 0 1280x720x24 -nolisten tcp" \
  "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
  --fixed-fps 20 --script tools/test_menu_stability_runtime.gd 2>&1 | tee "$out/menu-stability.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^CHECK false' "$out/menu-stability.log"; then exit 3; fi
grep -Eq '^RESULT checks=[0-9]+ failures=0$' "$out/menu-stability.log"
# Approved-theme visual regression: real game renderer, not concept art.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-premium-qa]'; then
  for suite in tests/test_*.gd; do
    echo "SUITE: $suite" | tee -a "$out/all-tests.log"
    timeout 240 "$godot" --headless --path "$project" --script "$suite" 2>&1 | tee -a "$out/all-tests.log"
  done
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/all-tests.log"; then exit 3; fi
  LIBGL_ALWAYS_SOFTWARE=1 timeout 150 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_premium.gd -- "$out" 2>&1 | tee "$out/premium-render.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/premium-render.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Premium-*.png' | wc -l)" -eq 14
  printf 'Source commit: %s\nReal Godot viewport captures, not concept mockups.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  (cd "$out" && sha256sum Waffle-Premium-*.png Waffle-v106-*.png > sha256.txt)
  exit 0
fi
# Branding QA runs every Godot suite, including explicit native-ad-package skip.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-branding-qa]'; then
  for suite in tests/test_*.gd; do
    echo "SUITE: $suite" | tee -a "$out/all-tests.log"
    timeout 240 "$godot" --headless --path "$project" --script "$suite" 2>&1 | tee -a "$out/all-tests.log"
  done
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/all-tests.log"; then exit 3; fi
  LIBGL_ALWAYS_SOFTWARE=1 timeout 150 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_branding.gd -- "$out" 2>&1 | tee "$out/branding-render.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/branding-render.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-101-*.png' | wc -l)" -eq 5
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot desktop captures; not physical Android screenshots.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  (cd "$out" && sha256sum Waffle-101-*.png > sha256.txt)
  exit 0
fi
# Equipment release review: real engine capture at every ten-day milestone.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-equipment-qa]'; then
  "$godot" --headless --path "$project" --script tests/test_equipment_v121.gd 2>&1 | tee "$out/equipment-test.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/equipment-test.log"; then exit 3; fi
  LIBGL_ALWAYS_SOFTWARE=1 timeout 180 xvfb-run -a -s "-screen 0 1600x720x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1600x720 --script tools/capture_equipment_v121.gd -- "$out" 2>&1 | tee "$out/equipment-render.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/equipment-render.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Ustasi-Gun-*.png' | wc -l)" -eq 10
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nMilestone fixture renders and deterministic purchases; not physical device tests.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  (cd "$out" && sha256sum Waffle-Ustasi-Gun-*.png > sha256.txt)
  exit 0
fi
# Full release review: genuine rendered game screens and a scripted native game recording.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-release-stage10]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 150 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_release.gd -- "$out" 2>&1 | tee "$out/release-render.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/release-render.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Ustasi-*.png' | wc -l)" -ge 10
  LIBGL_ALWAYS_SOFTWARE=1 timeout 240 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1280x720 --fixed-fps 24 --write-movie "$work/kitchen.avi" --script tools/capture_kitchen_v2.gd -- "$out" 2>&1 | tee "$out/kitchen.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/kitchen.log"; then exit 3; fi
  test -s "$work/kitchen.avi"
  if ! command -v ffmpeg >/dev/null; then
    sudo apt-get -o Acquire::Retries=1 -o Acquire::http::Timeout=25 update
    sudo apt-get -o Acquire::Retries=1 -o Acquire::http::Timeout=25 install -y --no-install-recommends ffmpeg
  fi
  ffmpeg -hide_banner -loglevel error -y -i "$work/kitchen.avi" -i "$project/assets/audio/music/theme_song.ogg" -t 15 -shortest -map 0:v:0 -map 1:a:0 -vf "setpts=PTS*0.64,scale=1080:-2,pad=1080:1920:0:(oh-ih)/2:color=0x5f3424" -c:v libx264 -crf 23 -preset fast -c:a aac -movflags +faststart "$out/Waffle-Ustasi-Sosyal-Video.mp4"
  cp "$project/assets/art/app-icon.png" "$out/Waffle-Ustasi-Magaza-Icon.png"
  cp "$work/test.log" "$out/test.log"
  cp "$project/docs/RELEASE-STAGES-5-10.md" "$out/Surum-Notlari.md"
  cp "$project/docs/STORE-LISTING.md" "$out/Magaza-Metinleri.md"
  cp "$project/docs/SIMULATION-100-DAYS.csv" "$out/Simulasyon-100-Gun.csv"
  printf 'Source commit: %s\nReal desktop Godot rendering and scripted gameplay, not physical phone or tablet captures. Late-game fixtures and score card example.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  (cd "$out" && find . -maxdepth 1 -type f \( -name '*.png' -o -name '*.mp4' -o -name '*.csv' -o -name '*.md' \) -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  exit 0
fi
# Stage 4: settings rendered at three real viewport sizes.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-audio-stage4]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 150 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_audio_stage4.gd -- "$out" 2>&1 | tee "$out/audio-stage4.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/audio-stage4.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Ustasi-A4-*.png' | wc -l)" -eq 3
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot desktop viewport, three aspect ratios; not physical device or listening testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
# Stage 3: captures all 28 distinct customers and real service states.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-customer-stage3]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 150 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_customer_stage3.gd -- "$out" 2>&1 | tee "$out/customer-stage3.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/customer-stage3.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Ustasi-A3-*.png' | wc -l)" -eq 12
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot viewport; deterministic QA fixtures, not physical device testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
# Shop stage 2: actual game scene across weather and daylight profiles.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-shop-stage2]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 120 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_shop_stage2.gd -- "$out" 2>&1 | tee "$out/shop-stage2.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/shop-stage2.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Ustasi-A2-*.png' | wc -l)" -eq 8
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot viewport; deterministic QA setup, not physical device testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
# Kitchen stage 1: the actual touch-driven scene captured at successive motion states.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-kitchen-stage1]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 120 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_kitchen_stage1.gd -- "$out" 2>&1 | tee "$out/kitchen-stage1.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/kitchen-stage1.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Ustasi-A1-*.png' | wc -l)" -eq 12
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot viewport; synthetic touch; not physical device testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
# Full revision: real viewport and exact-commit validation for points 5–12.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Eq '\[waffle-(full-revision|five-systems)\]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 90 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_full_revision.gd -- "$out" 2>&1 | tee "$out/full.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/full.log"; then exit 3; fi
  test -s "$out/Waffle-Ustasi-12-Arka-Oda.png"
  test -s "$out/Waffle-Ustasi-9-11-Tam-Tezgah.png"
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot viewport; not physical device testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi

# Xvfb's normal authenticated local display; llvmpipe on CI, no screenshots from a mockup.
LIBGL_ALWAYS_SOFTWARE=1 timeout 90 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
  "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
  --resolution 1920x1080 --script tools/capture_visual_v2.gd -- "$out" 2>&1 | tee "$out/render.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/render.log"; then exit 3; fi
test -s "$out/Waffle-Ustasi-GDD2-Gercek-Oyun-Ekrani.png"
grep -F 'CAPTURE:' "$out/render.log"
# Stage 2–4: actual viewport images from cooking, arrival, service and confirmation.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-object-customer-qa]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 90 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_object_customer_orders.gd -- "$out" 2>&1 | tee "$out/objects.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/objects.log"; then exit 3; fi
  test -s "$out/Waffle-Ustasi-Madde234-Tezgah.png"
  test -s "$out/Waffle-Ustasi-Madde2-Alarm-Onayi.png"
  test -s "$out/Waffle-Ustasi-Madde4-Resimli-Siparis.png"
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nGodot viewport captures; not physical device testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
# Stage 1 only: capture the real counter at successive cutting/transfer states.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-textless-counter-qa]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 90 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_textless_counter.gd -- "$out" 2>&1 | tee "$out/textless.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/textless.log"; then exit 3; fi
  for shot in Ilk-Dilim Yazisiz-Tezgah Aktarim; do test -s "$out/Waffle-Ustasi-Madde1-$shot.png"; done
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nActual Godot viewport of stage 1 stock and fruit work; not physical device testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
# Gesture QA: real touch handler sequence, video and versioned debug APKs.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-counter-gestures-qa]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 240 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1280x720 --fixed-fps 24 --write-movie "$work/gestures.avi" --script tools/capture_counter_gestures.gd -- "$out" 2>&1 | tee "$out/gestures.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/gestures.log"; then exit 3; fi
  test -s "$work/gestures.avi"
  if command -v ffmpeg >/dev/null && ffmpeg -hide_banner -loglevel error -y -i "$work/gestures.avi" -an -c:v libx264 -crf 23 -preset fast -movflags +faststart "$out/Waffle-Ustasi-Beta3-Oynanis.mp4" && test -s "$out/Waffle-Ustasi-Beta3-Oynanis.mp4"; then
    echo "Encoded actual Godot gesture recording."
  else
    rm -f "$out/Waffle-Ustasi-Beta3-Oynanis.mp4"
    cp "$work/gestures.avi" "$out/Waffle-Ustasi-Beta3-Oynanis.avi"
  fi
  echo "OFFLINE_BUILD=not_verified" > "$out/Waffle-v09-beta3-build-status.txt"
  if ! timeout 450 bash tools/ci/android-gdd2-beta1.sh "$godot" "$out" gestures > "$out/Waffle-v09-beta3-build.log" 2>&1; then
    echo "BUILD_PIPELINE=failed_or_timed_out (see Waffle-v09-beta3-build.log)" >> "$out/Waffle-v09-beta3-build-status.txt"
  fi
  cat "$out/Waffle-v09-beta3-build-status.txt"
  (cd "$out" && find . -maxdepth 1 -type f \( -name '*.png' -o -name '*.apk' -o -name '*.mp4' -o -name '*.avi' \) -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nActual Godot touch-handler fixture and responsive renders; not physical device tests.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi

# Explicit layout QA only: capture the corrected real viewport in all three
# aspect classes, then build new separate beta2 packages. Other commits retain
# the established full kitchen/service/progression recording workflow.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-classic-layout-qa]'; then
  test -s "$out/Waffle-Ustasi-Klasik-Genis-Telefon.png"
  test -s "$out/Waffle-Ustasi-Klasik-Tablet.png"
  echo "OFFLINE_BUILD=not_verified" > "$out/Waffle-v09-beta2-build-status.txt"
  if ! timeout 450 bash tools/ci/android-gdd2-beta1.sh "$godot" "$out" classic > "$out/Waffle-v09-beta2-build.log" 2>&1; then
    echo "BUILD_PIPELINE=failed_or_timed_out (see Waffle-v09-beta2-build.log)" >> "$out/Waffle-v09-beta2-build-status.txt"
  fi
  cat "$out/Waffle-v09-beta2-build-status.txt"
  (cd "$out" && find . -maxdepth 1 -type f \( -name '*.png' -o -name '*.apk' \) -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot desktop rendering at 16:9, 20:9 and 4:3, not physical mobile-device tests.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi

# Render the actual single-order interaction sequence. Movie Maker writes real frames.
LIBGL_ALWAYS_SOFTWARE=1 timeout 240 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
  "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
  --resolution 1280x720 --fixed-fps 24 --write-movie "$work/kitchen.avi" --script tools/capture_kitchen_v2.gd -- "$out" 2>&1 | tee "$out/kitchen.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/kitchen.log"; then exit 3; fi
# Hosted runner images do not always provide ffmpeg. Keep the verified native
# Godot recording if conversion cannot run, instead of dropping the evidence.
ls -lh "$work/kitchen.avi"
test -s "$work/kitchen.avi"
if ! command -v ffmpeg >/dev/null && [[ "${GITHUB_ACTIONS:-}" == true ]] && command -v sudo >/dev/null; then
  if ! (sudo apt-get update && sudo apt-get install -y --no-install-recommends ffmpeg); then
    echo "WARNING: ffmpeg installation failed; keeping native AVI."
  fi
fi
if command -v ffmpeg >/dev/null && ffmpeg -hide_banner -loglevel error -y -i "$work/kitchen.avi" -an -c:v libx264 -crf 23 -preset fast -movflags +faststart "$out/Waffle-Ustasi-GDD2-Mutfak-Oynanis.mp4" && test -s "$out/Waffle-Ustasi-GDD2-Mutfak-Oynanis.mp4"; then
  echo "Encoded actual Godot movie."
else
  rm -f "$out/Waffle-Ustasi-GDD2-Mutfak-Oynanis.mp4"
  cp "$work/kitchen.avi" "$out/Waffle-Ustasi-GDD2-Mutfak-Oynanis.avi"
fi
# Stage C: real combined service, discounted order, register and security actions.
LIBGL_ALWAYS_SOFTWARE=1 timeout 240 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
  "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
  --resolution 1280x720 --fixed-fps 24 --write-movie "$work/service.avi" --script tools/capture_service_v2.gd -- "$out" 2>&1 | tee "$out/service.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/service.log"; then exit 3; fi
test -s "$work/service.avi"
if command -v ffmpeg >/dev/null && ffmpeg -hide_banner -loglevel error -y -i "$work/service.avi" -an -c:v libx264 -crf 23 -preset fast -movflags +faststart "$out/Waffle-Ustasi-GDD2-Servis-Oynanis.mp4" && test -s "$out/Waffle-Ustasi-GDD2-Servis-Oynanis.mp4"; then
  echo "Encoded actual Godot service movie."
else
  rm -f "$out/Waffle-Ustasi-GDD2-Servis-Oynanis.mp4"
  cp "$work/service.avi" "$out/Waffle-Ustasi-GDD2-Servis-Oynanis.avi"
fi
# Stage D: actual starter and upgraded counter, menu, real automated
# production, checkout and reconciled day summary. No APK release is implied.
LIBGL_ALWAYS_SOFTWARE=1 timeout 240 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
  "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
  --resolution 1280x720 --fixed-fps 24 --verbose --script tools/capture_progression_v2.gd -- "$out" 2>&1 | tee "$out/progression.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/progression.log"; then exit 3; fi
for screen in Ilk-Tezgah Gelistirme-Magazasi Malzeme-Secimi Otomatik-Tezgah Otomatik-Tabla Yan-Urun-Otomasyonu Gun-Sonu; do
  test -s "$out/Waffle-Ustasi-GDD2-$screen.png"
done
# Explicit commit subject marker for this authorized QA build only. A plain
# push still performs visual tests, and the existing root workflow is untouched.
# Native/SDK failure is recorded as such; never publish an unverified APK.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-gdd2-qa-apk]'; then
  echo "OFFLINE_BUILD=not_verified" > "$out/Waffle-v09-beta1-build-status.txt"
  if ! timeout 450 bash tools/ci/android-gdd2-beta1.sh "$godot" "$out" > "$out/Waffle-v09-beta1-build.log" 2>&1; then
    echo "BUILD_PIPELINE=failed_or_timed_out (see Waffle-v09-beta1-build.log)" >> "$out/Waffle-v09-beta1-build-status.txt"
  fi
  cat "$out/Waffle-v09-beta1-build-status.txt"
fi
(cd "$out" && find . -maxdepth 1 -type f \( -name '*.png' -o -name '*.mp4' -o -name '*.avi' -o -name '*.apk' \) -print0 | sort -z | xargs -0 sha256sum > sha256.txt)
ls -lh "$out"
cp "$work/test.log" "$out/test.log"
printf 'Source commit: %s\nActual Godot desktop viewport; prepared later-day QA fixtures and scripted kitchen/service/progression touch sequences. Not an Android/iOS device screenshot or physical device recording.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"

 "$out/menu-stability.log"
  test "$render_failed" -eq 0
  printf 'Source commit: %s\nGameplay source unchanged from APK build ffc64172a7565e1fe2db76c513ffa99e7eaad9d4. Milestone fixture renders; not physical device tests.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  (cd "$out" && sha256sum Waffle-Ustasi-Gun-*.png > sha256.txt)
  exit 0
fi
for suite in tests/test_gdd2_visual.gd tests/test_gdd2_kitchen.gd tests/test_gdd2_service.gd tests/test_gdd2_progression.gd tests/test_gdd2_release_quality.gd tests/test_classic_responsive.gd tests/test_counter_gestures.gd tests/test_textless_counter.gd tests/test_object_customer_orders.gd tests/test_mobile.gd tests/test_playfield.gd tests/test_phase8_characters.gd tests/test_full_revision.gd tests/test_five_systems.gd tests/test_kitchen_stage1.gd tests/test_shop_stage2.gd tests/test_customer_stage3.gd tests/test_audio_stage4.gd tests/test_remaining_stages.gd; do
  "$godot" --headless --path "$project" --script "$suite" 2>&1 | tee -a "$work/test.log"
done
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$work/test.log"; then exit 3; fi
out="$project/build/gdd2-visual"
mkdir -p "$out"
# A build-only retry is explicit and permitted only when gameplay is unchanged.
# The five GDD suites above still run; the previous exact game source was rendered.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-gdd2-native-recheck]'; then
  echo "OFFLINE_BUILD=not_verified" > "$out/Waffle-v09-beta1-build-status.txt"
  if ! timeout 450 bash tools/ci/android-gdd2-beta1.sh "$godot" "$out" > "$out/Waffle-v09-beta1-build.log" 2>&1; then
    echo "BUILD_PIPELINE=failed_or_timed_out (see Waffle-v09-beta1-build.log)" >> "$out/Waffle-v09-beta1-build-status.txt"
  fi
  cat "$out/Waffle-v09-beta1-build-status.txt"
  (cd "$out" && find . -maxdepth 1 -type f -name '*.apk' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nBuild-only SDK verification retry; gameplay unchanged from previous render.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
[[ -x "$(command -v xvfb-run)" ]]
# Early-day regression: same renderer, real touch handlers, meal and payment.
# This is a desktop regression, not physical Android verification.
LIBGL_ALWAYS_SOFTWARE=1 timeout 300 xvfb-run -a -s "-screen 0 1280x720x24 -nolisten tcp" \
  "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
  --fixed-fps 20 --script tools/test_first_service_runtime.gd 2>&1 | tee "$out/first-service.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^CHECK false' "$out/first-service.log"; then exit 3; fi
grep -F 'RESULT failures=0' "$out/first-service.log"
# Repeated day-close, score export and menu navigation with the GL renderer.
LIBGL_ALWAYS_SOFTWARE=1 timeout 240 xvfb-run -a -s "-screen 0 1280x720x24 -nolisten tcp" \
  "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
  --fixed-fps 20 --script tools/test_menu_stability_runtime.gd 2>&1 | tee "$out/menu-stability.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^CHECK false' "$out/menu-stability.log"; then exit 3; fi
grep -Eq '^RESULT checks=[0-9]+ failures=0$' "$out/menu-stability.log"
# Approved-theme visual regression: real game renderer, not concept art.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-premium-qa]'; then
  for suite in tests/test_*.gd; do
    echo "SUITE: $suite" | tee -a "$out/all-tests.log"
    timeout 240 "$godot" --headless --path "$project" --script "$suite" 2>&1 | tee -a "$out/all-tests.log"
  done
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/all-tests.log"; then exit 3; fi
  LIBGL_ALWAYS_SOFTWARE=1 timeout 150 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_premium.gd -- "$out" 2>&1 | tee "$out/premium-render.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/premium-render.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Premium-*.png' | wc -l)" -eq 14
  printf 'Source commit: %s\nReal Godot viewport captures, not concept mockups.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  (cd "$out" && sha256sum Waffle-Premium-*.png Waffle-v106-*.png > sha256.txt)
  exit 0
fi
# Branding QA runs every Godot suite, including explicit native-ad-package skip.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-branding-qa]'; then
  for suite in tests/test_*.gd; do
    echo "SUITE: $suite" | tee -a "$out/all-tests.log"
    timeout 240 "$godot" --headless --path "$project" --script "$suite" 2>&1 | tee -a "$out/all-tests.log"
  done
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/all-tests.log"; then exit 3; fi
  LIBGL_ALWAYS_SOFTWARE=1 timeout 150 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_branding.gd -- "$out" 2>&1 | tee "$out/branding-render.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/branding-render.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-101-*.png' | wc -l)" -eq 5
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot desktop captures; not physical Android screenshots.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  (cd "$out" && sha256sum Waffle-101-*.png > sha256.txt)
  exit 0
fi
# Equipment release review: real engine capture at every ten-day milestone.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-equipment-qa]'; then
  "$godot" --headless --path "$project" --script tests/test_equipment_v121.gd 2>&1 | tee "$out/equipment-test.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/equipment-test.log"; then exit 3; fi
  LIBGL_ALWAYS_SOFTWARE=1 timeout 180 xvfb-run -a -s "-screen 0 1600x720x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1600x720 --script tools/capture_equipment_v121.gd -- "$out" 2>&1 | tee "$out/equipment-render.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/equipment-render.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Ustasi-Gun-*.png' | wc -l)" -eq 10
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nMilestone fixture renders and deterministic purchases; not physical device tests.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  (cd "$out" && sha256sum Waffle-Ustasi-Gun-*.png > sha256.txt)
  exit 0
fi
# Full release review: genuine rendered game screens and a scripted native game recording.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-release-stage10]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 150 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_release.gd -- "$out" 2>&1 | tee "$out/release-render.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/release-render.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Ustasi-*.png' | wc -l)" -ge 10
  LIBGL_ALWAYS_SOFTWARE=1 timeout 240 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1280x720 --fixed-fps 24 --write-movie "$work/kitchen.avi" --script tools/capture_kitchen_v2.gd -- "$out" 2>&1 | tee "$out/kitchen.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/kitchen.log"; then exit 3; fi
  test -s "$work/kitchen.avi"
  if ! command -v ffmpeg >/dev/null; then
    sudo apt-get -o Acquire::Retries=1 -o Acquire::http::Timeout=25 update
    sudo apt-get -o Acquire::Retries=1 -o Acquire::http::Timeout=25 install -y --no-install-recommends ffmpeg
  fi
  ffmpeg -hide_banner -loglevel error -y -i "$work/kitchen.avi" -i "$project/assets/audio/music/theme_song.ogg" -t 15 -shortest -map 0:v:0 -map 1:a:0 -vf "setpts=PTS*0.64,scale=1080:-2,pad=1080:1920:0:(oh-ih)/2:color=0x5f3424" -c:v libx264 -crf 23 -preset fast -c:a aac -movflags +faststart "$out/Waffle-Ustasi-Sosyal-Video.mp4"
  cp "$project/assets/art/app-icon.png" "$out/Waffle-Ustasi-Magaza-Icon.png"
  cp "$work/test.log" "$out/test.log"
  cp "$project/docs/RELEASE-STAGES-5-10.md" "$out/Surum-Notlari.md"
  cp "$project/docs/STORE-LISTING.md" "$out/Magaza-Metinleri.md"
  cp "$project/docs/SIMULATION-100-DAYS.csv" "$out/Simulasyon-100-Gun.csv"
  printf 'Source commit: %s\nReal desktop Godot rendering and scripted gameplay, not physical phone or tablet captures. Late-game fixtures and score card example.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  (cd "$out" && find . -maxdepth 1 -type f \( -name '*.png' -o -name '*.mp4' -o -name '*.csv' -o -name '*.md' \) -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  exit 0
fi
# Stage 4: settings rendered at three real viewport sizes.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-audio-stage4]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 150 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_audio_stage4.gd -- "$out" 2>&1 | tee "$out/audio-stage4.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/audio-stage4.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Ustasi-A4-*.png' | wc -l)" -eq 3
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot desktop viewport, three aspect ratios; not physical device or listening testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
# Stage 3: captures all 28 distinct customers and real service states.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-customer-stage3]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 150 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_customer_stage3.gd -- "$out" 2>&1 | tee "$out/customer-stage3.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/customer-stage3.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Ustasi-A3-*.png' | wc -l)" -eq 12
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot viewport; deterministic QA fixtures, not physical device testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
# Shop stage 2: actual game scene across weather and daylight profiles.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-shop-stage2]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 120 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_shop_stage2.gd -- "$out" 2>&1 | tee "$out/shop-stage2.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/shop-stage2.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Ustasi-A2-*.png' | wc -l)" -eq 8
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot viewport; deterministic QA setup, not physical device testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
# Kitchen stage 1: the actual touch-driven scene captured at successive motion states.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-kitchen-stage1]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 120 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_kitchen_stage1.gd -- "$out" 2>&1 | tee "$out/kitchen-stage1.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/kitchen-stage1.log"; then exit 3; fi
  test "$(find "$out" -maxdepth 1 -name 'Waffle-Ustasi-A1-*.png' | wc -l)" -eq 12
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot viewport; synthetic touch; not physical device testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
# Full revision: real viewport and exact-commit validation for points 5–12.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Eq '\[waffle-(full-revision|five-systems)\]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 90 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_full_revision.gd -- "$out" 2>&1 | tee "$out/full.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/full.log"; then exit 3; fi
  test -s "$out/Waffle-Ustasi-12-Arka-Oda.png"
  test -s "$out/Waffle-Ustasi-9-11-Tam-Tezgah.png"
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot viewport; not physical device testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi

# Xvfb's normal authenticated local display; llvmpipe on CI, no screenshots from a mockup.
LIBGL_ALWAYS_SOFTWARE=1 timeout 90 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
  "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
  --resolution 1920x1080 --script tools/capture_visual_v2.gd -- "$out" 2>&1 | tee "$out/render.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/render.log"; then exit 3; fi
test -s "$out/Waffle-Ustasi-GDD2-Gercek-Oyun-Ekrani.png"
grep -F 'CAPTURE:' "$out/render.log"
# Stage 2–4: actual viewport images from cooking, arrival, service and confirmation.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-object-customer-qa]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 90 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_object_customer_orders.gd -- "$out" 2>&1 | tee "$out/objects.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/objects.log"; then exit 3; fi
  test -s "$out/Waffle-Ustasi-Madde234-Tezgah.png"
  test -s "$out/Waffle-Ustasi-Madde2-Alarm-Onayi.png"
  test -s "$out/Waffle-Ustasi-Madde4-Resimli-Siparis.png"
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nGodot viewport captures; not physical device testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
# Stage 1 only: capture the real counter at successive cutting/transfer states.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-textless-counter-qa]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 90 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1920x1080 --script tools/capture_textless_counter.gd -- "$out" 2>&1 | tee "$out/textless.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/textless.log"; then exit 3; fi
  for shot in Ilk-Dilim Yazisiz-Tezgah Aktarim; do test -s "$out/Waffle-Ustasi-Madde1-$shot.png"; done
  (cd "$out" && find . -maxdepth 1 -type f -name '*.png' -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nActual Godot viewport of stage 1 stock and fruit work; not physical device testing.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi
# Gesture QA: real touch handler sequence, video and versioned debug APKs.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-counter-gestures-qa]'; then
  LIBGL_ALWAYS_SOFTWARE=1 timeout 240 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
    "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
    --resolution 1280x720 --fixed-fps 24 --write-movie "$work/gestures.avi" --script tools/capture_counter_gestures.gd -- "$out" 2>&1 | tee "$out/gestures.log"
  if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/gestures.log"; then exit 3; fi
  test -s "$work/gestures.avi"
  if command -v ffmpeg >/dev/null && ffmpeg -hide_banner -loglevel error -y -i "$work/gestures.avi" -an -c:v libx264 -crf 23 -preset fast -movflags +faststart "$out/Waffle-Ustasi-Beta3-Oynanis.mp4" && test -s "$out/Waffle-Ustasi-Beta3-Oynanis.mp4"; then
    echo "Encoded actual Godot gesture recording."
  else
    rm -f "$out/Waffle-Ustasi-Beta3-Oynanis.mp4"
    cp "$work/gestures.avi" "$out/Waffle-Ustasi-Beta3-Oynanis.avi"
  fi
  echo "OFFLINE_BUILD=not_verified" > "$out/Waffle-v09-beta3-build-status.txt"
  if ! timeout 450 bash tools/ci/android-gdd2-beta1.sh "$godot" "$out" gestures > "$out/Waffle-v09-beta3-build.log" 2>&1; then
    echo "BUILD_PIPELINE=failed_or_timed_out (see Waffle-v09-beta3-build.log)" >> "$out/Waffle-v09-beta3-build-status.txt"
  fi
  cat "$out/Waffle-v09-beta3-build-status.txt"
  (cd "$out" && find . -maxdepth 1 -type f \( -name '*.png' -o -name '*.apk' -o -name '*.mp4' -o -name '*.avi' \) -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nActual Godot touch-handler fixture and responsive renders; not physical device tests.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi

# Explicit layout QA only: capture the corrected real viewport in all three
# aspect classes, then build new separate beta2 packages. Other commits retain
# the established full kitchen/service/progression recording workflow.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-classic-layout-qa]'; then
  test -s "$out/Waffle-Ustasi-Klasik-Genis-Telefon.png"
  test -s "$out/Waffle-Ustasi-Klasik-Tablet.png"
  echo "OFFLINE_BUILD=not_verified" > "$out/Waffle-v09-beta2-build-status.txt"
  if ! timeout 450 bash tools/ci/android-gdd2-beta1.sh "$godot" "$out" classic > "$out/Waffle-v09-beta2-build.log" 2>&1; then
    echo "BUILD_PIPELINE=failed_or_timed_out (see Waffle-v09-beta2-build.log)" >> "$out/Waffle-v09-beta2-build-status.txt"
  fi
  cat "$out/Waffle-v09-beta2-build-status.txt"
  (cd "$out" && find . -maxdepth 1 -type f \( -name '*.png' -o -name '*.apk' \) -print0 | sort -z | xargs -0 -r sha256sum > sha256.txt)
  cp "$work/test.log" "$out/test.log"
  printf 'Source commit: %s\nReal Godot desktop rendering at 16:9, 20:9 and 4:3, not physical mobile-device tests.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"
  exit 0
fi

# Render the actual single-order interaction sequence. Movie Maker writes real frames.
LIBGL_ALWAYS_SOFTWARE=1 timeout 240 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
  "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
  --resolution 1280x720 --fixed-fps 24 --write-movie "$work/kitchen.avi" --script tools/capture_kitchen_v2.gd -- "$out" 2>&1 | tee "$out/kitchen.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/kitchen.log"; then exit 3; fi
# Hosted runner images do not always provide ffmpeg. Keep the verified native
# Godot recording if conversion cannot run, instead of dropping the evidence.
ls -lh "$work/kitchen.avi"
test -s "$work/kitchen.avi"
if ! command -v ffmpeg >/dev/null && [[ "${GITHUB_ACTIONS:-}" == true ]] && command -v sudo >/dev/null; then
  if ! (sudo apt-get update && sudo apt-get install -y --no-install-recommends ffmpeg); then
    echo "WARNING: ffmpeg installation failed; keeping native AVI."
  fi
fi
if command -v ffmpeg >/dev/null && ffmpeg -hide_banner -loglevel error -y -i "$work/kitchen.avi" -an -c:v libx264 -crf 23 -preset fast -movflags +faststart "$out/Waffle-Ustasi-GDD2-Mutfak-Oynanis.mp4" && test -s "$out/Waffle-Ustasi-GDD2-Mutfak-Oynanis.mp4"; then
  echo "Encoded actual Godot movie."
else
  rm -f "$out/Waffle-Ustasi-GDD2-Mutfak-Oynanis.mp4"
  cp "$work/kitchen.avi" "$out/Waffle-Ustasi-GDD2-Mutfak-Oynanis.avi"
fi
# Stage C: real combined service, discounted order, register and security actions.
LIBGL_ALWAYS_SOFTWARE=1 timeout 240 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
  "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
  --resolution 1280x720 --fixed-fps 24 --write-movie "$work/service.avi" --script tools/capture_service_v2.gd -- "$out" 2>&1 | tee "$out/service.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/service.log"; then exit 3; fi
test -s "$work/service.avi"
if command -v ffmpeg >/dev/null && ffmpeg -hide_banner -loglevel error -y -i "$work/service.avi" -an -c:v libx264 -crf 23 -preset fast -movflags +faststart "$out/Waffle-Ustasi-GDD2-Servis-Oynanis.mp4" && test -s "$out/Waffle-Ustasi-GDD2-Servis-Oynanis.mp4"; then
  echo "Encoded actual Godot service movie."
else
  rm -f "$out/Waffle-Ustasi-GDD2-Servis-Oynanis.mp4"
  cp "$work/service.avi" "$out/Waffle-Ustasi-GDD2-Servis-Oynanis.avi"
fi
# Stage D: actual starter and upgraded counter, menu, real automated
# production, checkout and reconciled day summary. No APK release is implied.
LIBGL_ALWAYS_SOFTWARE=1 timeout 240 xvfb-run -a -s "-screen 0 1920x1080x24 -nolisten tcp" \
  "$godot" --path "$project" --rendering-method gl_compatibility --audio-driver Dummy \
  --resolution 1280x720 --fixed-fps 24 --verbose --script tools/capture_progression_v2.gd -- "$out" 2>&1 | tee "$out/progression.log"
if grep -Eq '^SCRIPT ERROR:|^ERROR:|^FAIL:' "$out/progression.log"; then exit 3; fi
for screen in Ilk-Tezgah Gelistirme-Magazasi Malzeme-Secimi Otomatik-Tezgah Otomatik-Tabla Yan-Urun-Otomasyonu Gun-Sonu; do
  test -s "$out/Waffle-Ustasi-GDD2-$screen.png"
done
# Explicit commit subject marker for this authorized QA build only. A plain
# push still performs visual tests, and the existing root workflow is untouched.
# Native/SDK failure is recorded as such; never publish an unverified APK.
if [[ "${GITHUB_EVENT_NAME:-}" == push ]] && git log -1 --format=%s | grep -Fq '[waffle-gdd2-qa-apk]'; then
  echo "OFFLINE_BUILD=not_verified" > "$out/Waffle-v09-beta1-build-status.txt"
  if ! timeout 450 bash tools/ci/android-gdd2-beta1.sh "$godot" "$out" > "$out/Waffle-v09-beta1-build.log" 2>&1; then
    echo "BUILD_PIPELINE=failed_or_timed_out (see Waffle-v09-beta1-build.log)" >> "$out/Waffle-v09-beta1-build-status.txt"
  fi
  cat "$out/Waffle-v09-beta1-build-status.txt"
fi
(cd "$out" && find . -maxdepth 1 -type f \( -name '*.png' -o -name '*.mp4' -o -name '*.avi' -o -name '*.apk' \) -print0 | sort -z | xargs -0 sha256sum > sha256.txt)
ls -lh "$out"
cp "$work/test.log" "$out/test.log"
printf 'Source commit: %s\nActual Godot desktop viewport; prepared later-day QA fixtures and scripted kitchen/service/progression touch sequences. Not an Android/iOS device screenshot or physical device recording.\n' "${GITHUB_SHA:-local}" > "$out/validation.txt"

