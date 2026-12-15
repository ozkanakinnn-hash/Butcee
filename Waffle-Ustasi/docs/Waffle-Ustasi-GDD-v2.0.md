# Waffle Ustası — Ana oyun tasarım revizyonu v2.0
**15 Aralık 2026 | Kullanıcı tarafından onaylı tasarım revizyonu (1. aşama çalışma kapsamı)**
Temel sürüm: v0.8.0-alpha.4; hedef depo: ozkanakinnn-hash/Butcee/Waffle-Ustasi. Bu belge GDD v1.0 ve daha sonraki aşama belgelerinin üzerine eklenmesi önerilen bir revizyondur. Kullanıcının 24 seçimi esas alınmıştır. 21 mekanik uygulanacak/iyileştirilecek; 3 sistem korunacaktır. Burada yer alan öneri değerleri gerçek kullanıcı testiyle dengelenecektir. Bu plan kod değişikliği, yeni APK veya yayın onayı değildir.

## Hedef ve sınırlar
Oyuncu gerçek bir waffle dükkânında çalışıyormuş gibi malzemeyi hazırlar, pişirir, özelleştirir, servis eder, parayı toplar, kazançla dükkânı geliştirir. Döner Efsanesi yalnız genel yemek hazırlama, zaman yönetimi ve otomasyon mekaniklerinin referansıdır. Başka oyunun kodu, özel seviyeleri, grafik, karakter, diyalog, ses veya arayüzü kopyalanmaz. Önceki video analizi altyazı ve zaman damgalı özete dayanır; animasyonlar kare kare doğrulanmadı.

Android/iOS ortak Godot 4 projesi, yatay düzen, çevrimdışı oyun, mevcut kayıt ilerlemesi, altın ve isteğe bağlı reklam tokeni, menü/ayarlar, grafik seçenekleri, 50 katalog malzemesi ve mevcut açılan içerik/dekorlar korunur. Diğer GitHub projelerine dokunulmaz. Güncel mevcut denge değerleri ilk etapta korunur; burada özellikle belirtilen davranış farklılıkları ancak revizyon onayıyla uygulanacaktır.

