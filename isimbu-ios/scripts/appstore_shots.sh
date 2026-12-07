#!/bin/bash
# App Store ekran görüntüleri — iPhone 16/17 Pro (1206×2622, "Dynamic Island medium display" yuvası), TR + EN.
# Yalnızca DEBUG derlemede çalışır: -debug_demo örnek veri yükler, -debug_screen ekranı seçer.
# Kullanım: appstore_shots.sh <App.app yolu> <çıktı klasörü>
# 3. argüman: iphone (varsayılan) | duo | ipad | paywall (yalnız abonelik inceleme görüntüsü, iPhone)
set -x
APP="$1"; OUT="$2"; KIND="${3:-iphone}"; BID=akin.ai3
case "$KIND" in
  iphone) PAT="iPhone 1[6-9] Pro" ;;
  duo)    PAT="iPhone.*(Duo|Fold)" ;;
  ipad)   PAT="iPad Pro 13" ;;
  paywall) PAT="iPhone 1[6-9] Pro" ;;
esac
DEV=$(xcrun simctl list devices available | grep -E "$PAT.* \(" | tail -1 | grep -oE "[0-9A-F-]{36}")
if [ -z "$DEV" ]; then
  # Cihaz türü varsa en yeni iOS ile oluştur
  TYPE=$(xcrun simctl list devicetypes | grep -E "$PAT" | tail -1 | grep -oE "com\.apple\.CoreSimulator\.SimDeviceType\.[A-Za-z0-9-]+")
  RT=$(xcrun simctl list runtimes available | grep -E "^iOS" | tail -1 | grep -oE "com\.apple\.CoreSimulator\.SimRuntime\.[A-Za-z0-9-]+")
  [ -n "$TYPE" ] && [ -n "$RT" ] && DEV=$(xcrun simctl create "shots-$KIND" "$TYPE" "$RT")
fi
[ -n "$DEV" ] || { echo "$KIND simülatörü yok"; xcrun simctl list devicetypes; exit 0; }
xcrun simctl boot "$DEV"; xcrun simctl bootstatus "$DEV" -b
xcrun simctl status_bar "$DEV" override --time "9:41" --batteryState charged --batteryLevel 100 --cellularBars 4 --wifiBars 3 || true
cur () { [ "$1" = tr ] && echo TRY || echo USD; }  # TR görüntüleri ₺, EN görüntüleri $
shot () { # dil, ad, tema, argümanlar...
  local lang=$1 name=$2 theme=$3; shift 3
  mkdir -p "$OUT/$lang"
  xcrun simctl terminate "$DEV" $BID 2>/dev/null
  xcrun simctl launch "$DEV" $BID -AppleLanguages "($lang)" -AppleLocale "$([ $lang = tr ] && echo tr_TR || echo en_US)" \
    -debug_demo YES -app_theme "$theme" -currency_code "$(cur $lang)" "$@"
  sleep 12
  xcrun simctl io "$DEV" screenshot "$OUT/$lang/$name.png"
  for i in 1 2 3; do
    [ "$(stat -f%z "$OUT/$lang/$name.png")" -gt 150000 ] && break
    # Boş kare: uygulamayı yeniden açıp tekrar çek
    xcrun simctl terminate "$DEV" $BID 2>/dev/null; sleep 2
    xcrun simctl launch "$DEV" $BID -AppleLanguages "($lang)" -AppleLocale "$([ $lang = tr ] && echo tr_TR || echo en_US)" \
      -debug_demo YES -app_theme "$theme" -currency_code "$(cur $lang)" "$@"
    sleep 15; xcrun simctl io "$DEV" screenshot "$OUT/$lang/$name.png"
  done
}
for L in tr en; do
  # Her dil kendi örnek verisiyle başlasın (adlar dile göre)
  xcrun simctl uninstall "$DEV" $BID 2>/dev/null; xcrun simctl install "$DEV" "$APP"
  xcrun simctl launch "$DEV" $BID -AppleLanguages "($L)" -currency_code "$(cur $L)" -debug_demo YES; sleep 25   # ısınma + örnek veri
  if [ "$KIND" = paywall ]; then shot $L paywall light -debug_screen paywall; continue; fi
  shot $L 01_mesajdan_siparis light -debug_screen create_import
  shot $L 02_kapasite_takvim  light -debug_screen calendar
  shot $L 03_durum_karti      light -debug_screen statuscard
  shot $L 04_malzeme_alisveris light -debug_screen materials
  shot $L 05_recete_maliyet   light -debug_screen recipe
  shot $L 06_pano             dark  -debug_screen board
  shot $L 07_siparis_detay    light -debug_screen detail
  shot $L 08_ozet             dark  -debug_screen summary
done
ls -laR "$OUT"
