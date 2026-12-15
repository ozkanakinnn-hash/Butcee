# GDD v2.0 / E — Son kalite, test reklamı ve mobil QA

15 Aralık 2026. A–D mekaniği ve ekonomisi korunur. v0.9.0-beta.1 bir **test adayıdır**; mağaza yayını ya da gerçek reklam geliri değildir. Eski v0.7 / v0.8 test paketleri, kayıtlar, varlıklar ve oyun tasarımı değişmez.

## Ses / görsel temas
- Mevcut kayıtlı mutfak foley'leri, özgün prosedürel müzik ve altı sentetik Türkçe ses profili korunur (42 profil repliği; profesyonel insan seslendirmesi iddiası yok). 39 OGG dosyasının tamamı ffprobe/ffmpeg ile çözümlendi (164,50 saniye toplam; 0 hata).
- Tüm ses kanalları tek `WaffleMix` bus'ında, -1,5 dB tepe sınırlayıcı üzerinden karışır. Üç bağımsız mutfak sesi, ayrı hazır/uyarı/ısırma/konuşma ve müzik; sessizlik, müzik, müşteri repliği birbirinden bağımsız. Replik kapatılırsa bekleyen segment de durur. Kırmızı sipariş uyarısı müşteriler değişse bile dört saniyelik ortak aralığa uyar.
- Reklam/izin ekranı veya uygulama arka plana geçtiğinde ses durur. Uygulama hem etkin hem odakta olmadan oynanış başlamaz; aktif gün oyuncu mutfağa dönene kadar duraklar. Gerçek hoparlör/cihaz FPS testi bu kaynak denetimlerinden ayrı. Godot ses bus'ından gerçek 21,27 saniyelik örnek alındı (tepe −3 dB, bu örnekte taşma yok). Kapanışta döngü ve tüm ses akışları açıkça durdurulur; görsel QA kapanışında mixer thread'inin çalışmasını tamamlaması için 350 ms gerçek süre tanınır.

## Reklam ve kayıt
- Önceden onaylanan ekonomi değişmedi: yalnız mağaza veya gün sonu, oyuncunun dokunmasıyla, +3 token, ortak günde 5 tamamlanan video, 45 s oturum içi ara; zorunlu video/banner/yayın reklamı yok.
- Google demo App ID ve rewarded unit ID'leri sabit; Android/iOS mobil debug dışında gerçek SDK isteği yok. Consent güncelleme hataları, yükleme/gösterim hataları ve arka planda yüklenen reklam fail-closed; gerçek gösterim bildirimi ve ödül bildirimi sonrası kapanış, bir makbuz verir.
- Yükleme/gösterime geçiş 30 s, form/gösterim/gizlilik ekranı 180 s **ön planda** bekleme üst sınırı. Arka planda timeout olmaz; dönüşte geri çağrı için en az 15 s tanınır. Hata sonrası SDK oturumda askıya alınabilir; oyun açılmaya devam eder, yeniden başlatınca denenebilir. Gecikmiş/çift geri çağrılar ödül üretemez.
- Tamamlanmış reklamın ödülü kaydedilemezse bellekte tutulur, yeni reklam kapanır, ön planda iki saniyelik tekrar kayıt denenir. Başarılı olunca kilit açılır. Yazma tamamen başarısız ve uygulama kapanırsa bellekteki değişikliği kurtarma garantisi yok. Sunucu veya gerçek para yok; yerel oyun saati/dosya kurcalama tam önlenmez.
- Şema 3 aynı: önceki valid yedek atomik geçici kopyadan değiştirilir; bozuk altın miktarı, stok, makbuz ve ödeme olayı geçerli yedekten dönüşe yol açar. Tarihsel alanların veri kaybetmeyen geçişi korunur.

