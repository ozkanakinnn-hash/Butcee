#!/bin/bash
# App Store için 6,9" (1320×2868) ekran görüntüleri: Türkçe ve İngilizce (Midnight Blue; Kur'an: Arapça/Okunuş, meal yok).
# Kullanım: appstore_shots.sh <App.app yolu> <çıktı klasörü>
set -x
APP="$1"; OUT="$2"; BID=akin.ai2
DEV=$(xcrun simctl list devices available | grep -E "iPhone 1[6-9] Pro Max \(" | tail -1 | grep -oE "[0-9A-F-]{36}")
[ -n "$DEV" ] || { echo "Pro Max simülatörü yok"; xcrun simctl list devices available; exit 1; }
xcrun simctl boot "$DEV"; xcrun simctl bootstatus "$DEV" -b
xcrun simctl status_bar "$DEV" override --time "9:41" --batteryState charged --batteryLevel 100 --cellularBars 4 --wifiBars 3 || true
xcrun simctl install "$DEV" "$APP"
xcrun simctl privacy "$DEV" grant location "$BID" || true
TODAY=$(date +%Y-%m-%d)
# Isınma: ilk açılıştaki sistem bildirimleri (ör. Apple Intelligence) görüntülere düşmesin
xcrun simctl launch "$DEV" $BID -debug_no_ads YES -qiblaCalibrationIntro NO -key_onboarding_completed YES; sleep 40
xcrun simctl terminate "$DEV" $BID
shot () { # dil, ad, argümanlar...
  local lang=$1 name=$2; shift 2
  # ONLY="tr/02_takip en/05_tarif" verilirse yalnız o görüntüler yeniden çekilir
  if [ -n "$ONLY" ] && [[ " $ONLY " != *" $lang/$name "* ]]; then return; fi
  mkdir -p "$OUT/$lang"
  xcrun simctl terminate "$DEV" $BID 2>/dev/null
  xcrun simctl launch "$DEV" $BID -debug_no_ads YES -qiblaCalibrationIntro NO -key_auto_location NO -key_language "$lang" -debug_hour 19 -debug_seed_log YES \
    -key_onboarding_completed YES -key_province Manisa -key_district Saruhanlı "$@"
  sleep 14
  xcrun simctl io "$DEV" screenshot "$OUT/$lang/$name.png"
  # Boş (henüz çizilmemiş) ekran yakalandıysa biraz bekleyip yeniden çek
  for i in 1 2 3; do
    [ "$(stat -f%z "$OUT/$lang/$name.png")" -gt 200000 ] && return
    sleep 8; xcrun simctl io "$DEV" screenshot "$OUT/$lang/$name.png"
  done
  # Hâlâ boşsa uygulamayı yeniden açıp bir kez daha dene
  [ "$(stat -f%z "$OUT/$lang/$name.png")" -gt 200000 ] && return
  xcrun simctl terminate "$DEV" $BID 2>/dev/null; sleep 3
  xcrun simctl launch "$DEV" $BID -debug_no_ads YES -qiblaCalibrationIntro NO -key_auto_location NO -key_language "$lang" -debug_hour 19 -debug_seed_log YES \
    -key_onboarding_completed YES -key_province Manisa -key_district Saruhanlı "$@"
  sleep 25; xcrun simctl io "$DEV" screenshot "$OUT/$lang/$name.png"
}
# Midnight Blue tema (koyu + açık). Ramazan ekranları için tarih Ramazan'ın 15. gününe sabitlenir.
RD=2027-02-22
for L in tr en; do
  shot $L 01_ana_sayfa     -key_theme_mode DARK  -debug_date $RD
  shot $L 02_takip         -key_theme_mode DARK  -debug_start_tab 2
  shot $L 03_ramazan_takvim -key_theme_mode DARK -debug_date $RD -debug_route rcalendar
  shot $L 04_ramazan_gun   -key_theme_mode DARK  -debug_date $RD -debug_route rday
  # Tarif malzemeleri henüz yalnız Türkçe: İngilizcede tarif listesi gösterilir
  if [ $L = tr ]; then R5=recipe; else R5=recipes; fi
  shot $L 05_tarif         -key_theme_mode DARK  -debug_route $R5
  shot $L 06_kible         -key_theme_mode DARK  -debug_route qibla -debug_heading 145
  shot $L 07_kuran         -key_theme_mode DARK  -debug_route reader
  shot $L 08_kaza          -key_theme_mode DARK  -debug_route kaza
  shot $L 09_acik_mod      -key_theme_mode LIGHT -debug_date $RD
  shot $L 10_rehber        -key_theme_mode LIGHT -debug_date $RD -debug_route guide
done
# Kıble açılışındaki kalibrasyon anlatımı (önizleme için)
[ -n "$ONLY" ] && { ls -laR "$OUT"; exit 0; }
xcrun simctl terminate "$DEV" $BID; xcrun simctl launch "$DEV" $BID -debug_no_ads YES -qiblaCalibrationIntro YES -key_auto_location NO \
  -key_language tr -key_onboarding_completed YES -key_province Manisa -key_district Saruhanlı -key_theme_mode DARK -debug_route qibla -debug_heading 110
sleep 12; xcrun simctl io "$DEV" screenshot "$OUT/kible_kalibrasyon.png"
ls -laR "$OUT"
