# Beta 3 — Fiziksel tezgâh ve iki dakikalık gün
15 Aralık 2026. Kullanıcının tarif ettiği genel mutfak servis mekaniği kendi
onaylı Waffle Ustası tasarımına uygulanır; başka oyunun özgün grafikleri,
seviyeleri ve sesleri kopyalanmaz.

- 120 saniyelik aktif gün, son 10 saniye mevcut siparişlere ayrılır; günler
  uzamaz. Duraklatma/arka plan/minimal reklam akışı mevcut kurala tabidir.
  Erken geliş aralığı 18 saniye, ileride 11–17 saniye; %10 RNG değişkenliği.
  Doluluk ilerlemeye bağlı 1–4; yemek/ödeme bekleyen müşteri alanı tutar.
- Tek dokunuşla kâseyi karıştırma; kepçe → makine; kapağı aşağı çekme;
  pişen waffle → tabak. Mevcut dokunma eşdeğerleri erişilebilirlik için durur.
- Bütün meyve → tahta; bıçağı tutup meyvenin üzerinden ileri/geri geçir.
  Her gerçek geçişte bir dilim, parmak bırakılmadan. İkinci parmak ve titreme
  yok sayılır; son kesimde otomatik ikmal yok. Dilimleri doğru kaba taşı.
  Sonra meyve → waffle, sos izini çizerken canlı önizleme, tabak → müşteri.
  İçecek/dondurma istasyonu boş tabağa, yanlış ürün temizliğe sürüklenebilir.
- Sipariş balonu, bağımsız sabır barı (yeşil → sarı %45 → kırmızı %25),
  kırmızı uyarı sesi, kızgın yüz, memnun/indirimli tepki; beklerken bahşiş azalır.
  Misafir yedikten sonra normal ödeme 1,72 sn gecikmeyle oluşur; fiziksel
  altın hareketi ve kasaya sürükleme/dokunma. Oto kasa aynı kuralla işler.
  Ödeme yapmayan misafir ve ücretli güvenlik düğmeleri korunur.
- Teslim anında satış kayda girer, tahsilat yalnız bekleme süresi bitince gelir.
  Bekleyen ödeme kayıt dosyasına yazılır, yeniden açılınca yemek görüntüsü ve
  süre devam eder. Son saniyede kabul edilen teslim gün kapanışında güvenle
  tahsil edilir. Ödeme iki kez alınamaz; hırsız sadece gerçekten mevcut
  parayı hedefler. Diğer ekonomi ve reklam fiyatları değiştirilmedi.
- Beta 3 ayrı geçici Android paketleri; önceki Beta 2 kurulumu/ilerlemesi
  otomatik aktarılmaz. Android/iOS fiziksel deneyim ve reklam gösterimi
  doğrulanmadı; gerçek gelir veya mağaza imzası kullanılmaz.
- Yerel 23 Godot test paketi, 1.276 sayımlı kontrol + UI paketi ve 6 Python
  ön kontrolü geçti. Yeni 34 gerçek alan/model kontrolü: tek tutuşta kesme,
  karıştırma, sürükleme, ödeme beklemesi, kayıt/yeniden açma, 120 sn tam
  sonlandırma, doğru kasa ve çift ödülün engellenmesi.
