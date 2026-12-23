# Sonraki Android sürümü (bekleyen birikimli değişiklikler)

Kullanıcı isteği (21 Aralık 2026): yeni güncelleme şimdilik yayınlanmayacak; değişiklikler sonraki sürümde birlikte çıkacak.

- Sürüm kodu: **en az 15** olmalı (14 / 1.2.2 dahili test kanalına yüklendi, o yüzden kullanıldı). Ad: 1.2.2.
- Dahili testteki 14, oynatıcısız (kapak kartı) eski denemedir; sonraki sürüm onun yerine geçer.

## İçerik
1. Kur'an Dinle / Kâbe Canlı: uygulama içi oynatıcı `android-youtube-player` kütüphanesiyle (13.1.0).
   Siyah pencere sorunu (1.2.0–1.2.1). 20 sn'de açılmazsa / hata verirse kapak kartı + YouTube uygulaması.
   Uzaktan anahtar: Remote Config `video_in_app` (false → herkes için kapak kartı, güncelleme gerekmez).
2. Kıble: telefon yatay tutulunca ibrenin 180° ters göstermesi düzeltildi.
3. Saat (Wear OS): tek başına çalışır (`standalone=true`). Telefon bugün eşitlemediyse vakitleri saatin konumu +
   AlAdhan (yöntem 13, Diyanet) ile kendisi alır, ayı topluca saklar; telefon bağlıysa ilçe vakitleri önceliklidir.
   Yeni izinler (saat): INTERNET, konum (kaba/hassas). Telefon uygulaması konumu zaten kullanıyor; Veri güvenliği
   formunda "Yaklaşık konum" beyanının saat için de geçerli olduğunu kontrol et.
   Sebep: Play'de "Saat" sekmesi görünmüyor; olası Wear kalite reddi (telefonsuz açılınca yalnız "--:--").

## Yayın öncesi (magaza-yayini → ÇÖKME KAPISI)
- Önce dahili/kapalı test → ön lansman raporu + kullanıcı telefonunda Kur'an Dinle ve Kâbe Canlı'da video gerçekten görünüyor mu.
- Sürüm notu taslağı:
  - tr: "Kur'an Dinle ve Kâbe Canlı videoları uygulama içinde oynatılıyor" / "Kıble pusulası telefon yan tutulduğunda da doğru gösteriyor" / "Saat uygulaması telefon olmadan da namaz vakitlerini gösteriyor"
  - en: "Quran audio and Kaaba live videos play inside the app" / "Qibla compass is correct when the phone is held sideways" / "The watch app now shows prayer times without the phone"
