# Aşama 4 — Oyuncu dostu reklam ve gelir altyapısı (v0.4.0)

15 Aralık 2026. **Kod ve yerel kontroller yapıldı; Android/iOS reklam SDK kurulumu, mobil yapı ve gerçek cihaz test reklamı henüz tamamlanmadı.**

**Aşama 5 güncellemesi:** Resmi v5.1.0 editör paketi ve Android/iOS 4.7.2 yerel eklenti arşivleri indirildi, hash doğrulaması yapıldı ve yerel ortamda kuruldu. Mobil SDK/export templates/Xcode cihaz testi hâlâ eksik. Güncel durum: [PHASE-05.md](PHASE-05.md).

## Referans araştırması (kamuya açık mağaza verileri)

Shawarma Legend / Döner Efsanesi ücretsiz; Google Play, hem reklam hem uygulama içi satın alma sunduğunu doğruluyor. ABD App Store kaydında reklam kaldırma ($2,99) ve geliştiriciyi destekleme ($0,99) satın almaları listeleniyor; Türkiye fiyatı olarak alınmamalı. iOS sürüm geçmişi birkaç güncellemede reklam sayısının azaltıldığını belirtiyor. Mağaza incelemelerinde bazı oyuncular açılışta uzun reklam, sık reklam ve çevrimdışı oyunun ücretli olması hakkında şikâyet bildirmiş. Bunlar bireysel yorumlardır, ölçülmüş reklam sıklığı veya doğrulanmış fiyat/gelir değildir. Reklam biçimlerinin tam dağılımı ve kazanç miktarı kamuya açık mağaza kaydından belirlenemiyor. Oyunun varlıkları, kodu ve tasarımı kopyalanmadı.

Kaynaklar (15.12.2026):
- https://play.google.com/store/apps/details?gl=us&hl=en&id=com.company.shaw
- https://play.google.com/store/apps/details?hl=en_US&id=com.company.shaw
- https://apps.apple.com/us/app/shawarma-legend/id6479530421?platform=ipad
- https://apps.apple.com/tr/app/shawarma-legend/id6479530421
- https://developers.google.com/admob/android/test-ads
- https://developers.google.com/admob/ios/test-ads
- https://developers.google.com/admob/android/privacy
- https://developers.google.com/admob/ios/rewarded
- https://poingstudios.github.io/godot-admob-plugin/5.1/reference/
- https://github.com/poingstudios/godot-admob-plugin/releases/tag/v5.1.0

## Oyunun gelir kararı ve reklam kuralları

| Yer | Reklam türü | Oyuncu değeri |
|---|---|---|
| Geliştirme mağazası | İsteğe bağlı ödüllü video | 3 token |
| Gün sonu | İsteğe bağlı ödüllü video | 3 token |
| Oyun başlangıcı, sipariş hazırlama, servis, müşteri olayları | Yok | Kesintisiz oynanış |
| Kalıcı banner / otomatik geçiş reklamı | Yok | Tezgâh alanı korunur |
| Uygulama içi satın alma | İleride seçenek, bu aşama uygulanmadı | İsteğe bağlı kozmetik/destek içeriği düşünülebilir; onay gerekir |

- İki konum aynı yerel hesaba ve takvim gününe bağlı: toplam 5 tamamlanmış video = 15 token/gün. Oturum içi 45 saniye ara (tamamlama, iptal veya hata sonrası). Kullanıcı video izlemek zorunda değil; altınlı ilerleme yolu korunuyor.
- Reklam yalnızca ilgili butona dokunulduğunda başlar. Oyun içi gün geçişi reklam işlemi boyunca engellenir, reklam tamamlanmazsa ödül yok. Eklenti eksikse, izin güncellenemezse, reklam doldurulmazsa veya 30 saniye yükleme süresi aşılırsa oyun devam eder. Arka arkaya otomatik tekrar yok. Zaman aşımı sonrası bu oturumda SDK bekletilir, yeniden açınca denenebilir. Gizlilik formu/video açıkken yükleme zaman aşımı uygulanmaz.
- Google ödül bildirimi gelmeden kapatma olayı ödül üretmez. Bir istek, bir makbuz; tekrar bildirim yok. Ödül kaydedilir. Gün sınırı yerel tarihtir; geçmiş güne geri alınan tarih ödül vermez. Cihaz saati ileri alınması ve yerel dosya manipülasyonu tam önlenmez; 45 sn ara uygulamayı kapatıp açınca sıfırlanır. Sunucu doğrulaması yok. Uygulamada gerçek para ödülü veya token nakde çevirme yok.
- Reklam izinleri: SDK başlamadan UMP consent durumu güncellenir, gerekiyorsa form açılır; v5.1.0 GDScript API'de canRequestAds yok, yalnızca güncel NOT_REQUIRED / OBTAINED durumunda istek yapılır; hata/bilinmeyen durumda reklam kapalı. Gizlilik seçenekleri SDK gerektiriyorsa gösterilir. UMP mesajları ve hedef kitle/yaş sınıflandırması, iOS ATT gereksinimi ve gizlilik beyanları yayımdan önce doğrulanmalı; bu belge uyumluluk garantisi değildir.

