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
    if t and b and re.search(sys.argv[1], t.group(1)):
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
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device
for L in tr-TR en-US; do
  adb shell "setprop persist.sys.locale $L; setprop ctl.restart zygote"; sleep 25
  for i in $(seq 1 40); do adb shell pm path android >/dev/null 2>&1 && [ "$(adb shell getprop init.svc.bootanim | tr -d '\r')" = stopped ] && break; sleep 3; done
  for i in $(seq 1 40); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && adb shell dumpsys activity activities 2>/dev/null | grep -qi "ResumedActivity.*launcher" && break; sleep 3; done
  sleep 8; adb shell input keyevent 82; adb uninstall $P >/dev/null 2>&1; adb logcat -b all -c
  adb install "$APK" | tail -1
  start; sleep 15; check ilk-acilis; img "$API-$L-1"
  tap "Devam|Continue|Next"; sleep 3; tap "Devam|Continue|Next"; sleep 3; img "$API-$L-2"; tap "Başla|Start"; sleep 20; check ana-sayfa; img "$API-$L-3"
  # İzin penceresi açıkken kapatılırsa pencere asılı kalır ve uygulama açılmaz: önce yanıtla, sonra yeniden aç
  tap "^(İzin verme|Reddet|REDDET|DENY|Deny|Don.t allow)$"; sleep 4; check izin-sonrasi
  for n in 1 2 3; do
    adb shell am force-stop $P; sleep 2; start; sleep 12
    adb shell dumpsys activity activities | grep -m1 -E "ResumedActivity" | cut -c1-160
    tap "^(İzin verme|Reddet|REDDET|DENY|Deny|Don.t allow)$" >/dev/null; sleep 2; check yeniden-acilis-$n
  done
  img "$API-$L-4"
  # Konum izni verilmiş kullanıcı
  adb shell pm grant $P android.permission.ACCESS_COARSE_LOCATION; adb shell pm grant $P android.permission.ACCESS_FINE_LOCATION
  adb shell am force-stop $P; sleep 2; start; sleep 12; check izinli-acilis; img "$API-$L-6"
  adb shell monkey -p $P -s 42 --throttle 150 --pct-syskeys 0 --pct-appswitch 5 700 > monkey.txt 2>&1; tail -2 monkey.txt; check rastgele-kullanim; img "$API-$L-5"
  adb shell dumpsys gfxinfo $P 2>/dev/null | grep -E "Total frames|Janky frames:" | head -2
done
exit $BAD
