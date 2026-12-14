# iOS 1.1.0: sonraki gönderim taslağı (henüz gönderilmedi)

1.0.1 (build 10) incelemedeyken ad değiştirilemez. 1.0.1 onaylanınca ya da reddedilince bu metinler kullanılır.
Gönderim yalnız Özkan açıkça isteyince yapılır.

## Ad ve alt başlık
| | TR | EN |
|---|---|---|
| Ad (30) | Ezan & Vakit: Namaz Takibi | Ezan & Vakit: Prayer Tracker |
| Alt başlık (30) | Vakit, oruç ve kaza takibi | Prayer times, fasting & qada |

## Anahtar kelimeler (100)
- TR: `namaz,vakit,ezan,kaza,kıble,oruç,iftar,sahur,imsak,kuran,hatim,zikirmatik,ramazan,seri,widget`
- EN: `salah,azan,qibla,qada,fasting,iftar,suhoor,quran,ramadan,muslim,adhan,streak,widget,tasbih`

## Yenilikler (TR)
- Ana sayfa ve widget'larda vakte göre değişen gökyüzü görselleri
- Ana sayfada Kıldım düğmesi ve günlük seri
- Takip ekranında "Bugün oruçluyum"; oruçlu günlerde iftar sayacı ve iftar menüsü
- Yurt dışı için vakit hesaplama yöntemleri (MWL, ISNA, Ümmü'l-Kurâ, Mısır, UOIF) ve Hanefi ikindi
- Hata düzeltmeleri ve performans iyileştirmeleri

## Yenilikler (EN)
- Sky images that change with the prayer time on Home and widgets
- Prayed button and daily streak on Home
- "I'm fasting today" in Tracking, with iftar countdown and menu on fasting days
- Calculation methods for outside Türkiye (MWL, ISNA, Umm al-Qura, Egypt, UOIF) and Hanafi asr
- Bug fixes and performance improvements

## İnceleme notu (4.3 tekrarına karşı)
This app is not a template. Its core is personal prayer tracking: users mark each of the five daily
prayers (from Home, the Prayed widget, the notification action or Siri), see weekly/monthly stats and
streaks, and missed prayers are automatically added to a qada log. It also tracks fasting days.
Prayer times use the official Diyanet district tables in Türkiye and selectable calculation methods abroad.
No account and no ads in this version. All tracking data stays on the device.

## Ekran görüntüsü sırası
1. Takip (halka, seri, Kıldım)  2. Ana sayfa (vakit görseli)  3. Kıldım widget'ı + Canlı Etkinlik
4. Kaza  5. Oruç / iftar  6. Kur'an + hatim  7. Kıble  8. Ramazan rehberi

## Kapalı olanlar (onaydan sonraki güncellemede açılacak)
- Reklam: `Ads.enabled = false`, `InterstitialAds.interstitialEnabled = false`. Gerçek iOS AdMob kimlikleri
  `ios/project.yml` içindeki `GAD_APP_ID` / `GAD_BANNER_ID` / `GAD_INTERSTITIAL_ID` alanlarına yazılacak.
  Android kimlikleri iOS'ta kullanılamaz.
- Premium: `PremiumManager.enabled = false`. Ürünler App Store Connect'te oluşturulunca açılacak.
- Açıldığında gizlilik etiketi (App Privacy) ve ATT/UMP güncellenmeli.
