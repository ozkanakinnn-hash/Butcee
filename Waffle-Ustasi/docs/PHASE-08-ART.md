# Waffle Ustası v0.8.0-alpha.1 — profesyonel grafik revizyonu, ilk aşama

15 Aralık 2026. Temel sürüm: v0.7.0 (26172fca0ca6903cf9c5005ad7fedd0181541ead).
Kapsam yalnızca mutfak/tezgâhın özgün görsel altyapısıdır; oyun ve kayıt modeli değiştirilmemiştir. Bu bir kaynak sürüm işaretidir; yeni bir APK/IPA veya mağaza sürümü değildir.

## Yeni özgün varlıklar
Tüm dört WebP dosyası yerleşik görüntü üretim aracıyla oluşturulan bağımsız yeni görsellere dayanır. Formata dönüştürme sırasında renk kanalları ve şeffaflık korunmuştur. Eski onaylı görseller ile tüm katalog/karakter atlasları silinmemiştir; hiçbir referans oyuna ait özel grafik, kaynak kod veya ses kullanılmamıştır.

| Kaynak | Boyut | İçerik |
|---|---|---|
| assets/art/shop-background-v08.webp | 1774x887 | Boğaz manzaralı özgün dükkân, müşteri penceresi, taş ledge, sıcak ahşap tezgâh ve pirinç detaylı ön panel |
| assets/art/workstation-v08.webp | 1536x1024 | Hamur kâsesi, açık/kapalı demir makine, kesme tahtası ve bıçak, seramik tabak, kasa (6 bölge) |
| assets/art/ingredients-v08.webp | 1774x887 | Sütlü çikolata, çilek, muz, karamel, renkli şeker, kivi, yaban mersini, beyaz çikolata (8 bölge) |
| assets/art/waffle-states-v08.webp | 1254x1254 | Pişmiş, yanmış, çiğ hamur ve açık paket kutusu (4 bölge) |

18 farklı nesne/durum + 1 çevre varlığı. Toplam sıkıştırılmış kaynak görsel boyutu 1.509.376 bayt. Yeni kare waffle şekli yeni makinenin geometrisine uyar. Atlasta bulunmayan katalog malzemeleri eski atlaslarından gösterilir. Hamur, stok, pişme, servis, kasa, alarm/zabıta ve token davranışları değiştirilmemiştir.

## Görsel entegrasyon
- kitchen_art.gd kaynak bölgelerini ve orantılı yerleşimi ayrı tutar. Müşteriler pencere önünde, tezgâh müşterilerin alt gövdesini örtecek katmanda, ekipmanlar üstte çizilir. Tezgâh 390–837 mantıksal y ve 0–1800 x çalışma yüzeyidir.
- Açık/kapalı makine ile çiğ/pişmiş/yanmış waffle durumları gerçek ayrı çizimler. Bu sürümde makine kapağının hareketi hâlâ önceki geçiş animasyonu; menteşe rig'i, akışkan hamur ve gerçek el animasyonu sonraki aşamadadır.
- Kaplar, kasa, tabak ve kesme tahtası artık bağımsız fiziksel nesne görselleridir; mevcut dokunma hedefleri korunmuştur. Boş slotlarda dekoratif kutu yok. Meyve kesme hedefi çizim alanı ile hizalandı. Sipariş baloncukları yeni temel waffle ve malzeme görsellerini kullanır.
- Dükkân dekor önizlemesi ve ana menü arka planı güncellendi; geçmiş referanslar ve kilit açma davranışı korunur.

## Üretim istemlerinin özeti (yerleşik görüntü üretim aracı)
1. Özgün 2:1 Türk sahil waffle dükkânı, sıcak ahşap, seramik, turkuaz vurgu, doğal hafif ışık; üst müşteri alanı boş, alt geniş ve ekipmansız tezgâh, yazı/logosuz.
2. Şeffaf 3×2 atlas; krem çırpma kâsesi, aynı kare metal açık/kapalı makine, bıçaklı ceviz kesme tahtası, turkuaz kenarlı tabak, pirinç/turkuaz kasa; eş perspektif ve ışık.
3. Şeffaf 4×2 atlas; sekiz ana malzeme, aynı metal kaplar ve perspektif, iştah açıcı malzemeler, hiçbir etiket/yazı yok.
4. Şeffaf 2×2 atlas; aynı kare waffle'ın pişmiş ve yanmış durumları, çiğ hamur ve açık kraft paket; uyumlu ışık ve ayrı nesneler.

## Doğrulama
Godot 4.7.2, ekran dışı:
- Önceki 572 sayımlı model/etkileşim kontrolü yeniden başarılı: 20 AdMob paket, 28 reklam, 102 ekonomi, 67 oyun, 25 mobil, 50 aşama 3, 60 aşama 5, 37 aşama 7, 32 tezgâh, 103 ilerleme, 48 kalite.
- 44 yeni grafik/koordinat kontrolü: atlas bölge sınırları, 8 malzeme, 3 ekran oranı × 3 kalite, dokunma alanları, alternatif katalog. Toplam 616 sayımlı kontrol, 0 hata.
- Ayrı UI testi 3 ekran oranında başarılı ve ana sahne açılış duman testi başarılı.
- Grafik sunucusu (X11) bu yürütme ortamında yerel socket oluşturamadığından gerçek Godot görüntüsü elde edilemedi. Teslim edilen PNG yalnızca aynı koordinatlarla varlık kompozisyonundan oluşturulmuş, açıkça etiketlenmiş yerleşim önizlemesidir; pixel doğrulaması değildir.
- Android/iOS export şablonları/SDK mevcut değildi. Yeni APK/IPA üretilmedi. Önceki v0.7 APK değişmedi. Gerçek cihazda FPS, dokunma ve animasyon testi bekler.

## Sonraki aşama (henüz başlanmadı)
Makine kapağı gövde/menteşe, kepçe/hamur, buhar, el ve gerçek malzeme parça hareketlerini ayrı sprite parçalarına ayır; gerçek animasyon durumları, süreleri ve kullanım testleri oluştur. Sonraki aşamalarda müşteriler, içecek/dondurma istasyonları, tekil meyve parçaları, tüm katalog sprite'ları, özgün sesler, ekonomi ve fiziksel cihazlarda oynanış testleri. Eski sentetik sesler ve karakterler bu aşamada korunmuştur.
