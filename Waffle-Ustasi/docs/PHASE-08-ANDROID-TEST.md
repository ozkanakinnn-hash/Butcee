# v0.8.0-alpha.4 — Android APK doğrulama ve cihaz test aşaması

## Kaynak ve aşama başlangıcı

Önceki doğrulanmış GitHub revizyonu: d65fb2f602bf33fa39edf08cc9e3dcb6edb0b5b7. Bu aşamada oyun dengesi, tarifler, müşteri grafikleri, reklam kimlikleri, ekonomi, iOS veya önceki APK değiştirilmedi. Amaç, yeni kaynak sürümünden ayrı offline Android debug APK üretmek ve test etmek.

**Yerel derleme durumu:** ortamda Godot 4.7.2 ve Java 21 çalıştırma ortamı var. Tam JDK (javac), Android SDK ve eşleşen Android debug export template yok. Ön kontrol başarısız (çıkış 2). Önceki APK'lar korunur. PCK kaynak paketi önceden motor üzerinde açıldı ancak bu APK/tam cihaz doğrulaması değildir.

## Ayrı derleme yolu

- tools/ci/android-alpha4.sh: yalnız Waffle Ustası kaynaklarını alıp Godot 4.7.2'nin resmî Linux x86_64 motor ve export-template arşivlerini indirir, resmi release SHA-256 değerleriyle doğrular, sadece gerekli Android debug şablonunu izole dizine çıkarır. JDK ve Android SDK ön koşullarını kontrol eder. Kişisel veya yayın anahtarı kullanmadan geçici debug anahtarı oluşturur. Seçili Godot testlerini, Python ön kontrollerini, APK export ve apksigner/zipalign/ZIP/yapı kontrollerini çalıştırır. APK'nın adı, sürüm kodu, iki ABI ve offline izinleri gerçek paketten okunur; doğrulanmamış çıktıyı teslim edilmiş saymaz.
- tools/ci/waffle-ustasi-android.yml: **iş akışı taslağıdır**. Bu konumda GitHub Actions tarafından çalıştırılmaz. Sahip onayı ile yalnızca .github/workflows/waffle-ustasi-android.yml olarak eklenebilir. Mevcut Ramazan Rehberi derleme, iOS veya başka workflow dosyaları değiştirilmez. Taslak workflow_dispatch ve yalnız yeni workflow dosyasına/aktif geliştirme dalına yapılan push ile çalışır; tüm Waffle düzenlemelerinde otomatik yeni APK üretmez. 20 dakika sınır, yalnız Waffle-Ustasi sparse checkout, salt okunur depo erişimi, GitHub'ın resmî actions adımlarına sabit commit pinleri, 7 gün artifact saklama. Canlı reklam ve üretim imzası yok.
- GitHub Actions'ı kullanma seçeneğinde Butcee'nin mevcut görünürlüğü public olduğundan artifact erişimi de herkese açık olabilir; repo görünürlüğü değiştirilmez. Başka proje workflow'ları kendi tetikleyicileri dolayısıyla bir push sırasında çalışabilir; dosyaları veya ayarları değiştirilmez.
- Godot release kaynakları: https://github.com/godotengine/godot-builds/releases/tag/4.7.2-stable . Arşiv SHA-256 değerleri resmî release asset bilgilerinden alındı ve script'e sabitlendi. Script henüz uygun runner'da çalışmadıkça APK var denmez.

## Doğrulanan hazırlık

- Bash sözdizimi, sabitlenmiş SHA-256 biçimleri, YAML iş akışının dal/yol kapsamı, salt okunur izinler ve çalışma klasörü doğrulandı.
- JDK/SDK olmadığında CI betiği 2 koduyla güvenli biçimde durdu; yeni APK oluşturmadı. Altı Python ön testinin tamamı geçti.
- Godot izole editor_settings-4.7.tres dosyasındaki Java, Android SDK ve debug keystore yol alanlarını başarıyla içe aktardı; global editör ayarları değiştirilmedi.
- Resmî arşivlerin gerçek indirilmesi, Android derlemesi, CI artefaktı ve cihaz testi henüz yapılmadı. İş akışı taslağı sadece Waffle-Ustasi altında kaldığı sürece GitHub Actions onu çalıştırmaz.

## Fiziksel Android cihaz test planı

İlk doğrulanmış APK alındığında kullanıcının gerçek cihazında:
1. Paket: **com.waffleustasi.game.offline.v08**, v0.8.0-alpha.4, kod 10, debug imzası. Önceki offline v07 ile yan yana kurulabilir (kayıtlar ayrı). Geçici debug anahtarı her yeni CI çalıştırmasında yeniden üretilir; aynı kimlikte başka bir v08 debug paketi yüklüyse imza farklı olabilir, kurulumdan önce kullanıcıya bildirilir, kendi kendine kaldırılmaz.
2. Açılış, ana menü, TR/EN, müşteri ses aç/kapat, ses/müzik seviyeleri.
3. Hamur karıştır/dök/kapağı kapat/hazır waffle/yanmış waffle; meyve kesimi; doğru/yanlış/yakın hedef sürükleme; iki tabla; paket ve teslim.
4. Kırmızı sipariş uyarısı, ayrı müşteri ses profilleri, ısırma, teslim, alarm ve zabıta; ücret ve hırsız/ödememe sonucunun görselle uyumu.
5. Tezgâhın farklı yatay oranlarda sığması; grafik düşük/orta/yüksek; dakikalık gerçek cihaz FPS, pil ve ısınma gözlemi; hızlı sürükleme ve oyun duraklatma/arka plan.
6. Günü bitir, altın/token ve otomasyon; yeniden başlatıp yerel kayıt yükle. Offline reklam simülasyonu ile gerçek AdMob ayrımı; reklamlı paket bu aşamada üretilmez.

Geçme ölçütü: çökmeme, dokunma işlemlerinin çift ödeme/çift harcama yapmaması, okunur sipariş, duyulan sesin görüntüyle uyumu, doğru kayıt. Gözlem kaydı olmadan gerçek cihaz testi tamamlanmış sayılmaz.
