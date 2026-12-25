#!/bin/bash
# Yeni kullanıcı gibi dener: temiz kurulum, ilk açılış, tanıtım adımları, yeniden açılış, rastgele kullanım (monkey).
# Kullanım: acilis_denemesi.sh <apk>   Sonuç: "SONUC ..." satırları; çökme/ANR varsa çıkış kodu 1.
APK="$1"; P=akin.ai2; API=$(adb shell getprop ro.build.version.sdk | tr -d '\r'); BAD=0
img () { adb exec-out screencap -p > s.png 2>/dev/null; python3 - "$1" <<'PY'
import sys, io, base64
from PIL import Image
try:
    i = Image.open("s.png").convert("RGB"); i.thumbnail((300, 660)); b = io.BytesIO(); i.save(b, "JPEG", quality=55)
    print("IMG:" + sys.argv[1] + ":" + base64.b64encode(b.getvalue()).decode())
except Exception as e: print("görüntü yok", e)
PY
}
start () { adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; }
tap () { # yazısı eşleşen ilk öğeye dokun
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > u.xml 2>/dev/null
  XY=$(python3 - "$1" <<'PY'
import re, sys
s = open("u.xml", encoding="utf-8", errors="ignore").read()
for m in re.finditer(r"<node[^>]*>", s):
    n = m.group(0); t = re.search(r' text="([^"]*)"', n); b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    r = re.search(r' resource-id="([^"]*)"', n)
    if b and ((t and re.search(sys.argv[1], t.group(1))) or (r and r.group(1) and re.search(sys.argv[1], r.group(1)))):
        x1, y1, x2, y2 = map(int, b.groups()); print((x1 + x2) // 2, (y1 + y2) // 2); break
PY
)
  [ -n "$XY" ] && adb shell input tap $XY && echo "  dokunuldu: $1" || { echo "  bulunamadı: $1"; return 1; }
}
check () { # aşama adı
  local c a pid
  c=$(adb logcat -b crash -d 2>/dev/null | grep -cE "Process: $P|>>> $P <<<"); a=$(adb logcat -d 2>/dev/null | grep -cE "ANR in $P")
  pid=$(adb shell pidof $P | tr -d '\r'); echo "SONUC api=$API dil=$L asama=$1 cokme=$c anr=$a calisiyor=$([ -n "$pid" ] && echo evet || echo HAYIR)"
  if [ "$c" -gt 0 ] || [ "$a" -gt 0 ]; then BAD=1; adb logcat -b crash -d | grep -v "^-----" | head -45; adb logcat -d | grep -A12 "ANR in $P" | head -20; adb logcat -b all -c; fi
}
DENY="^(İzin verme|Reddet|REDDET|DENY|Deny|Don.t allow)$|permission_deny_button$"
ALLOW="permission_allow_foreground_only_button$|permission_allow_button$"
pref () { adb shell cat /data/data/$P/shared_prefs/ramazan_rehberi_prefs.xml | python3 -c "import re,sys; m=re.search(r'name=\"$1\"(?: value=\"([^\"]*)\"|>([^<]*)<)', sys.stdin.read()); print((m.group(1) or m.group(2)) if m else '')"; }
# Gerçek alarm denemesi: saat vakitten 25 sn öncesine alınır, telefon uyku moduna (Doze) sokulur, bildirimin geldiği ölçülür
vakit () { # ad  bildirim-no  gün(MMDD)  SS:DD  yıl
  local when; when=$(python3 -c "import datetime as d; t=d.datetime.strptime('$5$3 $4','%Y%m%d %H:%M')-d.timedelta(seconds=25); print(t.strftime('%m%d%H%M%Y.%S'))")
  adb shell cmd notification cancel_all >/dev/null 2>&1; adb shell service call notification 1 >/dev/null 2>&1
  adb shell "date $when" >/dev/null; sleep 4
  adb shell input keyevent 223; adb shell dumpsys battery unplug >/dev/null; adb shell dumpsys deviceidle force-idle >/dev/null 2>&1
  local gec=yok; for i in $(seq 1 45); do
    if adb shell dumpsys notification --noredact 2>/dev/null | grep -qE "NotificationRecord.*pkg=$P .*id=$2 "; then gec=$(adb shell date +%H:%M:%S | tr -d '\r'); break; fi; sleep 1; done
  echo "VAKIT api=$API $1 beklenen=$4:00 geldi=$gec"; [ "$gec" = yok ] && BAD=1
  adb shell dumpsys deviceidle unforce >/dev/null 2>&1; adb shell dumpsys battery reset >/dev/null; adb shell input keyevent 224; adb shell input keyevent 82
}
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
    adb emu geo fix 29.03 40.99 >/dev/null; tap "Konumumu bul"; sleep 4; tap "$ALLOW"; adb emu geo fix 29.03 40.99 >/dev/null; sleep 16
  else
    tap "Choose my city"; sleep 3; tap "Search city"; sleep 2; adb shell input text istanb; sleep 2; adb shell input keyevent 4; sleep 2; tap "^İstanbul$"; sleep 3; tap "^Kadıköy$"; sleep 8
  fi
  check konum-secildi; img "$API-$L-2"; echo "  yer: $(pref key_province) / $(pref key_district)"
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
    adb shell "date ${1}0100${2}.00" >/dev/null; sleep 5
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
  adb shell monkey -p $P -s 42 --throttle 150 --pct-syskeys 0 --pct-appswitch 5 700 > monkey.txt 2>&1; tail -2 monkey.txt; check rastgele-kullanim; img "$API-$L-5"
  adb shell dumpsys gfxinfo $P 2>/dev/null | grep -E "Total frames|Janky frames:" | head -2
done
exit $BAD