## 24 tercih ve kabul kriteri
| No | Mekanik | Tasarım ve kabul ölçütü |
| --- | --- | --- |
| 1 | Kamera | Sabit dükkân içi oyuncu perspektifi. Tezgâhın arka tarafında müşteriler, önünde çalışma alanı; çentik dahil farklı telefon oranlarında taşma ve örtüşme olmaz. |
| 2 | Grafik tarzı | Özgün renkli çizgi film estetiği. Ayrı karakter, ekipman, bütün meyve, dilim, sos, waffle ve paket görselleri; tutarlı perspektif, gölge, boyut ve ışık. Varlıklar gerçek oyun sahnesinde kontrol edilir. |
| 3 | Müşteri gelişi | Karakterler görünür girişten yürüyüp boş müşteri alanına gelir, bekler, tepki verir, ödeme ve çıkış yapar. İlk gün 1–2, geliştikçe en fazla 4 eşzamanlı müşteri. Konumlar çakışmaz; sipariş yalnız hazır müşteri içindir. |
| 4 | Müşteri sesleri — KORU | Mevcut altı farklı Türkçe sentez profili ve replikleri açma/kapama tercihi korunur; insan seslendirmesi olduğunu iddia etme. Animasyonlara bağlanma ve regresyon kontrolü yapılır. |
| 5 | Sipariş gösterimi | Ürün ve talep edilen içerikler ayrı net görsellerle, sabır göstergesiyle belirir. Ana ürün + açılmış yan ürünler aynı siparişte mümkün olur. Metin/ikonla erişilebilirlik. Replik kapatıldığında tüm sipariş bilgisi kalır. |
| 6 | Hamur hazırlama — KORU | Mevcut karıştırma, kepçe, doldurma, stok ve kontroller korunur. Görsel temaslar yeni tezgâha uyumlu kalır. |
| 7 | Pişirme — KORU | Mevcut kapak, zamanlama, hazır ve yanma kuralları, pişme göstergesi, sesler korunur. Aynı anda iki istasyonun davranışı bozulmaz. |
| 8 | Meyve hazırlama | Oyuncu bütün meyveyi kesme tahtasına taşır, kaydırma hareketleriyle dilimler, kesilmiş ürünü kendi kabına aktarır; kap miktarı gerçekten artar. Otomasyon elde edilince işlem sayısı azalır. Geçersiz veya yinelenen eylem stok üretmez. |
| 9 | Sürükleme | Görsel nesne parmağı takip eder; geçerli hedefe bırakıldığında tek model işlemi, geçersiz hedefte geri dönüş ve stok değişmez. Eşzamanlı işlerde başka tabla/teslim kesilmez. Dokun-seç/dokun-bırak alternatifi korunur. |
| 10 | Çikolata ve sos | Sosun parmak hareketiyle waffle üzerinde yayılması; yüzeyde görünen kaplama. Ölçülü doz/sıkma; aynı hareketin tekrarından sipariş için sınırsız malzeme oluşmaz. Otomasyon uygun yükseltmeyle açılır. |
| 11 | Ürün tamamlama | Tarifin gerektirdiği kesme, katlama veya kutulama hareketi. Her ürün için hepsi zorunlu değil. Gerekmeyen işlemler oyuncuya dayatılmaz; paket gerektiren ürün paketlenmeden teslim edilmez. |
| 12 | Teslim | Tamamlanan waffle doğru müşteriye sürüklenir, ürünü aldığı görünür. Yanlış hedefe bırakma ürünü kaybettirmez; aynı siparişin ödemesi iki kez oluşturulmaz. Yan ürünler ayrı teslim edilirse sepet durumu güncellenir. |
| 13 | Yeme animasyonu | Ürün müşterinin eline ulaştıktan sonra birkaç görünür ısırıkla küçülür; özgün yüz/kol/ağız hareketi ve tepki. Paketli al-götür ürünü için ambalajı alıp çıkma. Ödeme yalnız bir kez, replik kapalıyken görsel tepki sürer. |
| 14 | Kasa | Ödeme tezgâhta görünür, manuel oyunda tıklamayla kasa bakiyesine tek aktarım. Otomatik tahsilat sonradan açılır. Mevcut gün sonu dürüst tahsilatın otomatik toplanması korunur. |
| 15 | Sipariş süresi | Mevcut %25 kırmızı eşik; yanıp sönen görsel ve ses efektleri açıksa uyarı; mevcut dört saniyelik tekrar sınırı korunur. Zaman biterse müşteri ayrılır, ödemesi olmayan sipariş kapanır; menü/uygulama duraklamasında süre ilerlemez. |
| 16 | Yanlış sipariş | v1.0'daki her hatayı reddetme kuralından farklı: eksik veya tarifle uyumsuz ama yenebilir içerik tesliminde azaltılmış ödeme ve olumsuz tepki. Örnek ayarlanabilir teklif: eksik malzemede %25, yanlış/fazlada %40 kesinti; en yüksek uygulanır, bahşiş yok. Doğru ürün tam fiyat; yanlış ürün türü, çiğ/yanmış taban, zorunlu paket eksikliği reddedilir. Geçersiz hedef satış oluşturmaz. |
| 17 | Stok | Her gerçek kullanımda stok azalır; görünür doluluk ve düşük stok sinyali. Ücretsiz manuel ikmalin zaman maliyeti korunur; stok yoksa işlem yapılamaz. Açık istasyonlar ve ikmal kapasitesi sipariş oluştururken dikkate alınır. |
| 18 | Güvenlik | Oyuncunun önceden istediği farklı özel karakterler korunur. Ödeme yapmadan kaçmaya çalışan müşteri ve hırsız davranışa göre ayırt edilir. Sosyal durum tek başına suça bağlanmaz. Ücretli alarm ve zabıta tıklamasında maliyet önceden gösterilir; geçerli olaya tek harcama; hırsız tahsil edilmemiş parayı hedefler ve mevcut bakiye kurallarına uyulur. Ödeme yapmayan müşteri kaçarsa gelir yazılmaz; maddi zorluk içindeki müşteri için gönüllü ikram seçeneği öneridir. |
| 19 | Gün sonu | Her gün tam 120 sn; son 10 sn yeni müşteri yok, yalnız mevcut siparişler; kalan süre sıfırda servis kapanır, satılan ürün, kaçan sipariş, bahşiş, gider, net kazanç, kasa bakiyesi; tekrar açılışta iki kez ödül verilmez. Mağaza yalnız gün aralarında açılır. |
| 20 | Yeni ürünler | Başlangıçta 5 aktif malzeme, aynı anda en çok 8; 50 katalog malzemesi silinmez. Yeni meyve, waffle türü, içecek, dondurma gerektiğinde istasyon açılmasıyla, mevcut altın/token yollarıyla erişilebilir. Kilitli ürün alış isteği oluşmaz. |
| 21 | Otomasyon | Manuel → hızlandırılmış/yarı otomatik → otomatik. Hamur, pişirme, kesme, stok, soslama, paketleme, yan ürün ve tahsilat. Makine yalnız stok ve kapasite varsa çalışır; seçim ve teslim oyuncuda kalır; menüde/oyun kapalıyken üretim yok. |
| 22 | Fiziksel dükkân gelişimi | Satın alınan ekipmanın görünüşü ve işlevi bir sonraki gün değişir; ikinci makine, büyük kap, kesici, otomatik dozlayıcı, paketleme ve kasa görselleri. Güçlendirmeler yalnız sayı değişiminden ibaret değildir. Satın alınmayan cihaz aktif değildir. |
| 23 | Reklam | Oyuncu seçerse gün dışında ödüllü reklam: mevcut altın/token dengesi korunur, aktif sipariş esnasında otomatik reklam veya engelleyici banner yok. Ödül yalnız tamamlanmış reklam için bir kez; iptal/başarısız yükleme ödülsüzdür. Çevrimdışı ilerleme devam eder. Önce test reklamları, yayın öncesi gerçek kimlik ve izin akışı. Canlı reklam geliri doğrulanmış kabul edilmez. |
| 24 | Mutfak sesleri | Kesme, sos, kapak, servis, ısırma ve kasa seslerinin görsel temasla eşleşmesi. Mevcut gerçek kayıtlar ve özgün efektler korunur; ses katmanları dengelenir. SFX, müzik, replik ayarları bağımsız. Telefon hoparlörüyle gerçek dinleme testi gerekir. |

