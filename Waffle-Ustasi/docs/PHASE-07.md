# Waffle Ustası — v0.7.0: onaylı tezgâh ve oynanış revizyonu

Tarih: 15 Aralık 2026. Önceki kaynak sürümü v0.6.0.
Onaylı özgün referans: design/references/waffle-counter-v07-approved.webp.
Mevcut özgün Waffle Ustası arka plan ve sprite atlasları kullanılmıştır; başka bir oyunun varlıkları/kodu/arayüzü kopyalanmamıştır.

## Uygulanan kapsam
- Oyuncu perspektifi, üç kollu yerleşim: sol hamur/iki makine ve kesim alanı, orta 2x4 malzeme yuvası/servis tablaları, sağ içecek/dondurma/paketleme (açıldığında), kasa, alarm/zabıta. Aktif oyunda ana menü üst köşede; menüye geçiş oyunu durdurup kaydeder. Gün öncesi ana menüden tezgâh seçimi, geliştirme, görev/ödül, dekor, ayarlar ve gün başlatma.
- 50 katalog malzemesi kalır; aynı anda sekiz aktif malzeme, ilk gün beş temel malzeme. Yeni siparişler aktif, açık malzemelerle ve açılmış istasyonlarla sınırlıdır. Önerilen set ilerlemeyle dolabilir; oyuncu altın/token ile açtığı malzemeleri gün başlamadan değiştirebilir. En az bir uygun waffle tarifi gerekli. Eski aktif gün kaydında önceki siparişleri kaybetmemek için geçici müşteri odaklı uyumluluk; yeni günlerde sabit set.
- Gerçek ürün içeriği taşınır, yanlış bırakma eski konuma döner; hamur karıştırma/kepçe, kapak geçişi, buhar, pişme göstergesi, porsiyon/çikolata, kesme alanına sürükleme, teslim/yumuşak hareket, ödeme ve kasa. Yeni uygulama mevcut atlasları ve kodla çizilen şekil/geçişleri kullanır; ayrı el, ağız, gerçek profesyonel karakter rig'i ya da her malzemenin foto-gerçekçi animasyon sprite'ı yoktur.
- Satış ve bahşiş kasa üstü tahsilata yazılır; kasa tıklaması bir defa aktarır. Hızlı kasa geliştirmesi otomatik tahsilat sağlar. Gün sonunda tahsil edilmemiş dürüst gelir otomatik hesaba alınır (oyuncunun kazancını kaybetmemesi için). Hırsız önce kasa üstündeki parayı, gerekirse mevcut altını hedefler; koruma ve ücretli çağrılar korunur. Güvenlik olayları ve ödül reklamları önceden belirlenmiş kapsamda kalır.
- Altı farklı Türkçe sentez profili: genç, yetişkin, yaşlı erkek/kadın. Her biri 7 özgün cümle (42 toplam), farklı eSpeak NG ses varyantları, konuşma hızı ve perde; ses bankaları çevrimdışı. Bunlar insan seslendirmesi değildir. Dosya üretimi tools/generate_personas.py, klip zamanları data/voice_personas.json. Mevcut özel olay sesleri korunur. Replikler kullanıcı ayarı ile kapanır.
- Kırmızı sabır eşiği %25, yanıp sönen sipariş çerçevesi, ilk uyarı ve en fazla dört saniyede bir ortak kısa bip. Müşteri sesleri kapalıyken de SFX açıksa uyarı duyulur; acil sipariş kalmadığında tekrar durur.

