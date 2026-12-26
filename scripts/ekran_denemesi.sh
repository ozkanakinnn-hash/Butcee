#!/bin/bash
# 1.3 ekranları gerçek cihazda: Namazdan Sonra, Rahmet Defteri, Kıssa, Zekât (canlı altın fiyatı), Takip; Vakit Yoldaşı ve Rahmet bildirimleri.
# Kullanım: ekran_denemesi.sh <apk>   Bulunamayan düğme, çökme ya da gelmeyen bildirim: çıkış kodu 1.
APK="$1"; P=akin.ai2; API=$(adb shell getprop ro.build.version.sdk | tr -d '\r'); BAD=0; L=tr
. "$(dirname "$0")/cihaz_ortak.sh"
XML=/data/data/$P/shared_prefs/ramazan_rehberi_prefs.xml
must () { tap "$1" || { sleep 3; tap "$1"; } || { echo "SONUC api=$API dil=$L EKSIK=$1"; img "$API-$L-eksik"; BAD=1; }; }
var () { # ekranda bu yazı görünmeli
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml > u.xml 2>/dev/null
  grep -qE "$1" u.xml && echo "  var: $1" || { echo "SONUC api=$API dil=$L YAZI_YOK=$1"; img "$API-$L-yaziyok"; BAD=1; }; }
geri () { adb shell input keyevent 4; sleep 3; }
kaydir () { adb shell input swipe 540 1700 540 500 400; sleep 2; }
adb root >/dev/null 2>&1; sleep 4; adb wait-for-device; adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0; adb shell setprop persist.sys.timezone Europe/Istanbul
adb shell input keyevent 82; adb logcat -b all -c; adb install "$APK" | tail -1
start; sleep 12; adb shell am force-stop $P
[ "$API" -ge 33 ] && adb shell pm grant $P android.permission.POST_NOTIFICATIONS
[ "$API" -ge 31 ] && adb shell appops set $P SCHEDULE_EXACT_ALARM allow
ayar () { # dil; namaz işaretleri de silinir ki her turda "Kıldım" yeniden basılabilsin
  adb shell am force-stop $P; adb shell rm -f /data/data/$P/shared_prefs/prayer_log.xml; cat > p.xml <<X
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
<boolean name="key_onboarding_completed" value="true" /><boolean name="key_notif_enabled" value="true" /><string name="key_theme_mode">DARK</string>
<string name="key_country">Türkiye</string><string name="key_province">İstanbul</string><string name="key_district">Kadıköy</string><string name="key_language">$1</string>
<set name="key_companion_vakits"><string>IKINDI</string></set>
</map>
X
  adb push p.xml /data/local/tmp/p.xml >/dev/null; adb shell "cat /data/local/tmp/p.xml > $XML"; }
