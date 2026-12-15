# Waffle Ustası — Godot 4 prototipi

**0.10.0-beta.1 / 15 Aralık 2026 — Usta açısı ve yazısız tezgâh QA (test adayı, yayın değil).** Ayrıntılar: `docs/DONER-LAYOUT-QA.md`.

**0.9.0-beta.1 / 15 Aralık 2026 — GDD v2.0 E son kalite ve mobil QA (test adayı, yayın değil).** Tek tezgâhta waffle hazırla, müşteriye doğru tarifi teslim et, altın kazan ve yeni malzemelerle otomatik istasyonlar aç. Android/iOS ortak GDScript projesi; sunucu gerektirmez.

## Çalıştırma

1. Godot 4 editöründe bu klasördeki `project.godot` dosyasını içe aktar.
2. F6 yerine F5 ile ana sahneyi çalıştır. Ana Menüden **Tezgâh malzemeleri** (en fazla 8), geliştirmeler ve **Günü başlat**.
3. Hamur kasesine dokun veya kase içinde karıştır → kaseden makineye sürükle → makineye dokunup pişir → ideal durumda makineden servis tablasına sürükle.
4. Müşteri siparişindeki malzemeleri tablaya sürükle; meyveyi kesme tahtasına sürükle veya kap üzerinde üç kesme hareketi yap. Tabağı doğru müşteriye sürükleyerek teslim et. Yanlış tarif ödenmez. Dokunarak seçim/teslim alternatifi de var. Ödeme kasanın yanında birikir; kasaya dokunarak topla. Hızlı kasa geliştirmesi tahsilatı otomatikleştirir. Gün bitiminde kalan dürüst ödeme hesaba alınır.
5. Gün sonunda mağazada altın veya token seçerek gelişimi aç. Oyuncu isterse mağazada veya gün sonu ekranında video ile 3 token kazanabilir (ortak 5 ödül/takvim günü, oturumda 45 sn ara). Mobil debug video için AdMob eklentisi kurulmalıdır; varsayılan masaüstünde reklam kapalıdır.

## Dosya haritası

- `docs/Waffle-Ustasi-GDD-v1.0.md` ve PDF: önceki ayrıntılı tasarım şartnamesi, korunmuş orijinal dosyalar.
- `design/references/waffle-counter-approved.png`: ilk onaylı konsept; `design/references/waffle-counter-v07-approved.webp` yeni onaylı yerleşim taslağı. Özgün atlaslar korunur.
- `data/catalog.json`: 50 malzeme, 62 tarif (56 kalıcı + 6 sezonluk), 72 geliştirme, 12 istasyon, 28 normal müşteri profili; 5 başlangıç malzemesi, 8 aktif tezgâh yuvası; tüm katalog, 100 günlük veri eğrisi.
- `scripts/core/game_state.gd`: ekonomi, sipariş, stok, zaman, üretim, otomasyon.
- `scripts/core/save_store.gd`: şema 3 yerel kayıt, eski kayıt göçü, geçici dosya ve yedek.
- `scripts/core/engagement.gd`: giriş ödülleri, görevler, başarımlar, sezon ve kozmetik envanteri.
- `scripts/ui/sound_bank.gd`: gerçek kayıtlı foley, altı farklı sentetik Türkçe karakter ses bankası (42 replik), bağımsız sipariş uyarısı ve prosedürel müzik; `decor_layer.gd`, `decor_preview.gd`: kozmetik çizim ve önizleme.
- `scripts/platform/ads_adapter.gd`: tek istek, ödül geri çağrısı, hata ve bekleme süresi yöneticisi.
- `scripts/platform/admob_bridge.gd`: Poing AdMob v5.1.0 mobil SDK köprüsü, Google demo kimlikleri; v5.1.0 resmi editör ve yerel paket kurulumu doğrulandı; mobil cihaz doğrulaması bekliyor.
- `scripts/counter.gd`: mağaza, HUD ve gün sonu ekranları; TR/EN geçişi.
- `scripts/ui/playfield.gd`: duyarlı özgün grafik tezgâh, sürükle/bırak ve dokunma hareketleri, pişirme/servis efektleri.
- `scripts/ui/flight_motion.gd`: bağımsız tabla/teslim yolları ve varış sesleri. `assets/audio/foley/sync/`: zamanlamaya uygun kısa kayıt varyantları ve pişirme döngüsü.
- `scripts/ui/character_motion.gd` ve `scripts/ui/character_art.gd`: gerçek sipariş, yeme, bekleme/çıkış ve güvenlik durumlarına bağlı 48 özgün poz; altı normal görsel profil ve dört özel rol.
- `scripts/ui/kitchen_motion.gd` ve `scripts/ui/motion_art.gd`: ayrı ekipman/tabla animasyonları, fiziksel kapak, özgün gereç ve efekt atlasları.
- `scripts/ui/kitchen_art.gd`: yeni katmanlı 2:1 dükkân, ekipman, 8 ana malzeme ve waffle durum atlasları.
- `assets/art/`: üretilen dükkân arka planı, 16 hücreli ana atlas ve 3 yeni 25 hücreli atlas (malzeme/makine/karakter).
- `export_presets.cfg`: Android Offline Debug, Android Debug (yerel AdMob) ve iOS dışa aktarma reçeteleri.
- `tests/`: motor üzerinde yürütülen model ve ekran boyutu kontrolleri.

