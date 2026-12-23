#!/bin/bash
# iOS simülatöründe uygulamayı farklı ekranlarla açıp ekran görüntüsü alır.
set -x
APP="$1"; OUT="$2"; BID=akin.ai2
mkdir -p "$OUT"
: > "$OUT/crash_log.txt"  # her çalıştırma temiz günlükle başlar
DEV=$(xcrun simctl list devices available | grep -E "${SIM_DEVICE:-iPhone 16 \(|iPhone 17 \(|iPhone 16 Pro \(|iPhone 15 \(}" | head -1 | grep -oE "[0-9A-F-]{36}")
xcrun simctl boot "$DEV"; xcrun simctl bootstatus "$DEV" -b
xcrun simctl status_bar "$DEV" override --time "14:00" --batteryState charged --batteryLevel 100 --cellularBars 4 || true
xcrun simctl install "$DEV" "$APP"
xcrun simctl privacy "$DEV" grant location "$BID" || true
TODAY=$(date +%Y-%m-%d)
crash_count () { ls "$HOME/Library/Logs/DiagnosticReports" 2>/dev/null | grep -c "RamazanRehberi" || true; }
CRASHES=$(crash_count)
shot () { # ad, argümanlar...
  local name=$1; shift
  if [ -n "$ONLY" ] && ! echo "$name" | grep -qE "$ONLY"; then return; fi
  xcrun simctl terminate "$DEV" $BID 2>/dev/null
  xcrun simctl launch "$DEV" $BID -qiblaCalibrationIntro NO -key_auto_location NO -key_language "${SHOT_LANG:-tr}" -key_onboarding_completed YES -key_user_name "Özkan" -key_province Manisa -key_district Saruhanlı -debug_seed_log YES "$@"
  sleep 14
  xcrun simctl io "$DEV" screenshot "$OUT/$name.png"
  # Boş ekran (yalnız açılış zemini, <200 KB) → ana iş parçacığı yığın örneği al, 15 sn sonra yeniden çek
  if [ "$(stat -f%z "$OUT/$name.png" 2>/dev/null || echo 999999)" -lt 200000 ]; then
    echo "BLANK: $name" >> "$OUT/crash_log.txt"
    local pid; pid=$(pgrep -n -f "RamazanRehberi.app/RamazanRehberi" || true)
    if [ -n "$pid" ]; then sample "$pid" 3 -file "$OUT/sample_$name.txt" >/dev/null 2>&1 || true; fi
    sleep 15
    xcrun simctl io "$DEV" screenshot "$OUT/${name}_tekrar.png"
  fi
  # Çökme kontrolü: simülatördeki çökmeler Mac'te DiagnosticReports'a .ips raporu yazar.
  # (Eski `launchctl list | grep` kontrolü simülatörde uygulamayı bulamadığı için her ekrana yanlışlıkla CRASH yazıyordu.)
  local after; after=$(crash_count)
  if [ "$after" -gt "$CRASHES" ]; then echo "CRASH: $name" >> "$OUT/crash_log.txt"; CRASHES=$after; fi
}
# Gün planı (uygulamanın merkezi)
shot 40_plan -key_theme_mode DARK -debug_seed_plan YES -debug_date 2027-03-17 -debug_clock 10:20
shot 41_plan_zaman -key_theme_mode DARK -debug_seed_plan YES -debug_date 2027-03-17 -debug_clock 10:20 -debug_scroll timeline
shot 42_hafta -key_theme_mode DARK -debug_seed_plan YES -debug_date 2027-03-17 -debug_clock 10:20 -debug_start_tab 1
shot 43_hafta_saatler -key_theme_mode DARK -debug_seed_plan YES -debug_date 2027-03-17 -debug_clock 10:20 -debug_start_tab 1 -debug_scroll hours
shot 44_plan_acik -key_theme_mode LIGHT -debug_seed_plan YES -debug_date 2027-03-17 -debug_clock 10:20
SHOT_LANG=en shot 45_plan_en -key_theme_mode DARK -debug_seed_plan YES -debug_date 2027-03-17 -debug_clock 10:20
shot 46_plan_kurulum -key_theme_mode DARK -debug_reset_plan YES
shot 01_ana_sayfa -key_theme_mode DARK
shot 02_ana_sayfa_oruc -key_theme_mode DARK -key_fasting_dates "(\"$TODAY\")"
shot 03_ana_sayfa_isimsiz -key_user_name ""
shot 04_kuran -key_theme_mode DARK -debug_route quran
shot 05_okuyucu -key_theme_mode DARK -debug_route reader
shot 06_takip -key_theme_mode DARK -debug_start_tab 3
shot 06b_takip_oruc -key_theme_mode DARK -debug_start_tab 3 -debug_scroll fasting -key_fasting_dates "(\"$TODAY\")"
shot 07_ayet_dua -key_theme_mode DARK -debug_route spiritual
shot 08_dahasi -key_theme_mode DARK -debug_start_tab 4
shot 09_kible -key_theme_mode DARK -debug_route qibla
shot 10_zikirmatik -key_theme_mode DARK -debug_route zikirmatik
shot 11_takvim -key_theme_mode DARK -debug_route calendar
shot 12_rehber -key_theme_mode DARK -debug_route guide -key_fasting_dates "(\"$TODAY\")"
shot 13_hatim -key_theme_mode DARK -debug_route hatim
shot 14_kaza -debug_route kaza
shot 15_ayarlar -key_theme_mode DARK -debug_route settings
SHOT_LANG=en shot 16_english -key_theme_mode DARK
shot 19_sihirbaz -key_theme_mode DARK -debug_route wizard
# Ramazan / bayram görünümü (DEBUG tarih taklidi)
shot 21_ramazan_ana -key_theme_mode DARK -debug_date 2027-02-22
shot 22_ramazan_rehberi -key_theme_mode DARK -debug_date 2027-02-22 -debug_start_tab 2
shot 23_ramazan_bayrami -key_theme_mode DARK -debug_date 2027-03-09
shot 24_kurban_bayrami -key_theme_mode DARK -debug_date 2027-05-17
# Açık mod
shot 25_ana_sayfa_acik -key_theme_mode LIGHT
shot 26_takip_acik -key_theme_mode LIGHT -debug_start_tab 3
shot 27_ayarlar_acik -key_theme_mode LIGHT -debug_route settings
shot 28_bayram_acik -key_theme_mode LIGHT -debug_date 2027-03-09
shot 29_dahasi_acik -key_theme_mode LIGHT -debug_start_tab 4
# Ramazan takvimi ve gün detayı
shot 30_ramazan_takvim -key_theme_mode DARK -debug_date 2027-02-22 -debug_route rcalendar
shot 31_ramazan_gun -key_theme_mode DARK -debug_date 2027-02-22 -debug_route rday
shot 32_ramazan_gun_acik -key_theme_mode LIGHT -debug_date 2027-02-22 -debug_route rday
shot 33_tarifler -key_theme_mode DARK -debug_route recipes
shot 34_tarif_detay -key_theme_mode DARK -debug_route recipe
shot 35_tarif_detay_acik -key_theme_mode LIGHT -debug_route recipe
# İlk açılış ekranı
xcrun simctl terminate "$DEV" $BID; xcrun simctl launch "$DEV" $BID -key_auto_location NO -key_language tr -key_theme_mode DARK; sleep 12
xcrun simctl io "$DEV" screenshot "$OUT/00_ilk_acilis.png"
xcrun simctl spawn "$DEV" log show --last 10m --predicate 'process == "RamazanRehberi" AND messageType == fault' --style compact 2>/dev/null | tail -40 >> "$OUT/crash_log.txt" || true
# İnceleme görüntüleri: gradyanlı zeminde PNG ~3,6 MB → JPEG'e çevir (depo şişmesin). Mağaza görüntüleri ayrı iş akışında.
for f in "$OUT"/*.png; do
  sips -s format jpeg -s formatOptions 82 "$f" --out "${f%.png}.jpg" >/dev/null 2>&1 && rm -f "$f"
done
ls -la "$OUT"
