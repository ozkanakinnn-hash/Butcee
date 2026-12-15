# Waffle Ustası — v0.5.1 kalite paketi (15 Aralık 2026)

## Uygulama
- Tüm mevcut müşteri portreleri ortak giriş, bekleme, sabırsızlık ve çıkış hareketlerini kullanır. Başarılı serviste waffle'ın müşteriye hareketi ve kalp, başarısız siparişte replik, ayrılmada solma animasyonu vardır. Güvenlik panelinde hırsız uyarısı ve olay çözümünde görevli animasyonu; yükseltme satın alındığında kurulum bildirimi görünür.
- Hamur karıştırma, dökme, meyve kesme, malzeme düşmesi, pişirme buharı, stok/hamur yenilenmesi ve servis geri bildirimi gerçek oyun durumlarına bağlanmıştır. Ekonomik kurallar, reklam ödülleri ve ücretli güvenlik işlemleri değiştirilmemiştir.
- Beş yerel, gerçek kayıt kaynaklı foley efekti; pişirme ambiyansı ayrı kanalda ve oyun duraklatıldığında durur. Özgün 32 vuruşlu (yaklaşık 18.56 saniye) prosedürel müzik döngüsü. 23 özgün Türkçe replik, 14 olay kategorisi ve TR/EN altyazılar. İngilizce modunda İngilizce altyazı gösterilir, Türkçe konuşma çalmaz.
- Bağımsız efekt/müzik/konuşma anahtarları, 0–100 ses ayarları, 30/45/60 FPS seçenekleri. Düşük ayarda buhar, parçacık ve akşam aydınlatması azaltılır. Eski v3 kayıtların mevcut cüzdanı ve ilerlemesi korunarak yeni ayarlar tamamlanır.

## Ses kaynakları ve kullanım
Foley aşağıdaki CC0 kayıtların düzenlenmiş (kısaltılmış, seviye ayarlı, mono OGG) bölümleridir. Kaynak sesler gerçek mutfak/yiyecek benzerleridir; waffle'ın birebir kaydı değildir. CC0: https://creativecommons.org/publicdomain/zero/1.0/
| Dosya | Kaynak ve üretici |
|---|---|
| cook.ogg | Glitterbox1 — https://freesound.org/people/Glitterbox1/sounds/811196/ |
| pour.ogg | Rudmer_Rotteveel — https://freesound.org/people/Rudmer_Rotteveel/sounds/700352/ |
| mix.ogg | dynamique — https://freesound.org/people/dynamique/sounds/554557/ |
| slice.ogg | megahope — https://freesound.org/people/megahope/sounds/829282/ |
| bite.ogg | wadaltmon — https://freesound.org/people/wadaltmon/sounds/275015/ |

Türkçe replik metinleri bu proje için yazıldı (data/dialogue.json); OGG klipleri yerelde Piper ile tr_TR-fahrettin-medium tek konuşmacı modelinden sentezlendi. Model kartı veri setini CC0 olarak bildirir (https://huggingface.co/rhasspy/piper-voices/tree/main/tr/tr_TR/fahrettin/medium); Piper aracı MIT (https://github.com/rhasspy/piper). Model ve çalıştırılabilir araç oyuna eklenmez. Konuşmalar profesyonel insan seslendirmesi veya birbirinden bağımsız oyuncular değildir. Ses dosyalarının kullanımı çevrimdışıdır, ücretli servis yoktur. Arka plan müziği ve bildirim sesleri oyun kodunun özgün sentezidir.

## Doğrulama ve kalan kalite kontrolü
Godot 4 ile headless oyun, UI, reklam, kayıt, 100 günlük ilerleme ve yeni kalite regresyon testleri; OGG dosyalarının okunabilirliği ve süreleri test edilir.
Son test paketi: 404 otomatik kontrol (358 önceki + 46 yeni), UI yerleşim testi üç ekran oranında; 0 başarısız kontrol. Mobil fiziksel cihaz testi değildir.
Animasyonlar onaylı mevcut portrelere bağlanan 2D hareketlerdir; ayrı ayrı çizilmiş tam vücut yürüyüş, ağız senkronu veya yüz ifade kareleri değildir. Fiziksel Android/iOS cihazda kulaklık dinleme testi, gerçek FPS ölçümü ve son sanat yönü onayı henüz yoktur. Bu aşamada APK/IPA derlemesi ve canlı reklam doğrulaması yapılmaz.
