# GDD v2.0 — B: Fiziksel mutfak

Kapsam: 8–11 ve 17. A aşamasının özgün arka planı, müşteri ve sipariş kartları korunur. Hamur/kapak/pişirme, müşteri sesleri ve ücret/teslimat kuralları değiştirilmez.

- Çiğ meyve: sürükleyerek tezgâha yükle, tahta üzerinde üç kez kaydır (hızlandırıcı açıkken iki), dilimleri eşleşen kaba taşı. Her işlem gerçek modelde doğrulanır. Stok yalnız son aktarımda artar; yanlış kap, dolu kap, iptal, tekrarlı eylem stok üretmez. Kes/İkmal düğmesi ile aynı üç aşamalı dokunma alternatifi var.
- 20 katalog meyvesinin ayrı çiğ ve hazırlanmış parçaları özgün yapay zekâ üretimi raster varlıklardır: `assets/art/whole-fruit-gdd2.webp`, `assets/art/sliced-fruit-gdd2.webp`. Her biri 5×4 atlas; geçerli saydam alan ve güvenli hücre payı. Kaynak sanat tarifi: sıcak doğal ışık, gerçek meyve dokusu, 3/4 üstten bakış, ayrı bütün ve kesilmiş porsiyonlar, metinsiz/şeffaf arka plan. Built-in image generation; hiçbir referans oyunun varlığı kullanılmamıştır.
- Waffle üzerinde el hareketinden normalize edilen en fazla 64 örnek; geçici görsel önizleme stok harcamaz. Başarılı bırakmada tek doz, kalıcı rota, tekrar/iptalde harcama yok. Dokunma ve otomasyon mevcut otomatik deseni kullanır. Ölçülü doz: sos başına bir porsiyon.
- Açılmış paket istasyonuna waffle sürüklenebilir; fiziksel kutu kapanır ve kutu tablaya gelir. Mevcut tariflerde kesme/katlama şartı tanımlanmamıştır; kutulu tarifler mevcut şartı korur, mevcut diğer tariflere zorunlu işlem eklenmedi.
- Kaplarda görünür doluluk, boş kap ve sayısal stok. Kesim ilerlemesi ve tahtanın temizlenmesi. Kayıt şeması 3 korunur: eski kayıtlarda tahta varsayılan boş; yarım hazırlık ve sos yolu yeni kayıtlarda korunur.
- Satış, birleşik sipariş, yanlış sipariş ve müşteri animasyon/ödemesi revizyonu C aşamasına bırakılmıştır.

## Doğrulama
`tests/test_gdd2_kitchen.gd`: fiziksel hareket, yanlış/tekrar/iptal, kayıt uyumu ve paketleme; eski testler de koşulur.
`tools/capture_kitchen_v2.gd`: gerçek counter sahnesinde betik aracılığıyla dokunma işlevleri çağrılarak tek paket siparişi hazırlanır; gerçek Godot kareleri Movie Maker ile kaydedilir. Bu fiziksel telefon testi/ses kaydı değildir. GitHub Actions görsel QA aynı Waffle iş akışında çalıştırılır. Sonuçlar ve cihaz sınırlamaları teslim raporunda belirtilir.
