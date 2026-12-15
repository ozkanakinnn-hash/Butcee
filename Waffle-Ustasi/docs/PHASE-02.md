# Waffle Ustası — Aşama 2 / v0.2.0
15 Aralık 2026

## Amaç ve referans sınırı
Onaylanan özgün, renkli waffle dükkânı konsepti ana sanat referansıdır. Döner Efsanesi / Shawarma Legend için yalnızca herkese açık mağaza açıklamalarındaki genel tür döngüsü (zamana karşı sipariş, müşteri memnuniyeti, üretim hızı, kazanılan kaynakla ekipman geliştirme) değerlendirildi. Herhangi bir APK, kod, ses, karakter, doku, arayüz veya seviye kopyalanmadı. Waffle Ustası'nın özgün farkı ideal pişirme penceresi, ayrı servis tablaları, tarif görselleri, meyve kesme ve isteğe bağlı ikinci para birimidir.

Kaynaklar:
- https://play.google.com/store/apps/details?id=com.company.shaw (Google Play açıklaması)
- https://store.steampowered.com/app/3036080/ (Steam açıklaması)

## Üretilen grafikler
Orijinal onaylı referans (`design/references/waffle-counter-approved.png`) değiştirilmedi.
- `assets/art/shop-background.png` — özgün sıcak ahşap tezgâh, şehir manzarası, kırmızı krem tente; HUD, yiyecek, müşteri ve istasyonlar arka plana sabitlenmedi.
- `assets/art/waffle-sprites.png` — 4×4, gerçek alfa kanallı atlas. Satır 1: dört özgün portre. Satır 2: kapalı ve açık waffle makinesi, hamur kasesi, waffle tabağı. Satır 3–4: sütlü çikolata, çilek, muz, karamel, renkli şeker, kivi, yaban mersini, beyaz çikolata. Atlas bölümleri ayrı etkileşimli nesneler olarak çizilir.
- Basit canlı animasyonlar: müşteri hafif salınım, kızaran waffle, makine buharı, malzeme hareketi, sürüklenen sprite, hedef vurgusu ve renkli servis geri bildirimi. Bunlar tam kare-kare animasyon setleri değildir.

### Görsel üretim talimatları
Yöntem: yerleşik görsel üretim aracı, kullanıcının onayladığı görsel yalnızca tarz ve palet referansı olarak kullanıldı.
- Arka plan prompt: 16:9, özgün parlak, elle boyanmış çizgi film waffle dükkânı; tepede kırmızı-krem tente, sıcak ahşap çerçeve, açık pencere ve güneşli İstanbul esintili sokak; alt %55 geniş boş ahşap tezgâh; yiyecek, karakter, makine, HUD, metin, logo ve filigran yok. Katmanlı üretim için geniş boş alan.
- Atlas prompt: Kare saydam 4×4; eşit hücrelerde merkezli, %12 boşluk, örtüşme/etiket/metin yok. Satır 1: gri saçlı mor kazaklı yaşlı kadın, mavi şapkalı sakallı erkek, kahverengi saçlı şeftali kazaklı kadın, gözlüklü yeşil önlüklü genç yetişkin. Satır 2: kapalı yuvarlak makine, açık makine, çırpıcı ile hamur kasesi, altın yuvarlak waffle ve krem tabak. Satır 3: metal kaplarda sütlü çikolata, çilek, muz, karamel. Satır 4: şekerleme, kivi, yaban mersini, beyaz çikolata. Tutarlı 3/4 perspektif, özgün parlak çizgi film stili.

## Yeni oynanış
| Sıra | Fiziksel etkileşim | Alternatif dokunma |
|---|---|---|
| 1 | Kase içinde karıştır | Kaseye dokun |
| 2 | Kasenin hamurunu boş makineye sürükle | Boş makineye dokun |
| 3 | Makineye dokunarak pişir, dolum çubuğu ve buharı izle | Aynı |
| 4 | İdeal waffle'ı boş tablaya sürükle | İdeal makineye dokun |
| 5 | Malzeme kabından tablaya sürükle | Malzemeye dokun |
| 6 | Meyve kabında üç kısa kesme hareketi | Kes düğmesine üç dokunma |
| 7 | Doğru waffle'ı sipariş kartına/müşteriye sürükle | Müşteriyi seç, Teslim et |

- Oyun günü boyunca sipariş ve sabır akışı devam eder. İlk günlerde iki, ilerleyen günlerde dört müşteri profili; aynı anda 1–4 müşteri kapasitesi önceki otomasyon planına bağlıdır.
- Başarısız bırakma, iptal ve çift dokunma fazladan kaynak yaratmaz. Yanlış tarif ödeme almaz. Pişirme zamanı geçtiğinde makine temizlenebilir. Doğru tarifte özgün altın/bahşiş sistemi korunur.
- Etkin oyun sırasında UI tüm kökünü her durum değişikliğinde yok etmez; bu sayede sürükleme otomasyon ve müşteri gelişleri sırasında kesilmez. Arka plana geçişte oyun duraklatılır, etkin hareket iptal edilir ve kayıt alınır.
- Önceki kayıt şeması 1 korunur. Yeni müşteri alanları olmayan kayıtların görseli order ID üzerinden seçilir.
- Mobil dokunma birincil mouse emülasyonu ile yerel Godot menüleriyle uyumlu tutulur; ikincil parmak görsel etkileşime dahil edilmez.

## Test
Godot 4.7.2 stable, Linux headless:
- Model/ekonomi: 69/69 başarılı.
- Önceki ekran ölçüsü/mağaza kontrolü: 9/9 başarılı.
- Yeni etkileşim/atlas/geometri: 31/31 başarılı.
- Ana sahne açılış smoke testi başarılı.
- X11 grafik oturumu açılamadığı için gerçek GPU ekran görüntüsü ve cihazda parmak testi yapılamadı. Hitbox/ölçek ve oyun kuralları headless motorda doğrulandı; cihaz performansı ve estetik inceleme hâlâ gerekli.

## Kalanlar ve varsayımlar
Örnek fiyatlar ve 4 müşteri sabrı prototip değerleridir. Tam animasyon/ASMR, gerçek Google/Apple SDK ve imza, Android test APK, iOS fiziksel cihaz testi, 100 gün dengesi, 50+ malzeme/60+ geliştirme ve genişletilmiş içecek/paketleme istasyonları sonraki aşamalardır. Reklam simülasyonu önceki gibi isteğe bağlıdır. Gerçek reklam ve cihaz testi tamamlanmış gibi değerlendirilmemelidir.