## Test ve yayın kimlikleri

| Platform | Google örnek uygulama kimliği | Ödüllü birim |
|---|---|---|
| Android | ca-app-pub-3940256099942544~3347511713 | ca-app-pub-3940256099942544/5224354917 |
| iOS | ca-app-pub-3940256099942544~1458002511 | ca-app-pub-3940256099942544/1712485313 |

Google'ın herkese açık test kimlikleridir; geliştiricinin gerçek hesabı veya ödeme bilgileri kullanılmaz; test reklamından gelir oluşmaz. Yalnızca mobil debug derlemede ve dört gerekli yerel SDK singleton'ı mevcut olduğunda kullanılabilir. Masaüstünde normalde kapalı. Geliştirici simülasyonu: `godot --path . -- --waffle-mock-ads`.

## Yerel SDK ve mobil yapı kurulumu

1. Godot 4.5+ (mevcut yerel test 4.7.2) ile aç. Eşleşen Godot dışa aktarım şablonlarını yükle.
2. `python tools/install_admob.py` çalıştır. İnternet erişimi olan ortamda Poing AdMob v5.1.0 yayın arşivini indirir, yayın API'sindeki SHA-256 değeriyle kontrol eder. Alternatif: resmi ZIP'i indirip `python tools/install_admob.py --archive /path/to/poing-godot-admob-v5.1.0.zip` çalıştır. Eklenti dosyaları mevcutsa üzerine yazmaz. Eklenti MIT lisanslıdır, lisansını koru.
3. Project Settings > Plugins bölümünde AdMob'u etkinleştir. Project Settings > Admob > General bölümünde Android ve iOS etkin olmalı; yukarıdaki demo App ID'leri kullan. Mediation ağları kapalı kalsın.
4. Project > Tools > AdMob Manager altında Android ve iOS için Download & Install; eklentinin uygun native sürümünü yükle. Android Build Template kur; Gradle aktif, min SDK 24, compile SDK >=35. Android SDK/JDK ve debug imza gerekli. iOS: macOS, Xcode >=15, iOS hedef >=15 ve geçerli imza.
5. Android Debug APK veya Xcode debug paketi oluştur; cihazda iki konumda test etiketi, tamamlanan video, erken kapatma, ağ kesintisi, günlük limit, kayıt ve gizlilik formu çalışmasını doğrula.
6. Üretim sürümü şu anda **reklam isteği yapmaz**. Mağaza öncesinde gerçek Android/iOS App ID ve ayrı birim kimlikleri, AdMob onaylı uygulamalar, gizlilik ve izin testleri, test cihazları, mağaza veri beyanları ayarlanır. Test kimlikleriyle yayın yapılmaz. Üretim yolunu açmak ayrı kod değişikliği ve onay gerektirir.

## Gelir analizi ve yayın sonrası ölçüm

Gelir garantisi yok. Ölçülecek göstergeler: günlük aktif kullanıcı, gönüllü video başlatma oranı, gösterim/aktif kullanıcı, tamamlanma oranı, reklam başına gelir/eCPM, D1/D7 tutma, reklam sonrası çıkış ve kullanıcı yorumları. Formül: yaklaşık brüt günlük reklam geliri = geçerli reklam gösterimleri / 1000 × gerçekleşen eCPM. Örneğin 1.000 DAU × 1 video/gün × varsayımsal 2 USD eCPM = 2 USD/gün; bu piyasa tahmini veya vaat değil, sadece senaryo. Gerçek değer ülke, platform, trafik ve reklama göre değişir. Zorunlu reklam eklemek yerine önce bu göstergeleri değerlendir; gelecekte mağaza içi satın alma yalnızca ayrı ürün sahibinin onayıyla.

## Kontroller ve açık işler

- SDK entegrasyonu Poing v5.1.0 kaynak API imzalarına göre yazıldı. Native ZIP bu çalışma ortamında GitHub release dosyasına erişim zaman aşımı, mobil SDK/SDK şablonları ve iOS Xcode eksikliği nedeniyle kurulamıyor. Kaynak kodu ve sabit sürüm yükleyicisi mevcut.
- SDK işlevlerinin gerçek cihazda çalıştığı iddia edilmez. Yeni testler adaptörün geri çağrı akışını modelleyerek iptal, çift callback, yükleme hatası, izin hatası, süre aşımı, ortak limit, kayıt, tarih geri alma ve oyun içi engeli sınar.
- Android/iOS cihaz gösterimi, UMP formu, ATT, gerçek AdMob kimlikleri, IAP, ücretli gelir ve store submission açık.