## Derleme ve doğrulama
- `Android GDD2 Beta 1 Offline Debug`: v0.9.0-beta.1, versionCode 11, com.waffleustasi.game.offline.gdd2beta1; internet izni yok. Debug imzası geçici; ayrı paket eski uygulamaya müdahale etmez ve önceki ilerleme otomatik aktarılmaz. Aynı paketle yeni geçici imza oluşturulursa sonraki güncelleme kurulumunda ayrı imza/ID gerekir.
- `Android Debug`: ayrı com.waffleustasi.game.adstest.gdd2beta1, aynı versiyon, AdMob eklentisi/Gradle/INTERNET; Google test kimlikleri. SDK derlemesi ve telefondaki gerçek test reklamı birbirinden ayrı kabul kapılarıdır.
- iOS export preset: kısa sürüm 0.9.0/build 11, ortak kaynak, geçici bundle ID ve boş Apple Team ID. macOS/Xcode, gerçek takım ve debug imza/provision gereklidir. IPA üretildiği iddia edilmez.
- `tools/ci/android-gdd2-beta1.sh` resmi eşleşen Godot arşivini sabit SHA256 ile doğrular; offline APK'yi yapar, imza, ZIP alignment, sürüm, paket, ABI ve izinleri denetler. Native aday ayrı kopyada hazırlanır; gerçek demo AppID, INTERNET ve derlenmiş SDK/bridge DEX işaretleri aranır. Başarısız aday yayınlanmaz. Geçici test anahtarı kullanılır. İlk CI denemesi çevrimdışı APK imza/ABI/izin doğrulamasından geçti; native Gradle 8.11.1 varsayılan Java 25 ile başarısız oldu. Tekrar denemede Java 17 (veya 21) açıkça seçilir; başarılı native paket sadece doğrulama kaydıyla kabul edilir.
- Mevcut Waffle Visual QA workflow değiştirilmeden, yalnız açıkça `[waffle-gdd2-qa-apk]` işaretli commit ile bir defalık beta APK denemesi tetiklenir. APK ve doğrulama/başarısızlık kayıtları aynı QA artifact'inde; normal push yalnız kaynak/görsel kontrolü yapar. Root workflow, diğer klasörler ve depolara müdahale yoktur. Yerel ortamda Android SDK, tam JDK ve export template eksik; runner denemesi esastır.
- Yeni `tests/test_gdd2_release_quality.gd`: 58 başarılı kontrol; gerçek cihaz SDK callback'i yerine adaptör API'si sürülür, sahne/oyun/yerel kayıt/karışım ayarları gerçek Godot motorunda çalışır.

- İkinci CI denemesinde çevrimdışı APK tekrar doğrulandı; görsel QA kapanışında ObjectDB uyarısı çıkmadı. Java 17 ile native export tamamlandı fakat eski GMS RewardedAd sınıf yolunu arayan doğrulayıcı adayı reddetti. Poing 5.1.0 Next-Gen SDK kullanır. Doğrulayıcı artık gerçek DEX class_defs tablosunda Next-Gen RewardedAd, iki UMP ve dört Poing sınıfını, manifestte dört köprü kaydını arar; çevrimdışı APK negatif kontrolünde doğru şekilde başarısız oldu. Her iki native platform arşivi önceden sabit SHA256 ile kurulur. Yalnız açık `[waffle-gdd2-native-recheck]` işaretiyle, beş GDD kontrolü sonrasında APK-only yeniden deneme yapılır; önceki görsel kanıtla aynı oyun kaynakları.

## Telefon kabul listesi (henüz gerçekleştirilmedi)
1. Android beta offline APK ayrı kurulur; internet kapalıyken gün başlat, hamur–pişirme–meyve–sos–teslim–kasa–gün sonu, satın alma/ikinci gün ve yükleme.
2. 30/45/60 FPS, çentik ve farklı yatay ekran, parmak yakalama/iptal, eşzamanlı işlemler, pil ve ısı. 15–30 dakika gerçek cihaz testi.
3. Kadın/erkek/genç/yaşlı replikleri, kendi ses ayarları, kırmızı kart sesi, pişirme ve temas sesleri, hoparlörde çakışma/clipping, arka plan ve geri dönüş.
4. SDK'lı ayrı reklam testi APK/IPA mevcutsa Google test etiketi, izin formu/gizlilik, tamamla (+3), iptal (0), ağ kesintisi (0), beş günlük ödül limiti, yeniden girişte kayıt ve kesintisiz oyun. Gerçek reklam kimlikleri kullanılmaz.
5. iOS: macOS/Xcode ile imzalı debug, fiziksel iPhone aynı kontrol listesi ve izin/test reklamı. Gerçek cihaz performansı ve ATS/izinler doğrulanana kadar yayın yok.
6. Yayından önce geliştirici hesapları ve nihai paket kimliği, gizlilik/mağaza veri beyanları, hedef kitle/AdMob izinleri, gerçek reklam kimlikleri ve imzalı Android AAB/iOS arşivi ayrı onay ve doğrulamadır.

Google test kaynakları: https://developers.google.com/admob/android/rewarded ; https://developers.google.com/admob/ios/rewarded (15 Aralık 2026 kontrolü).