## Bir oyun gününün hedef akışı
1. Ana menüden gün başlatılır. Aktif malzeme seti, açılmış cihazlar ve açık tabaklar hazırdır.
2. Müşteri yürüyerek gelir; ürün ve içerikler görsel kartta belirir. Yan sipariş varsa ayrıca ikonla gösterilir.
3. Oyuncu kâse üzerinde karıştırır, kepçeyi makineye sürükler, kapağı aşağı çeker veya dokunur; gerçek pişirme süresini bekler. Bu sırada stok azsa bıçağı tek dokunuşla tutup meyve üzerinden ileri geri geçirir; kesilen meyve kendi kabına taşınır.
4. Pişen tabanı servis tablasına taşır; istenen çikolata, meyve ve sosu fiziksel olarak ekler. Gereken ürünü katlar/kutular.
5. Oyuncu tabağı müşteriye verir, gerekiyorsa yan ürünleri de verir. Müşteri doğru/eksik ürüne tepki verir, yerinde tüketir veya paketi alır.
6. Normal misafir teslimden 1,72 sn sonra öder; altın önce tezgâhta görünür, oyuncu parayı kasaya sürükler veya dokunur. Oto kasa varsa kendiliğinden tahsil edilir. Güvenlik olaylarına davranışa göre ücretli müdahale eder. Yeni müşteri gelir.
7. İki dakika sonunda teslim edilmiş ödemeler kapatılır; gün sonu kazanç özeti açılır. Oyuncu altınını veya isteğe bağlı reklam tokenini uygun yükseltmeye harcar. Bir sonraki gün ekipman görünüşü ve işlevi değişir.

## Geliştirme sırası ve kapılar
A — Ekran ve görsel kalite (1,2,3,5): özgün tezgâh sahnesi, gerçek çalışır müşteri/sipariş alanları. Kullanıcıya Godot'tan gerçek oyun ekranı gösterilir; konseptten ayrı olduğu belirtilir. Onay almadan B'ye geçilmez.
B — Fiziksel mutfak (8–11,17): el hareketi, bütün meyve→dilim→kap→waffle, sos yayma, ürün tamamlama; 6/7 korunur. Tek siparişlik çalışan oynanış kaydı veya test APK ile gösterilir.
C — Servis ve müşteri (12–16,18): birleşik sipariş, teslim, yemek/çıkış, ödeme, yanlış tarif, alarm/zabıta. 4 korunur.
D — İlerleme (19–22): gün sonu, kataloğu ekrana uygun kullanma, ekipmanın görünür değişimi ve otomasyon, mevcut kayıtların güvenli geçişi.
E — Ses, reklam ve cihaz kalitesi (23–24): özgün ses/görsel zamanlama, isteğe bağlı reklam akışı ve çevrimdışı davranış. Yeni APK, gerçek telefonda oynanış, ses, akıcılık ve farklı oranlarda okunabilirlik; Android ve iOS ayrı doğrulanır. Gerçek SDK kurulumu gereken reklam testleri ve iOS derleme koşulları ayrıca raporlanır.

Her aşamada: yalnız Waffle-Ustasi klasöründeki ilgili dosyalara müdahale; kaynak diff'i, otomatik regresyon testleri ve mümkünse gerçek görüntü/oynanış çıktısı; gerçekleşmeyen cihaz testleri açıkça belirtilir. Dönüşü olmayan kayıt işlemleri yapılmaz, eski test kurulumu ve kayıtlar korunur. Kullanıcı onayı alınmadan sonraki aşama başlamaz. APK oluşturma teknik başarısı, oyuncu deneyimi onayı yerine geçmez.

## Revizyon onayı için açık kararlar
- Yanlış ürün teslimi için yukarıdaki %25/%40 indirim, cezalar ve reddedilecek ürünler öneridir. Mevcut aktif ekonomi değerleri keyfî değiştirilmeyecek.
- 5/8 aktif malzeme düzeni, mevcut 50 katalog ve dört müşteri üst sınırı önceki kararlar olarak korunur. Ekran oranlarına göre yeni yerleşim önce gösterilecektir.
- Gönüllü ikram seçeneği yeni öneridir; onay verilmezse eklenmez. Güvenlik müdahalesi yalnız davranış ve olay üzerinden yapılır.
- Reklamlar yalnız oyun dışı güvenli geçişlerde, isteğe bağlı ödüllü olarak planlanır. Gerçek kimlikleri şimdilik istemiyoruz.
- Tasarım 15 Aralık 2026 tarihinde onaylandı. 1. aşama için geliştirme yetkisi verildi; sonraki aşamalar ayrıca onaylanacaktır.
