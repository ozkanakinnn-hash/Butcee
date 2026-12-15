# v0.5.2 — Görsel sipariş baloncukları

- Tüm siparişler müşteri başına özgün konuşma balonunda ürün resmi, tam malzeme ikonları ve altın fiyatıyla gösterilir. Seçili sipariş yeşil çerçeve ve onay simgesiyle belirtilir. Ödeme riski ve özel etkinlik simgeleri korunur. Waffle, içecek, dondurma ve paketli tarifler desteklenir.
- Ortadaki metinli replik altyazıları kaldırıldı. Müşteri replikleri yeni oyunlarda kapalı başlar; mevcut kayıtlardaki seçim korunur. Mağazada ve oyun duraklatıldığında Ayarlar → Müşteri replikleri açılıp kapanabilir. Sesler kapalıyken konuşma isteği üretilmez; sipariş baloncukları her zaman gösterilir.
- Ses efektleri ve müzik bağımsızdır. Sipariş kuralları, ekonomi, güvenlik işlemleri ve reklamlar değişmedi.
- Godot headless testleri: 406 başarılı otomatik kontrol; UI testlerinde açma/kapatma dahil 0 hata. Fiziksel cihaz ve GPU görüntüleme testi yapılmadı.