## Test

```sh
godot --headless --path . --editor --import --quit
godot --headless --path . --script tests/test_game.gd
godot --headless --path . --script tests/test_ui.gd
godot --headless --path . --script tests/test_playfield.gd
godot --headless --path . --script tests/test_phase3.gd
godot --headless --path . --script tests/test_progression.gd
godot --headless --path . --script tests/test_ads.gd
godot --headless --path . --script tests/test_phase5.gd
godot --headless --path . --script tests/test_quality.gd
godot --headless --path . --script tests/test_mobile.gd
godot --headless --path . --script tests/test_economy_mobile.gd
godot --headless --path . --script tests/test_phase7.gd
godot --headless --path . --script tests/test_phase8_art.gd
godot --headless --path . --script tests/test_phase8_motion.gd
godot --headless --path . --script tests/test_phase8_characters.gd
godot --headless --path . --script tests/test_phase8_polish.gd
python -m unittest discover -s tests -p test_android_preflight.py
# İsteğe bağlı: SDK yerel kurulumu varsa
godot --headless --path . --script tests/test_admob_package.gd
godot --headless --path . --quit-after 30
```

Not: Godot 4.7.2 ile geliştirici ortamında test edildi. Başka Godot 4 alt sürümlerinde yeniden test gerekir.

## Mobil yapı

**Derleme aşaması:** Waffle'a özel otomatik CI betiği ve yalnız proje altında duran etkinleştirilmemiş workflow taslağı hazır; [Android APK ve cihaz test planı](docs/PHASE-08-ANDROID-TEST.md). Yeni APK henüz oluşturulmadı.

**0.8 alpha.4 çevrimdışı test paketi için:** `python tools/build_android_alpha4.py` ön kontrolü ve tüm şartlar geçince `python tools/build_android_alpha4.py --build`. Yeni paket kimliği `com.waffleustasi.game.offline.v08`, önceki paket ve veriden ayrıdır. Bu ortamda SDK/JDK/export şablonu eksik; yeni APK henüz yok.

Android: Godot 4.7.2 ile eşleşen export templates, Android SDK/JDK ve debug imza yapılandırması gerekir. Çevrimdışı test APK'sı üretildi ve imzası doğrulandı. Bu APK gerçek reklam SDK'sı içermez; cihaz üzerinde kurulum/oynanış doğrulaması bekliyor. v0.7.0 çevrimdışı test paketinin kimliği `com.waffleustasi.game.offline.v07`: önceki geçici debug imzası erişilebilir olmadığından v0.6.0'ı silmeden yan yana kurulabilir; Android uygulama verileri ayrı tutulur.

```sh
mkdir -p build
godot --headless --path . --export-debug "Android Offline Debug" build/waffle-ustasi-offline-debug.apk
```

