# GDD v2.0 — C: Servis, müşteri ve güvenlik

Kullanıcının onayladığı C aşaması (Madde 12–16, 18; madde 4 korunur). A ve B aşamalarındaki özgün dükkân/tezgâh, grafikler ve hamur, pişirme, kesme, stok, sos ve paketleme mekanikleri korunmuştur.

## Kurallar
- Uygun waffle siparişlerinde ikinci tabla, ilgili yan ürün istasyonu, malzeme kilidi ve aktif menü uygunsa %25 olasılıkla tek yan ürün (shake veya dondurma) eklenir. Tek bir sipariş kartında iki satır ve tamamlanma işareti; her iki teslim sırası mümkün. Birleşik sipariş +12 saniye sabır alır. Bu iki denge parametresi geçici tasarım kararıdır.
- Siparişin tamamında bir ödeme ve bir servis sayımı; ilk ürün verilince kasa artmaz. Nakit tahsilatı ayrı işlem. Yarım kalan sipariş süresi biterse kaçan sipariş sayılır, ödeme yapılmaz; teslim edilen malzeme iade olmaz. Otomatik kasa yükseltmesi korunur. Otomatik tabla yalnızca henüz verilmemiş waffle gereksinimini sayar.
- Eksik malzeme %25, yanlış/fazla malzeme %40 indirim; aynı üründe en yüksek uygulanır, ürün fiyatı en yakın tam altına yuvarlanır. Birleşik siparişte indirim ilgili ürünün fiyatına uygulanır, herhangi bir indirim varsa bütün siparişin bahşişi sıfırdır. İndirimli tamamlamada memnuniyet -3. Yanlış ürün türü, boş içecek/dondurma, eksik zorunlu paket, geçersiz müşteri/tekrar teslim kabul edilmez. Paket otomasyonu geçerli paket tarifinin görsel teslimini de kutu olarak yapar.
- Varış sırasında 0.72 saniye sipariş kilitli; sabır hareket bitiminde azalır. %25 uyarı eşiği ve dört saniye uyarı sınırı değişmez. Sürüklenen ürün gerçek içeriğiyle taşınır. Yeşil doğru, turuncu indirimli, kırmızı geçersiz hedef; yalnız kabul edilen teslim tabla tüketir.
- Kısmi teslim aynı müşterinin elinde görünür, birkaç aşamada küçülür, sonra müşteri kalan ürünü bekler. Paket yemek yerine taşınır. İkinci ürünle tek çıkış; doğru teslimde teşekkür, indirimde memnuniyetsiz yüz. Altı Türkçe ses profili, replik ayarı ve bağımsız kırmızı uyarı korunur. Fiziksel ses testi E aşamasındadır.
- Hırsız tahsil edilmemiş kasa parasını önce hedefler; önceki sınırlı altın kaybı, güvenli kasa, alarm maliyetleri korunur. Ödeme riski taşıyan müşteri davranış üzerinden ayrı olay; ödemeden kaçarsa satış yazılmaz, ücretli zabıta müdahalesi bir kez ödeme oluşturur. Önleyici müdahale mevcut kurallarda kalır; mevcut gönüllü yardım olayı bağımsızdır. Sosyal durum tek başına suç sayılmaz.
- Şema 3 korunur, eski tek ürün siparişleri değişmeden yüklenir. Yeni yan ürün ve kısmi teslim kayıtları doğrulanır; bozuk/tam teslim edilmiş sahte kayıt yeniden tahsil edilmez. Yeniden yüklemede sepet adımı kalıcıdır, geçici görsel hareket baştan oynatılmaz.

## Doğrulama
`tests/test_gdd2_service.gd`: birleşik üretim/teslim, iki sıra, erken/tekrar/yanlış hedef, eski kayıt, kısmi kayıt, ödeme ve indirim, alarm/zabıta, gerçek dokunma bölgesi/animasyon ve kırmızı ses sinyali. Eski regresyon testlerinde yalnız eski GDD'nin eksik yenilebilir ürünü tümden reddeden beklentisi bilinçli olarak geçersiz ürün türü testiyle değiştirilmiştir.
`tools/capture_service_v2.gd`: gerçek counter sahnesinde hazırlanmış ürünlü QA senaryosu. Birleşik sipariş, kısmi teslim, kasa, indirimli servis, alarm ve zabıta gerçek oyun girişlerinden oluşturulur. Motor görüntüsü/sessiz video; gerçek Android/iOS donanım/performans testi veya yeni APK değildir.
D aşaması bu değişikliklerin kapsamı dışındadır.
