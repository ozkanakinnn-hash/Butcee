# Profesyonel görsel revizyon — 4. aşama: oynanış, ses ve performans

Kaynak revizyonu: **v0.8.0-alpha.4** (15 Aralık 2026). Önceki üç revizyondaki özgün grafikler, müşteri karakterleri, tarifler, para/token, reklam, kasa, güvenlik, kayıt ve otomasyon kuralları korunur. Bu aşamada geri bildirimler görsel işlemlere bağlanmıştır; teslim ve üretim işlemleri GameState tarafından anında ve yalnızca bir kez gerçekleştirilir.

## 1. ASMR ve görsel ses zamanlaması

Orijinal projede bulunan CC0 kayıtlı foley kaynakları korunarak `assets/audio/foley/sync/` altında yeni kısa mono Ogg Vorbis varyantları çıkarıldı: karıştırma 0,54 sn, hamur akışı 0,43 sn, kesme 0,24 sn, ısırma 0,62 sn. Pişirme kaydından 0,24 sn başlangıç/son örtüşmesiyle 3,26 sn döngü üretildi. Çıkış/başlangıç zarfları yumuşatıldı. Beş eski asıl kayıt silinmedi. Yeni kapak, spatula, kutu, seramik/teslim, temizleme ve malzeme temasları kısa özgün prosedürel sentezlerdir; bunlar yeni gerçek mutfak kayıtları değildir.

`scripts/ui/kitchen_motion.gd` ve `scripts/ui/flight_motion.gd` ses temaslarını gerçek animasyon ilerlemesinden çıkarır. Her temas kanalı bir kez çalışır; geçersiz/iptal edilen eylemin gecikmiş sesi çalışmaz. Büyük kare adımları ve eşzamanlı otomasyon aynı sesin üst üste binmesini sınırlamak için bir karede yinelenen temasları birleştirir.

| Eylem | Görüntüyle eşleşen temas |
| --- | --- |
| Karıştırma | Çırpıcı hareketinin %6'sı |
| Hamur | Akışın başladığı %27 |
| Kesme | Bıçağın indiği %36 |
| Malzeme / sürme | Düşme %31 / yayma %16 |
| Kutu | Kapağın kapanmaya yaklaştığı %72 |
| Kapak | Açıklığın %15/%85 temas eşiği |
| Tabaklama / servis | Ürünün varış anı |
| Isırma / teşekkür | Ürün müşteriye ulaştıktan sonra / tüketimden sonra |
| Pişirme | Hamur dökme bittikten ve kapak kapanmaya başladıktan sonra; hazır olduğunda durur |

Ses bankası üç sınırlı mutfak kanalı, bağımsız hazır/uyarı/ısırma ve konuşma kanalları kullanır. Konuşma veya kritik sipariş uyarısında müziğin seviyesi kısa süreli düşer, sonra geri gelir. Ses/müzik/replik tercihlerine ve duraklatmaya uyulur. Kırmızı sipariş uyarısı repliklerden bağımsız kalır. Fiziksel telefondaki ses algısı, hoparlör kalitesi ve duyulan karışım henüz doğrulanmadı.

## 2. Dokunma ve ürün hareketi

- Kesin tarif, stok, hazır makine, boş tabla, paket gereksinimi, sipariş süresi ve mevcut ödeme olayı okunur; yeşil doğru hedef, turuncu hatalı tarif, kırmızı geçersiz hedef. Köşe işaretleri sipariş resmini örtmez.
- Parmağın görsel takibi yumuşatılır, gecikme 28 mantıksal piksel ile sınırlandırılır. Asıl işlem konumu doğrudan parmak konumudur. Boş bir alanda geçerli hedefe 19 mantıksal piksel yaklaşınca, yalnızca tek net geçerli hedef varsa bırakmaya yardım edilir. Başka bir sipariş/hit alanı içindeki açık işlem hiçbir zaman farklı hedefe yönlendirilmez. Uzak veya belirsiz işlem hâlâ iptal/geri dönüş olur.
- Her tabla için ayrı hareket, teslimler için ayrı anlık görünüm: sekiz etkin uçuş sınırı. Bir tablanın iptali diğer teslimi yok etmez. Ürün kavisli hareket eder, gölge ve ölçek değişimi yükseklik hissi verir. Görsel yollar model işlemlerini değiştirmez.

## 3. Katmanlı görüntü ve kaynak sınırları