Yerel AdMob SDK'sı içeren ayrı Android Debug reçetesinin derlemesi Gradle Android eklentisi çözümleme hatası nedeniyle sonuçlanmadı. Sürüm AAB ve mağaza imzası ayrı işlemdir.

iOS: eşleşen export templates, macOS/Xcode, geçerli Apple Developer team ID ve imza/provision gerekir. Reçetedeki bundle identifier geçici öneridir; yayımdan önce doğrulanmalıdır. IPA oluşturulmadı.

## Durum

**v0.8.0-alpha.4 — grafik revizyonu 4. aşaması:** zamanlanmış ASMR temasları, üç mutfak ses kanalı, doğru/yanlış/kilitli hedef bildirimi, yakın hedef yardımı, bağımsız tabla/teslim uçuşları, katmanlı gölge ve sınırlı çizim önbellekleri. 98 yeni dahil 923 Godot kontrolü, 30 UI ve 6 ön kontrol birim testi başarılı; Android reçetesinin geçici PCK kaynak paketi de dışa aktarıldı ve motor üzerinde açıldı (APK değildir). Yeni ayrı çevrimdışı Android debug reçetesi ve `tools/build_android_alpha4.py` hazır; SDK, tam JDK ve şablon eksikliğinden yeni APK üretilmedi. Fiziksel FPS ve duyulan ses testleri bekliyor. Ayrıntı: [PHASE-08-POLISH.md](docs/PHASE-08-POLISH.md).

**v0.8.0-alpha.3 — grafik revizyonu 3. aşaması:** 48 ayrı özgün karakter/güvenlik pozu; iki yürüyüş adımı, sipariş, sabırsızlık, doğru ürünün teslimi ve tüketimi/taşınması, teşekkür ve çıkış. Hırsız/alarm, yardım, ödeme riski/zabıta görsel olayları gerçek model sonucuna bağlandı. 28 müşteri katalog profili korunurken 6 paylaşılan normal görsel profil kullanıldı. 123 yeni karakter kontrolü dahil toplam 825 sayımlı kontrol, 30 UI kontrolü ve ana sahne başlatma testi başarılı; gerçek cihaz ve yeni mobil paket bekliyor. Ayrıntı: [PHASE-08-CHARACTERS.md](docs/PHASE-08-CHARACTERS.md).

**v0.8.0-alpha.2 — grafik revizyonu 2. aşaması:** menteşeli makine kapağı, kepçeli hamur akışı, çırpıcı, dinamik buhar, bıçak ve dilimler, spatulayla çikolata/sos, kapanan kutu, ürün hareketleri ve doğru/yanlış sürükleme geri bildirimi. Oyun modeli ve ekonomi korunarak gerçek işlemlere bağlandı. 86 yeni hareket kontrolü dahil toplam 702 sayımlı kontrol, 30 UI kontrolü ve ana sahne açılışı başarılı; fiziksel cihaz ve yeni mobil paket bekliyor. Ayrıntı: [PHASE-08-MOTION.md](docs/PHASE-08-MOTION.md).

**v0.8.0-alpha.1 — yalnızca profesyonel grafik revizyonu 1. aşaması:** yeni özgün dükkân, ayrı tezgâh katmanı, çelik/seramik ekipman, sekiz temel malzeme kabı, üç waffle durumu ve açık paket kutusu. Önceki aktive edilmiş mekanikler, ekonomi ve kayıtlar korunur. 616 sayımlı kontrol ve UI testi başarılı. Bu ortamda gerçek GPU/ekran görüntüsü ve yeni mobil dışa aktarım yapılamadı; v0.7.0 mobil paket bilgileri aşağıda tarihsel olarak tutulur. Ayrıntı: [PHASE-08-ART.md](docs/PHASE-08-ART.md).