## Doğrulama
Godot 4.7.2 ile: 20 AdMob paket + 28 reklam + 102 ekonomi + 67 oyun + 25 mobil + 50 aşama 3 + 60 aşama 5 + 37 aşama 7 + 32 tezgâh + 103 ilerleme + 48 kalite = 572 otomatik kontrol başarılı; UI testleri üç ekran oranında hatasız (mobil kontroller ek beş ekran boyutunda). Ana sahne açılış duman testi başarılı. Masaüstü OpenGL yazılım renderer ile 1920x1080 gerçek Godot görseli elde edildi; fiziksel Android veya iOS ekranı değildir. Ayrı önizleme betiğinin kapanışında ObjectDB uyarısı not edildi; normal headless açılış testi hata vermedi.
100 günlük otomatik oyuncu: 1112 sipariş, 62756 altın satış, 20. günde 15 yükseltme, son gün 68/72 yükseltme, 1533 altın. İnsan oynanış testi değildir; önceki 71/72 ölçümünden daha yavaş ekonomi, son yükseltme fiyatlarının gerçek oyuncu verisiyle dengelenmesi gerekir.

## Derleme
- Waffle-Ustasi-v0.7.0-Test.apk; 68.902.257 bayt, SHA256 c781ab8ad08d51fb97dba04c8bfc3fbb4956afab5fb31093442ff5951fe40591.
- Android 7+ (minSDK 24), targetSDK 36, arm64-v8a/armeabi-v7a, versionName 0.7.0, versionCode 9. APK debug imzasının v2/v3 şemaları ve ZIP bütünlüğü kontrol edildi.
- Önceki ortamın geçici debug anahtarı yok; ayrı paket com.waffleustasi.game.offline.v07 önceki test kurulumu ile yan yana bulunur. Kayıt dosyası biçimi eski kayıtları okuyabilir ancak Android ayrı uygulama kimliklerinin özel verilerini otomatik paylaşmaz.
- Çevrimdışı test dosyası, INTERNET izni/yerel AdMob yok; canlı reklam ve cihaz testi yapılmadı. iOS IPA macOS/Xcode gerektirir ve oluşturulmadı. Sürüm AAB/mağaza imzası bulunmaz. APK ayrı teslim edilir, Git kaynağına ikili uygulama eklenmez.

## Referans oyun incelemesinden kalan özgünleştirme işleri
Genel döngü: kendi istasyonunu fiziksel hareketlerle işlet, sipariş/ödemeyi tamamla, kazançla manuel işleri azalt. Kaynak: yayımlanan Döner Efsanesi/Shawarma Legend mağaza tanıtımı ve oynanış rehberleri. Kare kare animasyon analizi veya doğrudan oyun içi test yapılmadı. Görsel, ses, karakter, marka, özel senaryo ve arayüz birebir kopyalanmayacak.

Öncelik 1 — gerçek telefonlarda dokunma tepkisi, hatalı bırakma, uzun oyun oturumu; özgün daha yüksek kaliteli ayrı meyve dilimi, çikolata, kepçe ve pişme evresi sprite'ları; doğal seslendirme ve dudak/kol/yüz hareketleri.
Öncelik 2 — hazırlık, stok ikmali, kapak kapama, servis ve kasa hareketlerinin kademeli maliyet/iş yükü dengesi; müşteri tepkileri ve parayı fiziksel toplama; ilerleme eğrisinin ve 8 slotun oyuncu verisine göre dengelenmesi; ilk gün etkileşimli kısa öğretici; yan ürünlerde ek sipariş yönetimi (içecek/dondurma aynı müşterinin ana ürününe eklenebilir). Mevcut tek ürün sipariş modeli henüz birleşik çok ürünlü sepeti desteklemez.
Öncelik 3 — istasyon geliştirmelerinin dükkân içinde görsel dönüşümü ve güvenlik tepkileri, dekor/tezgâh alanı genişlemesi, çeşitli müşteri bekleme/ayrılma biçimleri, otomasyon durumu/doluluk geri bildirimi. Mevcut gün sonu/dekor/otomasyon işlevleri korunmuştur.
Yayın — AdMob test reklamı gerçek SDK'lı Android derleme + kullanıcı testi, izin ve gizlilik, iOS derleme/test, mağaza imzaları ve yayın.

Kaynaklar:
- https://store.steampowered.com/app/3036080/Shawarma_Legend/
- https://note.com/tsumoron/n/nd46ec012c443?hl=en
- https://www.speedrun.com/Shawarma_Legend/runs/mr0or3gm
