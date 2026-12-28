# Sonraki Android sürümü (bekleyen birikimli değişiklikler)

Kullanıcı isteği (21 Aralık 2026): yeni güncelleme şimdilik yayınlanmayacak; değişiklikler sonraki sürümde birlikte çıkacak.

- Sürüm: **1.2.2 / kod 16** (14 dahili teste yüklendi; 15 hiç yüklenmedi). Kullanıcı 25 Aralık 2026'da hazırlanmasını onayladı; hedef kanal **dahili test**.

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

4. İlk açılış: hazır şehir (Manisa/Saruhanlı) ve isim adımı kalktı. "Neredesin?" → bugünün vakitleriyle ezan bildirimi → izin kapalıysa
   "tam dakikasında" alarm izni. Dil telefondan gelir. Ana sayfada bildirim kapalı / engelli / gecikebilir uyarı kartı.
5. Vakit: ekran, bildirim ve widget tek kaynaktan (`PrayerTable`). Resmî yıllık tablo saklanır, arka planda yenilenir.
   Düzelenler: öğle/ikindi/yatsı "vaktinden önce" hatırlatmaları hiç gelmiyordu; başka hesap yönteminde bildirim ekrandan farklı saatte
   geliyordu; günlerce açılmayan telefonda eski saatler kalıyordu; vakte saniyeler kala açılan uygulama o ezanı atlatıyordu.
6. Kıble: adında İ, Ş, Ç, Ğ, Ü, Ö geçen illerde konum izni yoksa pusula açılmıyordu; kalibrasyon ekranı her açılışta çıkıyordu;
   manyetik etkide sessizce yanlış gösteriyordu (artık uyarır).
7. Günün Hatırlatması: günde en çok bir manevi bildirim (21:00, saati seçilir, kapatılır); o gün uygulama açıldıysa gelmez.

8. Günün Kıssası: 60 kıssa (TR/EN), ana sayfada kart, okuma ekranı, paylaşma, Dahası → Kıssalar. Günlük hatırlatma salı/perşembe/pazar kıssa olur.
   Uzak havuz `gh-pages/ezan-vakit/kissalar.json` (yoksa uygulamadaki 60 kıssa çalışır); gh-pages'e koymak için kullanıcı izni gerekir.
9. Video: görüntü gelene kadar kapak görseli, kendiliğinden başlama, yedek yayınlar (`kabe_live_video_id` = "kimlik1, kimlik2"), "Tekrar dene".
10. İlk 7 gün kartı (günde bir özellik) + widget önerisi; Play puan penceresi iyi bir andan sonra, en erken 60 günde bir; Ayarlar'da "puanla".
11. Kur'an Dinle, Kâbe Canlı ve Esmaü'l-Hüsna menülerden kaldırıldı (ekran kodları duruyor, giriş yok; bu yüzden 1. ve 9. madde kullanıcıya görünmez).
    Kıble, Zikirmatik ve Kaza Dahası'ndan kalktı; ana sayfadan açılır.
    "Reklamsız Premium" kartı Dahası ekranının en altına indi.
12. Zekât: gram altın fiyatı sorulmaz, her gün internetten gelir (son fiyat saklanır). Gram, 22/14 ayar, çeyrek, yarım, tam, gümüş, dolar, euro
    miktarı yazılır, TL karşılığı görünür. Fitre/fidye: artı-eksi düğmeleri; sonuç üstte sabit.
13. Rahmet Defteri (Dahası): vefat eden yakınlar, okunan Fâtiha/Yâsîn/İhlâs; yıl dönümü 10:00, kandil/arefe/perşembe 20:00 hatırlatma. Yedeğe girer.
14. Vakit Yoldaşı (Takip): seçilen vakit işaretlenmediyse vakit çıkmadan bir kez hatırlatır; ana sayfa en çok işaretlenmeyen vakit için önerir.
15. Namazdan Sonra: ana sayfada "Kıldım" deyince açılır (kapatılabilir): istiğfar, Âyetü'l-Kürsî, 33'er tesbih, dua, günün ayeti.
    13 ve 15'ten çıkarken geçiş reklamı gösterilmez.

8–15 derlendi ve birim testleri geçti; cihaz denemesi: `scripts/ekran_denemesi.sh` (Android 8, 12, 14, 16).
sonra emülatörde yeni ekranları dene.

## Yayın öncesi (magaza-yayini → ÇÖKME KAPISI)
- Önce dahili test → ön lansman raporu.
- Sürüm notu taslağı:
  - tr: "Ezan bildirimleri daha güvenilir, vaktinden önce hatırlatma düzeltildi" / "İlk kurulum kısaldı" / "Kıble pusulası iyileştirildi" / "Günde bir manevi hatırlatma (Ayarlar'dan kapatılabilir)" / "Saat uygulaması telefon olmadan da vakitleri gösteriyor"
  - en: "More reliable adhan notifications; reminders before prayers fixed" / "Shorter first setup" / "Improved qibla compass" / "One daily spiritual reminder (can be turned off in Settings)" / "The watch app shows prayer times without the phone"

## Durum: 26 Aralık 2026
1.3.0 (kod 16, saat 1000016, uygulama kodu `4ad0d6ae`) %20 kademeli olarak Play incelemesine gönderildi; yeni ilan metni ve görseller de gönderildi. 24 saat sonra vitals temizse %100.
27 Aralık 2026: çökme kaydı yok, oran %50 yapıldı. 28 Aralık akşamı yeniden bakılacak, temizse %100.
29 Aralık 2026: 1.3.0 (kod 16, saat 1000016) %100 — herkese açık; çökme kaydı yok.