v0.7.0 tezgâh revizyonu: 8 aktif malzeme; yalnızca aktif menüye uygun yeni siparişler; fiziksel hazırlama alanları; ürünün gerçek içeriklerini taşıyan sürükleme/geri dönüş/teslim animasyonları; kasa tahsilatı; Ana Menü; altı farklı sentetik Türkçe ses profili ve ayrı kırmızı sipariş uyarısı. Mevcut altın/token, otomasyon, alarm ve zabıta, iOS reçetesi ve yayın altyapısı korunur. 572 otomatik kontrol başarılı, ekran boyutu testlerinde hata yok. Çevrimdışı Android debug APK'sı oluşturuldu; fiziksel cihaz, yerel reklam, iOS ve mağaza yayını bekliyor.

Malzeme sayfaları kaldırıldı. Gün başlamadan Tezgâh menüsünde en fazla sekiz açık malzeme seç. En az bir geçerli waffle tarifi bulunması gerekir. Önceki sürümden açık gün kaydı varsa eski siparişin malzemeleri seçili müşteriye göre geçici olarak görünür; yeni günlerde sabit menü kullanılır. Alarm 15 G, zabıta 10 G (geliştirmelerle 8/6 G); uygun olay olmadan ücret kesilmez.

Ayrıntılar: [PHASE-07.md](docs/PHASE-07.md). Önceki aşama: [PHASE-06.md](docs/PHASE-06.md).

**GDD v2.0 / B — fiziksel mutfak:** [GDD2-STAGE-02.md](docs/GDD2-STAGE-02.md). Çiğ meyve → dilim → kap, parmak izli sos ve fiziksel paketleme. Gerçek Godot sahne kaydı için Waffle Visual QA iş akışı kullanılır. Android/iOS fiziksel cihaz doğrulaması ve sonraki GDD aşamaları ayrı değerlendirilir.

**GDD v2.0 / C — servis ve müşteri:** [GDD2-STAGE-03.md](docs/GDD2-STAGE-03.md). Birleşik sipariş, iki adımlı teslim, tek ödeme, indirimli servis ve davranış temelli güvenlik olayları. Gerçek motor kaydı Waffle Visual QA ile alınır.

## Reklam test kurulumu

[PHASE-04.md](docs/PHASE-04.md) içindeki kurulum ve güvenlik listesini izle.
Masaüstü geliştirici simülasyonu: `godot --path . -- --waffle-mock-ads` (gerçek reklam değildir).
Mobil (ayrı geliştirme kopyasında): `python tools/install_admob.py --native --enable` ile sabitlenmiş AdMob v5.1.0 ve Godot 4.7.2 platform paketlerini SHA-256 doğrulamasıyla yükle; gerekli platform SDK/şablonlarını kurup **debug** APK/IPA oluştur. Bu sürümde canlı reklamlar kapalıdır. Başlangıç veya oyun içi reklam, banner ya da zorunlu reklam yoktur.

- v0.5.1 kalite paketi: [PHASE-05-QUALITY.md](docs/PHASE-05-QUALITY.md).

- v0.5.2: [Görsel sipariş baloncukları ve isteğe bağlı müşteri sesleri](docs/PHASE-05-ORDER-BUBBLES.md).

**GDD v2.0 / D — dükkân ilerlemesi:** [GDD2-STAGE-04.md](docs/GDD2-STAGE-04.md). Günlük gelir/gider ve kapanış defteri, atomik sekiz yuvalı malzeme değişimi, görünür makine kademeleri, seçili yan ürün otomasyonu, güvenli otomatik tabla ve geri yükleme. Godot gerçek ekran doğrulaması ayrı; yeni APK ve gerçek Android/iOS cihaz testi E aşamasındadır.

**GDD v2.0 / E — son kalite ve mobil QA:** [GDD2-STAGE-05.md](docs/GDD2-STAGE-05.md). Bağımsız ses kanallarında tepe sınırlayıcı, reklam/izin zaman aşımı, arka plan dönüş güvenliği, ödül kayıt tekrar denemesi, atomik yedek, 58 yeni otomatik kontrol. Beta offline ve demo SDK test reçeteleri ayrı; APK yalnız imza/manifest/ABI doğrulama kaydıyla başarılı sayılır. iOS ve fiziksel cihaz testleri, gerçek reklam ve mağaza yayını bekler.
