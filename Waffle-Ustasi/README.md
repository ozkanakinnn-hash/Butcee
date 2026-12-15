# Waffle Ustası — Godot 4 prototipi

**0.4.0 / 15 Aralık 2026.** Tek tezgâhta waffle hazırla, müşteriye doğru tarifi teslim et, altın kazan ve yeni malzemelerle otomatik istasyonlar aç. Android/iOS ortak GDScript projesi; sunucu gerektirmez.

## Çalıştırma

1. Godot 4 editöründe bu klasördeki `project.godot` dosyasını içe aktar.
2. F6 yerine F5 ile ana sahneyi çalıştır. Geliştirme mağazasından **Günü başlat**.
3. Hamur kasesine dokun veya kase içinde karıştır → kaseden makineye sürükle → makineye dokunup pişir → ideal durumda makineden servis tablasına sürükle.
4. Müşteri siparişindeki malzemeleri tablaya sürükle; meyve ikmali için üç kesme hareketi yap. Tabağı doğru müşteriye sürükleyerek teslim et. Yanlış tarif ödenmez. Dokunarak seçim/teslim alternatifi de var.
5. Gün sonunda mağazada altın veya token seçerek gelişimi aç. Oyuncu isterse mağazada veya gün sonu ekranında video ile 3 token kazanabilir (ortak 5 ödül/takvim günü, oturumda 45 sn ara). Mobil debug video için AdMob eklentisi kurulmalıdır; varsayılan masaüstünde reklam kapalıdır.

## Dosya haritası

- `docs/Waffle-Ustasi-GDD-v1.0.md` ve PDF: önceki ayrıntılı tasarım şartnamesi, korunmuş orijinal dosyalar.
- `design/references/waffle-counter-approved.png`: onaylı konsept; ayrı animasyon/sprite üretimi henüz yapılmadı.
- `data/catalog.json`: 50 malzeme, 56 tarif, 72 geliştirme, 12 istasyon, 25 normal müşteri profili; 5 başlangıç malzemesi; 100 günlük veri eğrisi.
- `scripts/core/game_state.gd`: ekonomi, sipariş, stok, zaman, üretim, otomasyon.
- `scripts/core/save_store.gd`: şemalı yerel kayıt, geçici dosya ve yedek.
- `scripts/platform/ads_adapter.gd`: tek istek, ödül geri çağrısı, hata ve bekleme süresi yöneticisi.
- `scripts/platform/admob_bridge.gd`: Poing AdMob v5.1.0 mobil SDK köprüsü, Google demo kimlikleri; eklenti kurulumu ve cihaz doğrulaması bekliyor.
- `scripts/counter.gd`: mağaza, HUD ve gün sonu ekranları; TR/EN geçişi.
- `scripts/ui/playfield.gd`: duyarlı özgün grafik tezgâh, sürükle/bırak ve dokunma hareketleri, pişirme/servis efektleri.
- `assets/art/`: üretilen dükkân arka planı, 16 hücreli ana atlas ve 3 yeni 25 hücreli atlas (malzeme/makine/karakter).
- `export_presets.cfg`: Android Debug ve iOS başlangıç dışa aktarma reçeteleri.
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
godot --headless --path . --quit-after 30
```

Not: Godot 4.7.2 ile geliştirici ortamında test edildi. Başka Godot 4 alt sürümlerinde yeniden test gerekir.

## Mobil yapı

Android: Godot sürümüyle eşleşen export templates, Android SDK/JDK ve debug imza yapılandırması gerekir. Editörün Export menüsünden Android Debug reçetesi ile APK üret. Sürüm AAB ve mağaza imzası ayrı işlemdir.

iOS: eşleşen export templates, macOS/Xcode, geçerli Apple Developer team ID ve imza/provision gerekir. Reçetedeki bundle identifier geçici öneridir; yayımdan önce doğrulanmalıdır. iOS ve Android cihaz testi yapılmadı; APK/IPA oluşturulmadı.

## Durum

Dördüncü aşama ödüllü reklam akışı ve gelir tasarımı eklendi; gerçek cihaz test reklamı henüz doğrulanmadı. Arka plan, 4 sprite atlası, 50 malzeme, 56 tarif, 72 yükseltme, 12 istasyon, 100 gün ve sonsuz mod, ücretli alarm ve zabıta müdahaleleri, ayrı yardım misafiri, günlük görev ve kasa olayları çalışır. Kare kare karakter animasyonu, ses/ASMR, yerel reklam SDK kurulumu ve cihaz testleri, gerçek kullanıcı ekonomisi dengesi ve mobil cihaz doğrulaması devam ediyor. Ayrıntılar: `docs/PHASE-03.md`; önceki aşamalar `docs/PHASE-02.md` ve `docs/IMPLEMENTATION.md`.

Malzeme sayfaları: orta tezgâhta önceki/sonraki okları; seçili sipariş için Tarif filtresi. Sağ üst güvenlik panelinde yalnızca uygun olayda ücret kesilir: Alarm 15 G, Zabıta 10 G (geliştirmelerle 8/6 G).

## Reklam test kurulumu

[PHASE-04.md](docs/PHASE-04.md) içindeki kurulum ve güvenlik listesini izle.
Masaüstü geliştirici simülasyonu: `godot --path . -- --waffle-mock-ads` (gerçek reklam değildir).
Mobil: `python tools/install_admob.py` ile sabitlenmiş AdMob v5.1.0 eklentisini kur; editörde etkinleştir, platform kütüphanelerini yükle ve **debug** APK/IPA oluştur. Bu sürümde canlı reklamlar kapalıdır. Başlangıç veya oyun içi reklam, banner ya da zorunlu reklam yoktur.
