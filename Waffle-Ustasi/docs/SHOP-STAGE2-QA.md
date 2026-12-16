# Aşama 2 — Grafik ve dükkân atmosferi / v0.9.4-test

Kullanıcının 10 aşamalı geliştirme yol haritasındaki ikinci aşamadır.
Onaylanan kırmızı-krem tente, İstanbul panoraması, ahşap tezgâh ve
orijinal çizimler, mevcut müşteri düzeni ve tüm Aşama 1 mutfak hareketleri korunur.

- Onaylı panoramanın üzerine yalnız pencere camı alanına gün içi renk
  gradyanı: sabah sıcak, öğle nötr, akşam yumuşak serin/sıcak denge.
- 120 saniyelik mevcut günle eşzamanlı, kapanış süresini de kapsayan
  yumuşak geçiş. Yeniden açmada aynı kalan, yedi günlük görsel hava
  döngüsü: açık, bulutlu, yağmurlu. Oyun RNG'sini ve ekonomiyi etkilemez.
- Var olan manzaradaki statik vapur korunur; su hattında özgün küçük
  hareketli vapur, kanat çırpan martılar, su parıltıları ve yağmur.
- Kalite ayarına göre sabit üst sınırlı parçacık adedi; saydam katmanlar
  müşteri, düğme veya sipariş kartlarının arkasında kalır.
- Orijinal gıda atlaslarının çelik kap içi görselleri, metal ön yüz ve
  gölgeli hazne; eksilen stokta görünen boş alan, dilimlerin arka/ön
  sırası, gerçek stok adedi.
- Yuvarlak waffle tezgâh perspektifinde projelenir; daha geniş servis
  alanı, döndürülmüş meyve dilimleri, parlak sos izi, yumuşak temas gölgesi.
  Sos giriş ve görüntü projeksiyonu aynı sabitler üzerinden hesaplanır;
  kayıtlı normalize sos verisi uyumludur. Modelde harcama aynı kalır.
- Paylaşılan tek radyal gölge dokusu ve düşük/orta/yüksek kalite
  bütçeleri. Gerçek cihaz performansı henüz ölçülmedi.

Kabul: test_shop_stage2.gd, önceki Godot testleri ve Android ön kontrolü;
gerçek Counter sahnesi üzerinde 8 adet 1920×1080 görüntü; offline,
ayrı paket kimliğine sahip Android debug APK. Fiziksel cihaz üzerinde
FPS, renk ve dokunma hissi kullanıcı testine bırakılır.
Aşama 3 ve sonrası bu revizyonda uygulanmaz.
