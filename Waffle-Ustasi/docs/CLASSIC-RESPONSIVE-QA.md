# Klasik tasarım, tam ekran ve çakışma düzeltmesi — 15 Aralık 2026
Yalnız kullanıcının üç düzeltmesi; GDD2 ekonomi, ürünler, otomasyon,
reklam ödülleri, kayıt, müşteri kapasitesi ve ses kuralları aynen korunur.
- Kullanıcının yeniden gösterdiği `design/references/waffle-counter-v07-approved.webp`
  ile uyumlu mevcut canlı kırmızı tente, pembe taş duvar, sıcak ahşap,
  parlak metal yuvarlak pişirme makinesi ve malzeme kapları geri getirildi.
  Aynı referans kullanılarak transparan klasik tabela ve üç yuvarlak waffle
  durumu üretildi. Sipariş balonlarının krem/altın çerçevesi, ayrı sabır
  göstergesi, renkli güvenlik düğmeleri ve ayrı gün/süre/altın/token kartları.
  Tasarım bir işlevli sahnedir; referans resim arka plana basılmamıştır.
  Onaylı yükseltmelere ve alt kontrol alanlarına yer bırakıldığı için birebir
  statik referansın tüm objeleri/konumları aynı değildir.
- Android fullscreen/immersive, çift yönlü yatay sensör; iOS ortak
  yatay sahne, sistem pencere/safe-area sınırları korunur. Oyun kökü sabit
  çevre boşlukları olmadan ekranı doldurur. Çentik/gesture alanında arka
  plan devam eder; yalnız dokunulabilir alan cihazın safe rect'ine uyar.
  Playfield oranı dinamik, aşırı oranlarda esneme 1.18 ile sınırlanır;
  fazla alan dekorla kaplanır, siyah çerçeve yok. Bütün hit alanları
  çizimle aynı dönüşümden geçer. Ekran değişikliğinde açık jest iptal edilir.
- 1–4 aktif sipariş/müşteri için bağımsız bölgeler. Geliş ve ayrılış
  animasyonları ilgili bölge içinde gerçekleşir. Yemek yiyen/ayrılan konuğa
  boş bölge varsa yer verilir, dolu tezgâhta aktif yeni sipariş önceliklidir
  (eski müşterinin ayrılış görseli gerektiğinde kısalır; sipariş veya tahsilat
  düşürülmez). Güvenlik karakterleri ayrı sağ alandadır.
- `tests/test_classic_responsive.gd` 46 kontrol: 1–4 müşteri, eşzamanlı
  giriş/çıkış, bağımsız dokunma alanı, 8 ekran boyutu, ters koordinat
  eşleştirmesi, çentik/pencere hesapları, HUD ve alan doğrulaması.
- Beta 2 Android test presetleri ayrı geçici paket kimlikleri kullanır:
  com.waffleustasi.game.offline.gdd2beta2 ve com.waffleustasi.game.adstest.gdd2beta2.
  Eski debug uygulaması ve kayıtlarına müdahale etmez; eski ilerleme
  otomatik taşınmaz. Yayın imzası veya gerçek AdMob kimliği kullanılmaz.
- CI gerçek Godot 1920×1080, 1600×720 (20:9), 1440×1080 (4:3) görüntülerini
  üretir ve doğrulanmış APK adaylarını saklar. Fiziksel Android/iPhone/tablet,
  sistem çoklu pencere ve donanım performansı testi henüz yapılmadı.
