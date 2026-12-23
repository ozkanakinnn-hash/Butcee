#!/bin/bash
# App Store için 6,9" (1320×2868) ekran görüntüleri: Türkçe ve İngilizce (Midnight Blue; Kur'an: Arapça/Okunuş, meal yok).
# Kullanım: appstore_shots.sh <App.app yolu> <çıktı klasörü>
set -x
APP="$1"; OUT="$2"; BID=akin.ai2
DEV=$(xcrun simctl list devices available | grep -E "iPhone 1[6-9] Pro Max \(" | tail -1 | grep -oE "[0-9A-F-]{36}")
[ -n "$DEV" ] || { echo "Pro Max simülatörü yok"; xcrun simctl list devices available; exit 1; }
xcrun simctl boot "$DEV"; xcrun simctl bootstatus "$DEV" -b
xcrun simctl status_bar "$DEV" override --time "10:20" --batteryState charged --batteryLevel 100 --cellularBars 4 --wifiBars 3 || true
xcrun simctl install "$DEV" "$APP"
xcrun simctl privacy "$DEV" grant location "$BID" || true
TODAY=$(date +%Y-%m-%d)
# Isınma: ilk açılıştaki sistem bildirimleri (ör. Apple Intelligence) görüntülere düşmesin
xcrun simctl launch "$DEV" $BID -qiblaCalibrationIntro NO -key_onboarding_completed YES; sleep 40
xcrun simctl terminate "$DEV" $BID
shot () { # dil, ad, argümanlar...
  local lang=$1 name=$2; shift 2
  # ONLY="tr/02_takip en/05_tarif" verilirse yalnız o görüntüler yeniden çekilir
  if [ -n "$ONLY" ] && [[ " $ONLY " != *" $lang/$name "* ]]; then return; fi
  mkdir -p "$OUT/$lang"
  xcrun simctl terminate "$DEV" $BID 2>/dev/null
  xcrun simctl launch "$DEV" $BID -qiblaCalibrationIntro NO -key_auto_location NO -key_language "$lang" -AppleLanguages "($lang)" -debug_seed_log YES \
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
  xcrun simctl launch "$DEV" $BID -qiblaCalibrationIntro NO -key_auto_location NO -key_language "$lang" -AppleLanguages "($lang)" -debug_seed_log YES \
    -key_onboarding_completed YES -key_province Manisa -key_district Saruhanlı "$@"
  sleep 25; xcrun simctl io "$DEV" screenshot "$OUT/$lang/$name.png"
}
# Gün planı: 17 Mart 2027 Çarşamba 10:20, örnek iş günü. Ramazan ekranı 15. güne sabitlenir.
P="-debug_seed_plan YES -debug_date 2027-03-17 -debug_clock 10:20"
RD=2027-02-22
for L in tr en; do
  shot $L 01_plan     -key_theme_mode DARK  $P
  shot $L 02_gun      -key_theme_mode DARK  $P -debug_scroll timeline
  shot $L 03_hafta    -key_theme_mode DARK  $P -debug_start_tab 1
  shot $L 04_saatler  -key_theme_mode DARK  $P -debug_start_tab 1 -debug_scroll hours
  shot $L 05_kaza     -key_theme_mode DARK  $P -debug_route kaza
  shot $L 06_ramazan  -key_theme_mode DARK  -debug_date $RD -debug_route rcalendar
  # Tarif metni Türkçe: İngilizcede tarif listesi gösterilir
  if [ $L = tr ]; then R5=recipe; else R5=recipes; fi
  shot $L 07_tarif    -key_theme_mode DARK  -debug_route $R5
  shot $L 08_acik     -key_theme_mode LIGHT $P
done
ls -laR "$OUT"
