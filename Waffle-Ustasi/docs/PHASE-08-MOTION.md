# Profesyonel görsel revizyon — 2. aşama: fiziksel mutfak hareketleri

Kaynak revizyonu: v0.8.0-alpha.2 (15 Aralık 2026). Önceki 1. aşamadaki özgün mekân ve tezgâh korunur. Amaç, hazırlama ve teslim döngüsünü daha okunaklı, fiziksel ve tepkisel yapmak; başka oyunun özgün grafiği, karakteri, ekranı veya seviyesi kullanılmamıştır.

## Yeni kaynaklar

- `assets/art/motion-tools-v082.webp`: alfa kanallı 1448×1086 atlas; kepçe, çırpıcı, kesme tahtası, bıçak, çilek, muz, kivi, yaban mersini, renkli şeker, spatula, kapalı kutu ve eldiven. Önceki özgün ekipman paletiyle uyumlu, birbirinden ayrılmış görsel parçalar olarak üretildi.
- `assets/art/motion-fx-v082.webp`: alfa kanallı 1254×1254 atlas; gereçsiz hamur kasesi, sos şişesi ve iki ayrı buhar kıvrımı.
- `scripts/ui/motion_art.gd`: atlas kesitleri, makine gövdesi ve menteşeli kapağın iç/dış yüzleri, kutu parçaları.
- `scripts/ui/kitchen_motion.gd`: süre tabanlı, istasyon/tabla/malzeme başına ayrı görsel hareket kanalları.
- `scripts/ui/playfield.gd`: hareketlerin gerçek oyun işlemleriyle ve çizim katmanlarıyla bağlantısı.
- `tests/test_phase8_motion.gd`: atlas, menteşe, süre, çoklu istasyon, geçersiz hareket, stok, kutulama ve ekran oranı kontrolleri.

## Oynanış hareketleri

| İşlem | Görsel davranış | Tasarım süresi |
| --- | --- | --- |
| Hamur karıştırma | Çırpıcı hareketi, kase içindeki hamur | 0,62 sn |
| Hamur dökme | Kepçe eğilir, dalgalanan hamur akışı kalıbı doldurur | 0,66 sn |
| Makine kapağı | Sabit gövde ve ortak arka menteşe üzerinden açılma/kapanma; iç/dış yüz geçişi | 0,32 sn |
| Pişirme | Modeldeki sıcaklık/zaman durumuna bağlı hamur, altın renkli waffle, yanmış waffle ve buhar | Modelin mevcut pişirme süresi |
| Kesme | Meyve tahtaya gelir, bıçak iner, dilimler ayrılır | 0,52 sn |
| Meyve ve ilave malzeme | Malzeme kavisli yoldan tablaya düşer, doğru ürün üzerinde yerleşir | 0,50 sn |
| Çikolata ve sos | Spatula veya sos şişesi, ilerleyen kaplama | 0,62 sn |
| Paketleme | Waffle kutuya yerleşir, kutu kapağı kapanır | 0,58 sn |
| Temizleme / özel ürün | Spatula ile temizleme / ürünün büyüyerek görünmesi | 0,36 / 0,42 sn |
| Tabaklama / teslim | Kavisli sürükle-bırak, güvenli geri dönüş, doğru siparişe gitme | İşleme göre 0,32–0,48 sn |

Süreler görsel varsayımlardır; oyuncu bir animasyonun bitmesini beklemeye zorlanmaz. Modeldeki geçerli işlem anında gerçekleşir; animasyon yalnızca sonucunu gösterir. Sonraki işlem gerektiğinde görsel hareketi kesebilir. İki makine ve iki tabla birbirinden bağımsızdır. Animasyonlar hiçbir zaman stok, altın, token, ödeme veya üretim işlemi yapmaz. Otomatik hazırlık modeldeki değişiklikleri izler. En fazla 24 etkin kanal; düşük/orta/yüksek grafik seviyelerinde buhar ve pasif çizim sıklığı ayarlanır.

## Doğrulama ve sınırlar

- Godot 4.7.2 headless modunda 86 yeni sayımlı hareket kontrolü geçti. Menteşe davranışı 30/60/120 FPS adımları, ayrı makineler, atlas sınırları, 3 ekran boyutu ve 3 kalite ayarı, kilitli/boş kutulama, tekrarlanan malzeme ve geçersiz sürükleme denendi.
- Tüm regresyon paketi de geçti: 13 sayımlı test betiğinde toplam 702 kontrol (86 yeni + 616 önceki), ayrıca UI betiğinde 30 ekran/durum kontrolü, editör içe aktarımı ve ana sahne açılışı. Hata sayısı 0.
- Bu testler oyun mantığını, çizim kodunun çalışmasını ve koordinatları kontrol eder; gerçek GPU piksel görüntüsü, fiziksel cihaz dokunması veya performans ölçümü değildir.
- Yeni atlaslarda özel dilim görseli olmayan katalog malzemeleri, mevcut özgün atlas ve çizim yöntemine geri döner. Tüm katalog için ayrı fiziksel dilim üretildiği iddia edilmez.
- Yeni Android APK/AAB veya iOS IPA bu kaynak aşamasında üretilmedi. Mobil paket sürümü değiştirilmedi; önceki mobil derlemeler tarihsel olarak korunur. Cihaz ve gerçek görsel kontrol sonraki doğrulamadır.
- Karakter/konuşma animasyonları ve fiziksel cihaz kalite kontrolü bu ekipman aşamasının kapsamı dışındadır.
