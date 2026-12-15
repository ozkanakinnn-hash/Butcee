# Waffle Ustası — Godot 4 prototipi

**0.6.0 / 15 Aralık 2026.** Tek tezgâhta waffle hazırla, müşteriye doğru tarifi teslim et, altın kazan ve yeni malzemelerle otomatik istasyonlar aç. Android/iOS ortak GDScript projesi; sunucu gerektirmez.

## Çalıştırma

1. Godot 4 editöründe bu klasördeki `project.godot` dosyasını içe aktar.
2. F6 yerine F5 ile ana sahneyi çalıştır. Geliştirme mağazasından **Günü başlat**.
3. Hamur kasesine dokun veya kase içinde karıştır → kaseden makineye sürükle → makineye dokunup pişir → ideal durumda makineden servis tablasına sürükle.
4. Müşteri siparişindeki malzemeleri tablaya sürükle; meyve ikmali için üç kesme hareketi yap. Tabağı doğru müşteriye sürükleyerek teslim et. Yanlış tarif ödenmez. Dokunarak seçim/teslim alternatifi de var.
5. Gün sonunda mağazada altın veya token seçerek gelişimi aç. Oyuncu isterse mağazada veya gün sonu ekranında video ile 3 token kazanabilir (ortak 5 ödül/takvim günü, oturumda 45 sn ara). Mobil debug video için AdMob eklentisi kurulmalıdır; varsayılan masaüstünde reklam kapalıdır.

## Dosya haritası

- `docs/Waffle-Ustasi-GDD-v1.0.md` ve PDF: önceki ayrıntılı tasarım şartnamesi, korunmuş orijinal dosyalar.
- `design/references/waffle-counter-approved.png`: onaylı konsept; onaylı arka plan ve özgün atlaslar korunur.
- `data/catalog.json`: 50 malzeme, 62 tarif (56 kalıcı + 6 sezonluk), 72 geliştirme, 12 istasyon, 28 normal müşteri profili; 5 başlangıç malzemesi; 100 günlük veri eğrisi.
- `scripts/core/game_state.gd`: ekonomi, sipariş, stok, zaman, üretim, otomasyon.
- `scripts/core/save_store.gd`: şema 3 yerel kayıt, eski kayıt göçü, geçici dosya ve yedek.
- `scripts/core/engagement.gd`: giriş ödülleri, görevler, başarımlar, sezon ve kozmetik envanteri.
- `scripts/ui/sound_bank.gd`: gerçek kayıtlı foley, özgün Türkçe replikler ve prosedürel müzik; `decor_layer.gd`, `decor_preview.gd`: kozmetik çizim ve önizleme.
- `scripts/platform/ads_adapter.gd`: tek istek, ödül geri çağrısı, hata ve bekleme süresi yöneticisi.
- `scripts/platform/admob_bridge.gd`: Poing AdMob v5.1.0 mobil SDK köprüsü, Google demo kimlikleri; v5.1.0 resmi editör ve yerel paket kurulumu doğrulandı; mobil cihaz doğrulaması bekliyor.
- `scripts/counter.gd`: mağaza, HUD ve gün sonu ekranları; TR/EN geçişi.
- `scripts/ui/playfield.gd`: duyarlı özgün grafik tezgâh, sürükle/bırak ve dokunma hareketleri, pişirme/servis efektleri.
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
# İsteğe bağlı: SDK yerel kurulumu varsa
godot --headless --path . --script tests/test_admob_package.gd
godot --headless --path . --quit-after 30
```

Not: Godot 4.7.2 ile geliştirici ortamında test edildi. Başka Godot 4 alt sürümlerinde yeniden test gerekir.

## Mobil yapı

Android: Godot 4.7.2 ile eşleşen export templates, Android SDK/JDK ve debug imza yapılandırması gerekir. Çevrimdışı test APK'sı üretildi ve imzası doğrulandı. Bu APK gerçek reklam SDK'sı içermez; cihaz üzerinde kurulum/oynanış doğrulaması bekliyor.

```sh
mkdir -p build
godot --headless --path . --export-debug "Android Offline Debug" build/waffle-ustasi-offline-debug.apk
```

Yerel AdMob SDK'sı içeren ayrı Android Debug reçetesinin derlemesi Gradle Android eklentisi çözümleme hatası nedeniyle sonuçlanmadı. Sürüm AAB ve mağaza imzası ayrı işlemdir.

iOS: eşleşen export templates, macOS/Xcode, geçerli Apple Developer team ID ve imza/provision gerekir. Reçetedeki bundle identifier geçici öneridir; yayımdan önce doğrulanmalıdır. IPA oluşturulmadı.

## Durum

Altıncı aşamada mobil hareketler, kompakt ekranlar, zamanlama, kayıt kurtarma, ses belleği, reklam yaşam döngüsü ve ekonomi simülasyonu geliştirildi. 100 günlük ilerleme, sonsuz mod, alarm ve zabıta, onaylı görseller ve görsel sipariş baloncukları korundu. Android çevrimdışı debug APK'sı hazır; gerçek cihaz testleri, yerel reklam APK'sı, iOS IPA ve mağaza yayını henüz hazır değil. Ayrıntılar: [PHASE-06.md](docs/PHASE-06.md).

Malzeme sayfaları: orta tezgâhta önceki/sonraki okları; seçili sipariş için Tarif filtresi. Sağ üst güvenlik panelinde yalnızca uygun olayda ücret kesilir: Alarm 15 G, Zabıta 10 G (geliştirmelerle 8/6 G).

## Reklam test kurulumu

[PHASE-04.md](docs/PHASE-04.md) içindeki kurulum ve güvenlik listesini izle.
Masaüstü geliştirici simülasyonu: `godot --path . -- --waffle-mock-ads` (gerçek reklam değildir).
Mobil (ayrı geliştirme kopyasında): `python tools/install_admob.py --native --enable` ile sabitlenmiş AdMob v5.1.0 ve Godot 4.7.2 platform paketlerini SHA-256 doğrulamasıyla yükle; gerekli platform SDK/şablonlarını kurup **debug** APK/IPA oluştur. Bu sürümde canlı reklamlar kapalıdır. Başlangıç veya oyun içi reklam, banner ya da zorunlu reklam yoktur.

- v0.5.1 kalite paketi: [PHASE-05-QUALITY.md](docs/PHASE-05-QUALITY.md).

- v0.5.2: [Görsel sipariş baloncukları ve isteğe bağlı müşteri sesleri](docs/PHASE-05-ORDER-BUBBLES.md).
