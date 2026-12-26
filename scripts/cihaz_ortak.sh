#!/bin/bash
# Cihaz denemelerinin ortak işlevleri (P, API, L, BAD değişkenlerini çağıran betik verir)
# Yanıt vermeyen bir emülatör komutu denemeyi sonsuza kadar bekletmesin; hangi komutun takıldığı yazılır
adb () { local s=60 c; [ "$1" = install ] && s=240; [ "$1" = wait-for-device ] && s=300; timeout $s "$ADB" "$@"; c=$?; [ $c = 124 ] && echo "  ZAMANASIMI adb $(echo "$*" | cut -c1-90)" >&2; return $c; }
ADB=$(type -P adb)
img () { adb exec-out screencap -p > s.png 2>/dev/null; python3 - "$1" <<'PY'
import sys, io, base64
from PIL import Image
try:
    i = Image.open("s.png").convert("RGB"); i.thumbnail((300, 660)); b = io.BytesIO(); i.save(b, "JPEG", quality=55)
    print("IMG:" + sys.argv[1] + ":" + base64.b64encode(b.getvalue()).decode())
except Exception as e: print("görüntü yok", e)
PY
}
# Emülatörün kendi "Pixel Launcher yanıt vermiyor" penceresi ekranı kapatmasın (uygulamanın ANR'si günlükten sayılır)
start () { adb shell settings put global hide_error_dialogs 1; adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; }
tap () { # yazısı eşleşen ilk öğeye dokun
  # Ekran okuma bazen başarısız olur (imleç yanıp sönerken); eski dökümle yanlış karar verme, yeniden dene
  local k; for k in 1 2 3; do adb shell rm -f /sdcard/u.xml; adb shell uiautomator dump /sdcard/u.xml 2>&1 | grep -q "dumped to" && break; sleep 1; done; adb shell cat /sdcard/u.xml > u.xml 2>/dev/null
  # Emülatörün kendi "… yanıt vermiyor" penceresi açıksa "Bekle"ye bas ve yeniden oku; bizim uygulamamızsa hatadır
  if [ -z "$2" ] && grep -qE "isn.t responding|isn&apos;t responding|isn&#39;t responding|yanıt vermiyor" u.xml; then
    grep -oE 'text="[^"]*(responding|yanıt vermiyor)[^"]*"' u.xml | head -1 | sed 's/^/  PENCERE /'
    grep -E 'text="Ezan[^"]*(responding|yanıt vermiyor)' u.xml >/dev/null && BAD=1
    tap "^(Wait|Bekle)$" ic; sleep 2; tap "$1" ic; return $?
  fi
  XY=$(python3 - "$1" <<'PY'
import re, sys
s = open("u.xml", encoding="utf-8", errors="ignore").read()
for m in re.finditer(r"<node[^>]*>", s):
    n = m.group(0); t = re.search(r' text="([^"]*)"', n); b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    r = re.search(r' resource-id="([^"]*)"', n)
    c = re.search(r' content-desc="([^"]*)"', n)
    if b and ((t and re.search(sys.argv[1], t.group(1))) or (r and r.group(1) and re.search(sys.argv[1], r.group(1))) or (c and c.group(1) and re.search(sys.argv[1], c.group(1)))):
        x1, y1, x2, y2 = map(int, b.groups()); print((x1 + x2) // 2, (y1 + y2) // 2); break
PY
)
  [ -n "$XY" ] && adb shell input tap $XY && echo "  dokunuldu: $1" || { echo "  bulunamadı: $1"; return 1; }
}
check () { # aşama adı
  local c a pid
  c=$(adb logcat -b crash -d 2>/dev/null | grep -cE "Process: $P|>>> $P <<<"); a=$(adb logcat -d 2>/dev/null | grep -cE "ANR in $P")
  pid=$(adb shell pidof $P | tr -d '\r'); echo "SONUC api=$API dil=$L asama=$1 cokme=$c anr=$a calisiyor=$([ -n "$pid" ] && echo evet || echo HAYIR)"
  # Çökme kaydı olmadan kapanma da hatadır; Android 11+ kapanma nedenini söyler (rastgele kullanım uygulamadan çıkabilir)
  if [ -z "$pid" ]; then
    adb shell dumpsys activity exit-info $P 2>/dev/null | grep -E "timestamp=|reason=|description=" | head -6 | sed 's/^/  KAPANMA /'
    [ "$1" != rastgele-kullanim ] && BAD=1
  fi
  if [ "$c" -gt 0 ] || [ "$a" -gt 0 ]; then BAD=1; adb logcat -b crash -d | grep -v "^-----" | head -45; adb logcat -d | grep -A12 "ANR in $P" | head -20; adb logcat -b all -c; fi
}
# Rastgele dokunma, en çok 4 dk. 90 sn'yi geçerse kimin beklettiğini yazar: uygulamanın ana iş parçacığı mı, sistemin dokunma kuyruğu mu
rastgele () {
  "$ADB" shell monkey -p $P -s 42 --throttle 150 --pct-syskeys 0 --pct-appswitch 5 700 > monkey.txt 2>&1 & local m=$! t=0
  while kill -0 $m 2>/dev/null; do sleep 5; t=$((t+5))
    if [ $t = 90 ]; then
      echo "  YAVAS api=$API: rastgele dokunma 90 sn'yi aştı"; adb shell top -b -n 1 2>/dev/null | head -14 | tail -9
      for w in $P system_server; do
        adb shell "rm -f /data/anr/*; kill -3 \$(pidof $w)"; sleep 4
        adb shell "cat /data/anr/*" 2>/dev/null > iz.txt
        echo "  -- $w"; [ $w = $P ] && grep -A18 '^"main"' iz.txt | head -22 || grep -B14 -A6 -i "injectInput" iz.txt | head -45
      done
    fi
    if [ $t -ge 240 ]; then echo "  rastgele dokunma 4 dakikada kesildi"; adb shell "pkill -f monkey" ; kill $m 2>/dev/null; break; fi
  done; wait $m 2>/dev/null; tail -2 monkey.txt
}
DENY="^(İzin verme|Reddet|REDDET|DENY|Deny|Don.t allow)$|permission_deny_button$"
ALLOW="permission_allow_foreground_only_button$|permission_allow_button$"
pref () { adb shell cat /data/data/$P/shared_prefs/ramazan_rehberi_prefs.xml | python3 -c "import re,sys; m=re.search(r'name=\"$1\"(?: value=\"([^\"]*)\"|>([^<]*)<)', sys.stdin.read()); print((m.group(1) or m.group(2)) if m else '')"; }
# Uygulamanın o anki bildirim başlık ve metinleri
metin () { adb shell dumpsys notification --noredact 2>/dev/null | python3 -c "
import re,sys
s=sys.stdin.read()
print(' | '.join(dict.fromkeys(' / '.join(re.findall(r'android\.(?:title|text)=\w+ \(([^\n]*)\)',b)[:2]) for b in s.split('NotificationRecord(')[1:] if 'pkg=$P ' in b[:300])) or '-')"; }
# Gerçek alarm denemesi: saat vakitten 25 sn öncesine alınır, telefon uyku moduna (Doze) sokulur, bildirimin geldiği ölçülür
vakit () { # ad  bildirim-no  gün(MMDD)  SS:DD  yıl
  local when; when=$(python3 -c "import datetime as d; t=d.datetime.strptime('$5$3 $4','%Y%m%d %H:%M')-d.timedelta(seconds=25); print(t.strftime('%m%d%H%M%Y.%S'))")
  adb shell cmd notification cancel_all >/dev/null 2>&1; adb shell service call notification 1 >/dev/null 2>&1
  adb shell "date $when" >/dev/null; sleep 4
  # Android 7 emülatörü ekran kapanıp açılınca bütünüyle donuyor (date bile yanıt vermiyor): orada ekran açık ölçülür
  [ $API -gt 24 ] && { adb shell input keyevent 223; adb shell dumpsys battery unplug >/dev/null; adb shell dumpsys deviceidle force-idle >/dev/null 2>&1; }
  local gec=yok; for i in $(seq 1 45); do
    if adb shell dumpsys notification --noredact 2>/dev/null | grep -qE "NotificationRecord.*pkg=$P .*id=$2 "; then gec=$(adb shell date +%H:%M:%S | tr -d '\r'); break; fi; sleep 1; done
  # Android'in kaydettiği gönderilme anı (ölçümün kendi yavaşlığından etkilenmez)
  local an; an=$(adb shell dumpsys notification --noredact 2>/dev/null | python3 -c "
import re,sys,datetime as d
s=sys.stdin.read(); i=[m.start() for m in re.finditer(r'NotificationRecord\(.*pkg=$P .*id=$2 ',s)]
m=re.search(r'mCreationTimeMs=(\d+)',s[i[0]:]) if i else None
print((d.datetime.fromtimestamp(int(m[1])/1000,d.timezone(d.timedelta(hours=3)))).strftime('%M:%S') if m else '?')")
  echo "VAKIT api=$API $1 beklenen=$4:00 geldi=$gec gonderildi=dk:sn=$an metin=$(metin)"; [ "$gec" = yok ] && BAD=1
  [ $API -gt 24 ] || return 0
  adb shell dumpsys deviceidle unforce >/dev/null 2>&1; adb shell dumpsys battery reset >/dev/null; adb shell input keyevent 224; adb shell input keyevent 82
}
