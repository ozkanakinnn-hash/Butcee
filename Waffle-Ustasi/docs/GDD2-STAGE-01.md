# GDD v2.0 — Aşama 1: görsel revizyon
15 Aralık 2026. Temel kaynak: v0.8.0-alpha.4, adf1811a16127a10f294cc5f826058be269beb0a.
Kullanıcı 24 tercihini onayladı; bu değişiklik yalnız 1, 2, 3, 5 numaralı maddelerin görsel kısmını kapsar. İşlevsel çok ürünlü sipariş ve diğer mutfak mekanikleri sonraki aşamalara aittir.

## Uygulama
- Orijinal iç mekân arka planı (1774×887, sıcak ahşap, petrol mavisi, gerçek sol giriş, pencere, tezgâh). Yerleşik görüntü üretim aracı ile oluşturuldu; WebP formatına dönüştürüldü. Eski onaylı ve önceki kaynak grafikler saklandı.
- Kamera sabit, tezgâh fiziksel çalışma alanı; mevcut etkileşim koordinatları ve 5/8 aktif malzeme düzeni korunur. Menü arka planı yeni resme bağlandı.
- Görsel müşteri yürüyüşü sol girişten hedefe doğru ilerler; uzaktaki müşteri küçük başlayıp büyür, bekleyenlerin arkasında çizilir. Müşteri görünümleri mevcut altı özgün atlas karakterinden, daha büyük ve yüzler daha okunur. Mevcut siparişin zamansal modeli aynı; sipariş kartı yaratılan siparişle birlikte görünür, giriş boyunca sipariş seçilebilir.
- 345×107 azami boyutlu kartlar, siparişin asıl ürün görseli, tam malzeme listesi, fiyat, seçili çerçeve ve yatay sabır göstergesi. Kırmızı eşik ve uyarı sesi korunur. Ayrı dikey çubuk kaldırıldı; kartlar dört müşteride çakışmadan yerleşir.
- Tezgâh kartlarının rengi, bazı kontroller ve tabaklar yenilendi. Hamur, pişirme, altın/token, kayıt, reklam, seslendirme, güvenlik, stok, otomasyon ve teslimin model kodu değişmedi.

## Test ve kabul durumu
Godot 4.7.2: 59 yeni kontrol başarılı; tüm önceki sayımlı Godot testleri (923) de geçti. 982 toplam sayımlı kontrol, 0 hata; ayrıca UI test betiği 0 hata ve 6 Python derleme ön kontrol testi başarılı. 1–4 müşteri kart geometrisi, 3 ekran oranı, giriş başlangıç/varış pozisyonları, stok ve model durumunu değiştirmeyen çizim kontrol edildi.
Gerçek masaüstü Godot piksel görüntüsü henüz alınamadı: yerel Xorg UNIX görüntü soketi oluşturamadı. Ayrı gerçek render betiği hazır; yalnız görüntü sunucusu olan ortamda çalışır. Headless görüntü uydurmaz. Fiziksel telefon GPU/FPS ve dokunma testi yapılmadı. Bu aşamada yeni APK/IPA yayınlanmadı.

## Gerçek ekran görüntüsünü üretme
Normal ekran sunucusunda, izole test kaydıyla:
```bash
out="$(pwd)/build/gdd2-visual"
mkdir -p "$out"
XDG_DATA_HOME="$(mktemp -d)" godot --path . --rendering-method gl_compatibility --audio-driver Dummy --resolution 1920x1080 --script tools/capture_visual_v2.gd -- "$out"
```
Linux CI için `tools/ci/capture-gdd2-visual.sh`: resmi Godot 4.7.2 dosyası SHA256 doğrulaması, Xvfb ve gerçek oyun sahnesi; test fikstürü ileri gün örneği. Android paketlemeyi veya gerçek kaydı değiştirmez.
Kullanıcıya görüntü sunulup kabul edilene kadar 2. aşamaya başlanmaz.
