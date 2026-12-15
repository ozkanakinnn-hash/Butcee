# Waffle Ustası — Godot 4 prototipi

**0.2.0 / 15 Aralık 2026.** Tek tezgâhta waffle hazırla, müşteriye doğru tarifi teslim et, altın kazan ve yeni malzemelerle otomatik istasyonlar aç. Android/iOS ortak GDScript projesi; sunucu gerektirmez.

## Çalıştırma

1. Godot 4 editöründe bu klasördeki `project.godot` dosyasını içe aktar.
2. F6 yerine F5 ile ana sahneyi çalıştır. Geliştirme mağazasından **Günü başlat**.
3. Hamur kasesine dokun veya kase içinde karıştır → kaseden makineye sürükle → makineye dokunup pişir → ideal durumda makineden servis tablasına sürükle.
4. Müşteri siparişindeki malzemeleri tablaya sürükle; meyve ikmali için üç kesme hareketi yap. Tabağı doğru müşteriye sürükleyerek teslim et. Yanlış tarif ödenmez. Dokunarak seçim/teslim alternatifi de var.
5. Gün sonunda mağazada altın veya token seçerek gelişimi aç. **Test reklamı** sadece simülasyondur; gerçek reklam veya harici bağlantı içermez.

## Dosya haritası

- `docs/Waffle-Ustasi-GDD-v1.0.md` ve PDF: önceki ayrıntılı tasarım şartnamesi, korunmuş orijinal dosyalar.
- `design/references/waffle-counter-approved.png`: onaylı konsept; ayrı animasyon/sprite üretimi henüz yapılmadı.
- `data/catalog.json`: 8 malzeme, 6 tarif, 9 geliştirme ve 4 müşteri profili; 5 başlangıç malzemesi.
- `scripts/core/game_state.gd`: ekonomi, sipariş, stok, zaman, üretim, otomasyon.
- `scripts/core/save_store.gd`: şemalı yerel kayıt, geçici dosya ve yedek.
- `scripts/platform/ads_adapter.gd`: ödüllü reklam mock adaptörü.
- `scripts/counter.gd`: mağaza, HUD ve gün sonu ekranları; TR/EN geçişi.
- `scripts/ui/playfield.gd`: duyarlı özgün grafik tezgâh, sürükle/bırak ve dokunma hareketleri, pişirme/servis efektleri.
- `assets/art/`: üretilen dükkân arka planı ve saydam 16 hücreli sprite atlası.
- `export_presets.cfg`: Android Debug ve iOS başlangıç dışa aktarma reçeteleri.
- `tests/`: motor üzerinde yürütülen model ve ekran boyutu kontrolleri.

## Test

```sh
godot --headless --path . --editor --import --quit
godot --headless --path . --script tests/test_game.gd
godot --headless --path . --script tests/test_ui.gd
godot --headless --path . --script tests/test_playfield.gd
godot --headless --path . --quit-after 30
```

Not: Godot 4.7.2 ile geliştirici ortamında test edildi. Başka Godot 4 alt sürümlerinde yeniden test gerekir.

## Mobil yapı

Android: Godot sürümüyle eşleşen export templates, Android SDK/JDK ve debug imza yapılandırması gerekir. Editörün Export menüsünden Android Debug reçetesi ile APK üret. Sürüm AAB ve mağaza imzası ayrı işlemdir.

iOS: eşleşen export templates, macOS/Xcode, geçerli Apple Developer team ID ve imza/provision gerekir. Reçetedeki bundle identifier geçici öneridir; yayımdan önce doğrulanmalıdır. iOS ve Android cihaz testi yapılmadı; APK/IPA oluşturulmadı.

## Durum

İkinci aşama oynanabilir grafik prototipi. Arka plan ve 16 ayrı atlas bölgesi ile hamur karıştırma, sürükle/bırak, pişirme, kesme ve servis akışı geliştirildi. Kare kare karakter animasyonları, ses/ASMR, gerçek reklam SDK’sı, 100 gün dengesi, tam katalog ve gerçek mobil cihaz doğrulaması devam ediyor. Ayrıntılar: `docs/PHASE-02.md` ve önceki aşama için `docs/IMPLEMENTATION.md`.