Tezgâh ve müşteri dokunma bölgeleri sabit kalır. Yüksek kalitede yalnız pencere manzarasına çok küçük yatay paralaks uygulanır; makine, müşteri, sipariş ve kasa hedefleri kaymaz. Gölge katmanı 1/2/3 seviyesinde; 2 yeniden kullanılan gölge geometrisi, 160 stil ve 64 malzeme sıralaması önbelleği sınırı. Kırmızı kenar rengi 8 adımla nicemlenmiştir. Pasif çizim tavanı düşük/orta/yüksekte 20/30/60 Hz; dokunurken anlık çizim istenir. Bunlar yapısal optimizasyon ve sınırlandırmadır; gerçek cihaz FPS veya pil ölçümü yapılmış değildir.

## 4. Android derleme hazırlığı — tamamlanan ve engellenen işler

Yeni **Android Alpha 4 Offline Debug** reçetesi ayrı paket kimliğine sahiptir: `com.waffleustasi.game.offline.v08`, sürüm 0.8.0-alpha.4, kod 10. Eski v0.7 APK'ları, önceki reçeteler ve gerçek reklam uygulama kimliği değiştirilmedi. Bu reçete internet izni ve AdMob yerel SDK içermeyen çevrimdışı test içindir. Ayrı paket kimliği önceki sürümü silmeden yan yana kurabilmek için seçildi; kayıt verileri ayrı tutulacaktır. Yeni kaynak sürümü gerçek SDK'lı Android/iOS sürümü olarak ilan edilmez.

`tools/build_android_alpha4.py`:
- Varsayılan çalıştırmada yalnız hazırlık kontrolü; Godot 4.7.2, birebir Android debug şablonu, tam JDK (java/javac/keytool), platform-tools, platform ve build-tools, apksigner ve zipalign.
- Açık `--build` parametresiyle içe aktarım ve yeni ayrı APK derleme; var olan APK üzerine yazılmaz. ZIP bütünlüğü, iki ABI, varlıklar, Android imzası ve hizalama doğrulaması geçmeden başarılı APK olarak raporlanmaz.
- Bu ortamda Godot 4.7.2 ve Java 21 çalışma zamanı bulundu; javac ile tam JDK, Android SDK ve birebir Godot export templates mevcut değil. Resmî GitHub Godot release ve Google Android SDK bağlantıları ağ zaman aşımına uğradı. Ön kontrol çıkış kodu 2 (başarısız); yeni APK oluşturulmadı. Tam SDK/JDK kurulumu ve fiziksel cihaz doğrulaması bekliyor. Eski paket değiştirilmedi.

Kurulum (Windows/Linux/macOS):
1. Godot 4.7.2 ile eşleşen Export Templates paketini editörden **Manage Export Templates** ile kur.
2. Tam OpenJDK 17 (önerilen) ve Android Studio/SDK kur. Godot'un [resmî Android dışa aktarma belgesinde](https://docs.godotengine.org/en/stable/tutorials/export/exporting_for_android.html) belirtilen SDK paketleri, platform-tools, build-tools, platform, command-line tools ve gerekiyorsa CMake/NDK kurulmalı.
3. Godot Editor Settings → Export → Android: Java SDK Path ve Android SDK Path alanlarını gerçek dizinlere ayarla. Ön kontrol keşif için `--sdk`, `--java-home`, `--templates` alabilir; bunlar editörün global ayarlarını değiştirmez.
4. Proje kökünde:
   ```sh
   python tools/build_android_alpha4.py
   python tools/build_android_alpha4.py --build
   ```
5. Başarılı çıktıdan sonra gerçek telefonda yükleme, dokunma, ses, FPS, kayıt, reklam dışı oynanış ve yan yana kurulum test edilmelidir. Üretim mağaza imzası veya canlı reklam kimliği kullanılmaz.

## 5. Doğrulama

Tüm regresyon paketi: **923 sayımlı Godot kontrolü (825 önceki + 98 yeni), 30 UI kontrolü, 6 Python derleme aracı birim testi**, kaynak içe aktarımı ve ana sahne başlatma geçti. 0 hata. Yeni Android Alpha 4 reçetesinden geçici 22 MB PCK kaynak paketi dışa aktarıldı (çıkış 0) ve Godot headless --main-pack ile başlatıldı (çıkış 0, hata yok); PCK tek başına kurulur Android APK değildir ve depoya yüklenmedi. 98 yeni sayımlı Godot kontrolü geçti: 30/60/120 FPS adımlarında temas, ses kanalı ve kaynak süreleri, hatalı/tekrarlı işlem, iki tabla/teslim paralelliği, hedef desteği, para ve stok değişmezliği, 3 ekran oranı × 3 kalite ayarı. Altı Python birim testi de derleme ön kontrolünün eksik koşulları ve APK dosya yapısı doğrulamasını kapsadı; sentetik ZIP sabitleri gerçek APK değildir. Fiziksel ses oynatma ve GPU piksel testi yerine headless motor kontrolleridir.
