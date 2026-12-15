# Waffle Ustası — Aşama 6 / v0.6.0
Tarih: 15 Aralık 2026. Temel: v0.5.2.

## Uygulanan işler
- Mobil: çoklu dokunma kimlikleri, emüle edilen çift fare olaylarının önlenmesi, ekran dışı bırakma, ekran boyutu değişimi ve odak kaybında güvenli hareket iptali; sürükleme geri bildirimi ve kesme/karıştırmada küçük hareket filtresi.
- Görsel: kompakt ekran düzeni ve güvenli kenarlar; düşük/orta/yüksek çizim ayarlarında boşta çizim sıklığını azaltma, düşük ayarda gereksiz hareketi azaltma; onaylı tezgâh/atlaslar korunmuştur. Uygulama ve adaptif başlatıcı simgesi mevcut özgün waffle atlasından üretilmiştir.
- Performans: 50 ms sabit simülasyon adımı, aşırı kare gecikmesinin sınırlandırılması, duraklatma/arka plan/reklam sırasında zamanın durdurulması; veri arama indeksleri, tema/simge önbelleği, ayar kaydetme birleştirmesi.
- Ses: bağımsız sessize alma, son kullanılan en fazla beş müşteri sesi bellekte, uygulamanın arka plana geçişinde ses yönetimi. Müşteri sesleri isteğe bağlı; görsel sipariş baloncukları korunmuştur.
- Kayıt: geçersiz aktif oturum verisi ve takvim tarihleri doğrulanır, bozuk kayıt halinde önceki yedek denenir.
- Reklam: yalnız geçerli gösterimde ödül, tekrar/eskimiş geri çağrıların engellenmesi, oyun saati korunması. Canlı reklam kimliği girilmedi. Zorunlu reklam veya banner eklenmedi; mevcut gönüllü reklam ödülü/kota korunur.
- Oynanış: altın, token, geniş tezgâh, ilerlemeli otomasyon, alarm ve zabıta korunur. Ödeme ile ilgili yanıltıcı bildirim düzeltilir.
- Platform: Android çevrimdışı debug reçetesi ve simgeler; AdMob Debug ve iOS reçeteleri korunup sürüm numaraları güncellenir. ETC2/ASTC içe aktarma etkinleştirilir.

## Otomatik doğrulama
Godot 4.7.2 headless. Fiziksel cihaz testi değildir.
- Oyun (67), tezgâh (31), aşama 3 (49), ilerleme (103), reklam (28), aşama 5 (60), kalite (48), yerel reklam paketi (20), yeni mobil (25), yeni ekonomi (102): toplam 533 kontrol başarılı.
- UI: üç ekran oranında hata yok.
- 100 günlük senaryo simülasyonu: 1112 doğru servis, 71252 altın satış, 20. günde 16 geliştirme, 100. günde 71/72 geliştirme, kalan 3807 altın ve 0 token. Bu otomatik oyuncu davranışıdır; insan test grubu veya gerçek gelir ölçümü değildir.
- Test kodları tests/ altında; çalıştırma README'de.

## Android test dosyası
- Waffle-Ustasi-v0.6.0-Test.apk (ayrı teslimat; Git içine eklenmedi).
- 68.392.926 bayt; SHA-256: 37720c7108912881fda43ebe4150551b91065ec19f75114ccb7de14f56e84a6f.
- Android Offline Debug; com.waffleustasi.game.offline; versionName 0.6.0, versionCode 8; minSDK 24, targetSDK 36; arm64-v8a ve armeabi-v7a.
- ZIP bütünlüğü, debug imzası v2/v3, paket manifesti ve içerik doğrulandı. İnternet izni ve yerel AdMob SDK'sı yok. Satışa/yayına yönelik imzalı AAB değildir.
- Godot resmi dışa aktarma şablonları, Google Android SDK ve Gradle doğrulanmış paketlerden kuruldu; SDK/JDK ayarları geliştirici ortamında yereldir.
- Yerel AdMob debug derlemesi ayrı kopyada denendi; Gradle, com.android.application 8.6.1 eklentisini depolarından çözümleyemedi. Yerel AdMob APK üretilmedi ve gerçek reklam gösterimi doğrulanmadı.
- Tekrar üretim: README'deki komut. Yerel SDK test derlemesi için ayrı kopyada `python tools/install_admob.py --native --enable`, sonra Godot Android Gradle build template kurulumu ve Android Debug reçetesi kullanılır. Canlı kimlikler yayın öncesi ayrı doğrulama gerektirir.

## Kalan yayın öncesi işler
- Fiziksel Android cihazda kurulum, hareketler, ses, FPS/bellek/pil, farklı ekranlar ve arka plan-kayıt davranışı.
- Google Maven erişimi olan derleme ortamında yerel AdMob debug APK ve test reklam gösterimleri; yayın öncesi gerçek AdMob ayarları ve gizlilik/izin doğrulaması.
- macOS/Xcode ve Apple imzalama ile iOS derlemesi, fiziksel cihaz testi (IPA yok).
- Mağaza imzaları/AAB, gerçek cihaz testi ve yayın işlemleri. Bu aşama mobil yayın onayı değildir.

Resmi kurulum başvuruları:
- https://docs.godotengine.org/en/stable/tutorials/export/exporting_for_android.html
- https://docs.godotengine.org/en/stable/tutorials/export/exporting_for_ios.html
- https://developers.google.com/admob/android/test-ads
