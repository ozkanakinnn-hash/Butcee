#!/bin/bash
# Yeni kullanıcı gibi dener: temiz kurulum, ilk açılış, tanıtım adımları, yeniden açılış, rastgele kullanım (monkey).
# Kullanım: acilis_denemesi.sh <apk>   Sonuç: "SONUC ..." satırları; çökme/ANR varsa çıkış kodu 1.
APK="$1"; P=akin.ai2; API=$(adb shell getprop ro.build.version.sdk | tr -d '\r'); BAD=0
. "$(dirname "$0")/cihaz_ortak.sh"
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device; adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0; adb shell setprop persist.sys.timezone Europe/Istanbul
for L in tr-TR en-US; do
  adb shell "setprop persist.sys.locale $L; setprop ctl.restart zygote"; sleep 25
  for i in $(seq 1 40); do adb shell pm path android >/dev/null 2>&1 && [ "$(adb shell getprop init.svc.bootanim | tr -d '\r')" = stopped ] && break; sleep 3; done
  for i in $(seq 1 40); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && adb shell dumpsys activity activities 2>/dev/null | grep -qi "ResumedActivity.*launcher" && break; sleep 3; done
  sleep 8; adb shell input keyevent 82; adb uninstall $P >/dev/null 2>&1; adb logcat -b all -c
  adb install "$APK" | tail -1
  start; sleep 15; check ilk-acilis; img "$API-$L-1"
  # Yeni ilk açılış: konum → bildirim → (Android 12+) tam zamanlı alarm. Türkçede GPS ile, İngilizcede listeden seçerek.
  if [ $L = tr-TR ]; then
    adb emu geo fix 29.03 40.99 >/dev/null; tap "Konumumu bul"; IZIN=; for n in 1 2 3 4; do sleep 4; tap "$ALLOW" && { IZIN=1; break; }; done
    # Emülatörün izin penceresi bazen hiç açılmaz: kullanıcı gibi geri dönüp yeniden dokun
    if [ -z "$IZIN" ]; then echo "  IZIN_PENCERESI_ACILMADI"; adb logcat -d 2>/dev/null | grep -iE "GrantPermissions|permissioncontroller" | tail -8 | cut -c1-200; tap "Neredesin" >/dev/null || adb shell input keyevent 4; sleep 2; tap "^Konumumu bul$"; for n in 1 2 3; do sleep 4; tap "$ALLOW" && break; done; fi
    for n in 1 2 3 4 5; do adb emu geo fix 29.03 40.99 >/dev/null; sleep 4; done
  else
    tap "Choose my city"; sleep 3; tap "Search city"; sleep 2; adb shell input text istanb; sleep 2; adb shell input keyevent 4; sleep 2; tap "^İstanbul$" || { adb shell input keyevent 61; sleep 2; tap "^İstanbul$" || adb shell input keyevent 66; }; sleep 3; tap "^Kadıköy$"; sleep 8
  fi
  check konum-secildi; img "$API-$L-2"; Y=$(pref key_province); echo "  yer: $Y / $(pref key_district)"; [ -z "$Y" ] && { echo "SONUC api=$API dil=$L KONUM_BULUNAMADI"; BAD=1; }
  if [ $L = tr-TR ]; then
    tap "Ezan bildirimini aç"; sleep 4; [ $API -ge 33 ] && tap "$ALLOW"; sleep 4; img "$API-$L-2b"
    if [ $API -ge 31 ]; then adb shell appops set $P SCHEDULE_EXACT_ALARM allow; tap "İzin sayfasını aç"; sleep 4; adb shell input keyevent 4; sleep 3; fi
  else tap "Not now"; fi
  sleep 15; check ana-sayfa; img "$API-$L-3"
  if [ $L = tr-TR ]; then
    echo "  kurulu alarm: $(adb shell dumpsys alarm | grep -cE "RTC_WAKEUP.*$P")"
    adb shell input keyevent 3; sleep 2
    # Ertesi gün: uygulama hiç açılmıyor, beş ezan ve günlük hatırlatma kendiliğinden gelmeli
    G=$(adb shell "date +%Y-%m-%d" | tr -d '\r'); D=$(python3 -c "import datetime as d; print((d.date.fromisoformat('$G')+d.timedelta(1)).strftime('%m%d %Y'))"); set -- $D
    adb shell "date ${1}0100${2}.00" >/dev/null
    # Saat atlayınca dünden kalan alarm hemen düşer ve tablo yeni güne geçer: ikisi de bitsin, yoksa dünkü imsak ölçülür
    sleep 25; echo "  gün geçişi: imsak=$(pref key_last_imsak) bildirim=$(metin)"
    vakit imsak 7201 $1 "$(pref key_last_imsak)" $2; vakit ogle 7202 $1 "$(pref key_last_ogle)" $2; vakit ikindi 7203 $1 "$(pref key_last_ikindi)" $2
    vakit aksam 7204 $1 "$(pref key_last_aksam)" $2; vakit yatsi 7205 $1 "$(pref key_last_yatsi)" $2; vakit gunluk 7304 $1 21:00 $2
    adb shell cmd statusbar expand-notifications; sleep 3; img "$API-$L-7"; adb shell cmd statusbar collapse; check bildirim-sonrasi
  fi
  # İzin penceresi açıkken kapatılırsa pencere asılı kalır ve uygulama açılmaz: önce yanıtla, sonra yeniden aç
  tap "$DENY"; sleep 4; check izin-sonrasi
  for n in 1 2 3; do
    adb shell am force-stop $P; sleep 2; start; sleep 12
    adb shell dumpsys activity activities | grep -m1 -E "ResumedActivity" | cut -c1-160
    tap "$DENY" >/dev/null; sleep 2; check yeniden-acilis-$n
  done
  img "$API-$L-4"
  # Konum izni verilmiş kullanıcı
  adb shell pm grant $P android.permission.ACCESS_COARSE_LOCATION; adb shell pm grant $P android.permission.ACCESS_FINE_LOCATION
  adb shell am force-stop $P; sleep 2; start; sleep 12; check izinli-acilis; img "$API-$L-6"
  rastgele; check rastgele-kullanim; img "$API-$L-5"
  adb shell dumpsys gfxinfo $P 2>/dev/null | grep -E "Total frames|Janky frames:" | head -2
done
exit $BAD