for L in tr en; do
  ayar $L
  if [ $L = tr ]; then SONRA="Dahası"; DEVAM="^Devam$"; GEC="^Geç$"; KIL="kıldım olarak işaretle"; DEFTER="^Rahmet Defteri$"; EKLE="^Yakınını ekle$"; AD="^Adı"; TARIH="Vefat tarihini"; SEC="^Seç$"; KAYDET="^Kaydet$"; ZEKAT="Fitre & Zekât|Fitre &amp; Zekât"; ZSEKME="^Zekât$"; GRAM="Gram altın"; KISSA="^Kıssalar$"; TAKIP="^Takip$"; YOLDAS="Vakit Yoldaşı"; FIYAT="1 gram altın: "; BITTI="Allah kabul etsin"
  else SONRA="^More$"; DEVAM="^Continue$"; GEC="^Skip$"; KIL="mark as prayed"; DEFTER="^Book of Mercy$"; EKLE="^Add someone$"; AD="^Name"; TARIH="Date of passing"; SEC="^Select$"; KAYDET="^Save$"; ZEKAT="Zakat"; ZSEKME="^Zakat$"; GRAM="24 carat"; KISSA="^Stories$"; TAKIP="^Tracking$"; YOLDAS="Prayer Companion"; FIYAT="1 gram of gold: "; BITTI="May God accept it"; fi
  start; sleep 14; check ana-sayfa; img "$API-$L-e1"
  # Kıldım → Namazdan Sonra: 3 dokunuş, dua, Âyetü'l-Kürsî, üç tesbihi geç, tevhid, dua, bitiş
  must "$KIL"; sleep 4; img "$API-$L-e2"; must "$GEC"; sleep 1; must "$DEVAM"; sleep 2; img "$API-$L-e3"; must "$DEVAM"; sleep 1
  for n in 1 2 3; do must "$GEC"; sleep 1; done; must "$DEVAM"; sleep 1; must "$DEVAM"; sleep 2; var "$BITTI"; img "$API-$L-e4"; geri; check namazdan-sonra
  kaydir; img "$API-$L-e5"
  must "$SONRA"; sleep 3; img "$API-$L-e6"
  must "$DEFTER"; sleep 3; img "$API-$L-e7"
  if [ $L = tr ]; then
    must "$EKLE"; sleep 3; must "$AD"; sleep 2; adb shell input text Babam; sleep 1; geri; must "$TARIH"; sleep 4; img "$API-$L-e8"; must "$SEC"; sleep 2; must "$KAYDET"; sleep 3
    var "Babam"; must "^Yâsîn$"; sleep 2; must "Yâsîn'i aç|Yâsîn&#39;i aç|Yâsîn&apos;i aç"; sleep 5; img "$API-$L-e9"; geri; var "Babam"; img "$API-$L-e10"
  fi
  geri; check rahmet-defteri
  must "$KISSA"; sleep 4; img "$API-$L-e11"; geri; check kissa
  # Satır alt menünün altında kalmasın diye görünene kadar kaydır
  for n in 1 2 3; do kaydir; tap "$ZEKAT" && break; done; img "$API-$L-e12"; sleep 3; img "$API-$L-e13"; must "$ZSEKME"; sleep 12; var "$FIYAT"; must "$GRAM"; tap "^0$"; sleep 1; adb shell input text 100; sleep 2; geri; img "$API-$L-e14"; geri; check zekat
  must "$TAKIP"; sleep 3; kaydir; kaydir; var "$YOLDAS"; img "$API-$L-e15"; check takip
done
# Arada bir çıkan açılış çökmeleri: art arda soğuk açılış
for n in 1 2 3 4 5 6 7 8; do adb shell am force-stop $P; sleep 1; start; sleep 9; done; check art-arda-acilis
# Bildirimler: ertesi perşembe, uygulama açılmadan. İkindi işaretlenmedi → akşamdan 45 dk önce; 20:00 civarı Rahmet Defteri
ayar tr; start; sleep 14; adb shell input keyevent 3
P2=$(python3 - "$(adb shell date +%Y-%m-%d | tr -d '\r')" <<'PY'
import datetime as d, sys
t = d.date.fromisoformat(sys.argv[1]) + d.timedelta(1)
while t.weekday() != 3: t += d.timedelta(1)
print(t.strftime("%m%d %Y"))
PY
); set -- $P2
adb shell "date ${1}0100${2}.00" >/dev/null; sleep 6
AKSAM=$(pref key_last_aksam); ONCE=$(python3 -c "h,m=map(int,'$AKSAM'.split(':')); t=h*60+m-45; print('%02d:%02d'%(t//60,t%60))")
vakit yoldas 7223 $1 "$ONCE" $2
RAHMET=$(python3 - "$AKSAM" "$(pref key_last_yatsi)" <<'PY'
import sys
t = 20 * 60
for x in sys.argv[1:]:
    h, m = map(int, x.split(":"))
    if abs(t - h * 60 - m) < 15: t = h * 60 + m + 30
print("%02d:%02d" % (t // 60, t % 60))
PY
)
vakit rahmet 7306 $1 "$RAHMET" $2
adb shell cmd statusbar expand-notifications; sleep 3; img "$API-tr-e16"; 
# Gölge bazen açılmadan kapanır: açılıp başlık görünene kadar yeniden dene
for n in 1 2 3; do tap "^Cuma gecesi$" && break; adb shell input keyevent 224; adb shell wm dismiss-keyguard; adb shell input keyevent 3; sleep 2; adb shell cmd statusbar expand-notifications; sleep 4; [ $n = 3 ] && must "^Cuma gecesi$"; done; sleep 8; var "Babam"; img "$API-tr-e17"; check bildirimden-acilis
exit $BAD
