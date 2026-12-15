# Waffle Ustası
## Oyun tasarım belgesi | GDD v1.0
**15 Aralık 2026 • Tasarım ve geliştirme şartnamesi**

Durum: Onaylanan ana konsept üzerine hazırlanmış ilk tasarım belgesi. Sayısal denge değerleri prototip hipotezidir; kullanıcı testiyle doğrulanacak. Bu belge çalışan bir oyun veya APK değildir.

**Görsel referans:** Kullanıcının onayladığı "Renkli Waffle Ustası Dükkanı(1).png". Depoda hedef yol: `design/references/waffle-counter-approved.png`. PDF sürümünde görsel yer alır. Referanstaki üçüncü para birimi, tüm makinelerin aynı anda açık olması ve bazı ikonlar nihai ekran kuralı değildir.

**Tek cümlelik hedef:** Waffle'ları el hareketleriyle hazırla, gün sonunda kazancını yatırımlara dönüştür, makineleri otomatikleştir ve giderek daha zengin siparişlere yetiş.

---

# 01 | Ürün kimliği ve kapsam
## Değişmeyecek tasarım kararları
- Android ve iOS; tek ortak Godot 4/GDScript kod tabanı. Yatay 2D oyun, renkli ve özgün çizgi film estetiği.
- Tek tezgâh, tek dükkân ve kısa oyun günleri. Asıl ilerleme; tezgâhın üretim kapasitesi, otomasyon ve çeşitlilik.
- Başlangıçta fiziksel hareketlerle hazırlık; üst seviyelerde hız ve otomasyon. Oyuncu siparişi seçme, doğru süsleme, önceliklendirme ve teslim kararlarını korur.
- Altın normal oyunla; token isteğe bağlı ödüllü reklamlarla kazanılır. Tüm temel içerik altınla da açılabilir. Reklam izlemek, hesap açmak veya çevrimiçi olmak ilerleme şartı değildir.
- Ücretli çalışma sunucusu, şube açma, dekorasyon yönetimi, enerji sistemi, çok oyunculu mod ve zorunlu üyelik yok.
## Başarı ölçütleri
| İlk oynanabilir prototip | İlk yayın hedefi |
| --- | --- |
| 10 oyun günü ve günlük sonuç | 100 tasarlanmış gün + sonsuz mod |
| 2 müşteri profili, 1-2 eşzamanlı müşteri | 25+ özgün karakter, en çok 4 eşzamanlı müşteri |
| 1 waffle türü, 5 malzeme | 10+ ürün türü, 50+ malzeme |
| 5 satın alınabilir geliştirme | 12+ istasyon/makine; 60+ geliştirme |
| Türkçe + İngilizce, yerel kayıt | 8 dil, Android/iOS cihaz testleri |
## Eğlencenin üç sütunu
1. Tatmin: hamurun akması, buhar, bıçak sesi, çikolata sürme, meyve yerleştirme ve servis.
2. İlerleme: satın alma sonrası makinenin görsel ve işlevsel olarak değişmesi; bekleme ve tekrarların azalması.
3. Akış: aynı anda gelen farklı siparişleri doğru sırada tamamlama; yeni çeşitler açıldıkça yeni kararlar.

---

# 02 | Ana ekran ve kullanıcı deneyimi
## Yerleşim
| Alan | Kullanım |
| --- | --- |
| Üst şerit | Gün, kalan süre, memnuniyet, altın, token, duraklat |
| Arka üst alan | 1-4 müşteri, sipariş görselleri, sabır çubuğu, özgün dış mekân |
| Sol ön alan | Hamur, mikser, waffle makinesi(leri), pişen tabanların tampon alanı |
| Orta geniş tezgâh | Meyve ve çikolata kapları, kesim yüzeyi, malzeme kategorileri |
| Sağ ön alan | Sos, dondurma/içecek istasyonu, paketleme, 1-2 servis tablası |
| Alt şerit | Geliştir, Tarifler, Görevler/Ödüller (tek panel), Gün sonu durumu |
## Görseli uygulama kuralları
- Onaylanan görselin sıcak ahşap, sarı/şeftali, kırmızı tente, mor ve yeşil vurgu renkleri ile enerjik müşteri atmosferi korunur. Grafikler ayrı katmanlar ve özgün sprite'lardır; düz ekran görüntüsü olarak kullanılmaz.
- Tezgâh referanstan daha işlevsel: oyun alanının yaklaşık alt %55'i iş istasyonları. Kullanılabilir malzemeler önce görünür; kilitli yerler küçük rozetlerle belirtilir. Kaplar büyütülür veya kategori şeridinden seçilir; 50 malzeme bir anda gösterilmez.
- Temel ekran 1920×1080 tasarım koordinatları. 16:9, 18:9, 19.5:9, 20:9 ve tablet oranlarında güvenli çerçeve; çentik ve sistem alanları dışarıda. Etkileşim noktaları görünür ve okunaklı, hedef dokunma boyutu yaklaşık 48 dp/44 pt.
- Kullanıcı sipariş kartına dokununca ilgili müşteri ve hazırlama tablası vurgulanır. Yanlış istasyona bırakılan nesne geri döner, malzeme harcanmaz.
- Sürüklemeye alternatif dokun-seç/dokun-yerleştir; renk körlüğü için simge ve metin, ses/titreşim ayarı bağımsız.
## Menüler
Ana oyun → duraklat/ayarlar → devam et; gün sonu → sonuç → geliştirme mağazası → bir sonraki gün. Tarif, görev ve ödül panelleri yalnızca oyuncu istediğinde açılır. Yönetim ekranı açıksa süre durur; geliştirmeler gün aralarında satın alınır.

---

# 03 | Waffle üretimi ve kontroller
## Sipariş başına etkileşim
| İşlem | Normal seviye | Sonuç/geribildirim |
| --- | --- | --- |
| Hamur hazırla | Mikser simgesine bas veya kaydır; kaba doldur | Hazır hamur sayacı, karıştırma sesi |
| Hamur dök | Makinede basılı tut; hedef aralığında bırak | Az/fazla uyarısı, dolum halkası |
| Pişir | Kapağı kapa; yeşil pencere geldiğinde aç | Çiğ, ideal veya fazla pişmiş, buhar |
| Tabanı al | Tabanı servis tablasına sürükle veya seç | Tabak hazır, makine boş |
| Çikolata sür | Yüzeyi parmakla tara; alternatif dokunma modu | Kaplanan alanın ilerlemesi, parlak sos |
| Meyveleri hazırla | Kesme alanında kısa kaydırmalar; kaba aktar | Dilim sayısı, gevrek ses |
| Malzeme ekle | Seçili siparişin tabanına dokun/sürükle | Görsel katman, tarif kartında tik |
| Süsle/servis | Sos ve ekstraları ekle; doğru müşteriye ver | Puan, ödemeye geçiş veya düzeltme |
## Prototip değerleri (ayarlanabilir)
Hamur dolumu 1,0 sn; elle pişirme 10 sn; ideal pencere 3 sn; çikolata kaplama hedefi %80; meyve kesme 3 hareket; aynı anda en fazla 2 hazırlama tablası. İdeal pencere bittiğinde taban fazla pişmeye başlar. Çiğ/yanmış taban satılmaz; atık işlemiyle yer açılır. Kullanıcı aktif olmayan uygulamaya dönünce oyun kaldığı zaman diliminden devam eder, waffle bu sırada yanmaz.
## Ürün durum makinesi
`EMPTY → BATTER → COOKING → READY → PLATED → TOPPED → SERVED` ; COOKING'den OVERCOOKED, READY'den DISCARDED; çiğ veya hatalı taban yeniden servis edilemez. Makine boşalınca yeni hamur alabilir. Tek nesne iki tablaya kopyalanamaz. Malzeme miktarı ve servis işlemi tek işlem olarak kaydedilir.
## Özgün mekanik
"Usta dokunuşu": ideal pişirme, eksiksiz tarif ve hızlı servisin birlikte sağlanması küçük bahşiş bonusu verir. Geç aşamada makineler tekrar eden işleri üstlenir, bu kalite ve sıra kararları oyuncuda kalır.

---

# 04 | Müşteriler, siparişler ve oyun günü
## Müşteri davranışı
| Tip | Sabır (örnek) | Özellik |
| --- | --- | --- |
| Aceleci öğrenci | 35 sn | Basit sipariş, kısa bekleme |
| Neşeli gezgin | 50 sn | Farklı meyve ve sos tercihleri |
| Müdavim | 60 sn | Tanıdık tarif, orta bahşiş |
| Tatlı tutkunu | 55 sn | Çok malzemeli, yüksek fiyat |
| İkramcı müşteri | 65 sn | Sabırlı, iyi serviste bahşiş |
| İkili sipariş veren | 80 sn | İki ürün; daha geç aşamada |
Müşteri animasyon durumları: giriş, sipariş, bekleme, sabırsızlık, sevinç/hayal kırıklığı, ödeme, çıkış. Özgün diyaloglar kısa ve tekrarı azaltacak havuzdan seçilir.
## Sipariş üretimi
Sipariş; müşteri kimliği, ürün tabanı, malzeme kimlikleri/adetleri, ek ürün, son bekleme süresi, fiyat ve durum alanlarından oluşur. Sadece satın alınmış, çalışır durumdaki istasyonların hazırlayabileceği tarifler üretilir. Şans dağılımı gün ve ekipman kapasitesine göre ayarlanır; art arda aşırı karmaşık sipariş üretilmez.
Sipariş değerlendirme: doğru taban + doğru zorunlu içerikler + bekleme süresi içinde servis. Eksik, yanlış veya fazla malzeme varsa teslim reddedilir; düzeltme mümkünse tabağa döner. Teslim edilen siparişin ödemesi yalnızca bir kez yapılır.
## Gün döngüsü
1. Hazırlık: gün numarası, stoklar, açılan ürünler; oyuncu başlatır.
2. Servis: erken günler 90-120 sn, orta/ileri günler yaklaşık 150-180 sn. Başlangıçta 1-2, ileride en fazla 4 müşteri. Geliştirme/bekleme arasında otomatik duraklatma.
3. Kapanış: yeni müşteri gelmez; mevcut müşteri için kısa tamamlanma penceresi. Gün sonu özeti: satış, bahşiş, kaçan müşteri, israf, toplam altın.
4. Mağaza: kazanılan altın/token harcanır, yeni ekipman bir sonraki gün takılır. Oyuncu devam tuşuna basınca yeni gün.
Başarısız gün ilerlemeyi silmez. Öğrenme ve ekonomi dengesi için düşük kazançla da bir sonraki gün oynanabilir; geriye dönük pratik modu gelir hilesi yaratmayacak şekilde ödülsüz olabilir.

---

# 05 | Ekonomi: altın ve reklam tokeni
## Para birimleri
| Altın | Token |
| --- | --- |
| Sipariş, bahşiş ve görev kazancı | İsteğe bağlı ödüllü reklam; başlangıçta 3 token/reklam önerisi |
| Tüm temel yükseltmeler alınabilir | Aynı yükseltme için alternatif ödeme |
| İnternetsiz kazanılır | Reklam bağlantısı yoksa altın yolu çalışır |
Kilit açma şartı = en erken gün + gerekli öncül ekipman + yeterli altın VEYA yeterli token. Bir ödeme yolu seçilir; ikisi birlikte kesilmez. Kilitli malzeme oyuncuya sipariş olarak gelmez. Mağaza önizlemesinde eski/yeni hız, kapasite veya işlem farkı gösterilir.
## Örnek başlangıç dengesi
| Kalem | Altın | Token |
| --- | --- | --- |
| Başlangıç bakiyesi | 100 | 0 |
| Standart waffle satışı | 45 | - |
| İdeal ve hızlı servis bahşişi | 0-12 | - |
| 2. meyve çeşidi | 250 | 5 |
| Hızlı pişirme | 750 | 15 |
| İkinci makine | 1.200 | 24 |
| Otomatik hamur | 1.800 | 36 |
| Otomatik meyve kesici | 2.500 | 50 |
| İçecek istasyonu | 3.000 | 60 |
| Otomatik paketleme | 6.000 | 120 |
## Denge mantığı
Fiyat = taban fiyatı + zorunlu malzeme primleri + ek ürün; bahşiş = temel fiyat × kalite/hız katsayısı (üst sınır uygulanır). Örnek: 45 altınlık 6 eksiksiz satış + 30 bahşiş = 300 altın. İlk yükseltme 1-2 iyi günde alınabilmeli. Stok ikmali ilk sürümde ücretsiz; oyuncu zamanı ve israfı yönetir, borç/iflas döngüsü yok.
Ödüllü reklam önerisi: oyun günü dışında, belirgin ödülle ve isteğe bağlı; geçici limit 5 tamamlanmış reklam/gerçek gün. İptal, yükleme hatası veya bağlantı kesilmesi ödül vermez. Onaylı reklam tamamlama olayına bağlı tekil ödül. Sunucu olmadan hileyi tamamen önlemek mümkün değildir; token nakde çevrilemez.

---

# 06 | Otomasyon ve ekipman sistemi
## Her istasyonun gelişim modeli
| İstasyon | Manuel | Hızlı / yarı otomatik | Tam otomatik |
| --- | --- | --- | --- |
| Hamur | Elle karıştır/dök | Daha büyük kap, tek dokunuş | Hazır tamponu otomatik doldur |
| Waffle makinesi | Tek göz, elle aç | Hızlı ısı, çift göz | İdeal zamanda otomatik çıkar |
| Meyve | Elle kes, kap doldur | Kesme kısalır | Gerekli stok eşiğinde dilimle |
| Çikolata | Elle yay | Daha geniş fırça | Seçili tabana tek dokunuş |
| Sos | Elle sık | Ölçülü tek basış | Seçili sosu dozla |
| Malzeme kapları | Manuel hazırla | Kap kapasitesi artar | Düşük stokta yenile |
| Paketleme | Kutuyu kapat | Hızlı kapatma | Hazır tabağı kutula |
| İçecek | Karıştır/sık | Çift kapasite | Seçilen tarifte otomatik üret |
| Dondurma | Porsiyon al | Hızlı porsiyon | Seçilen aromayı dozla |
| Servis tablası | Tek tabak | İkinci tabak | Hazır ürün kuyruğu |
| Kasa | Ödemeyi al | Daha hızlı onay | Teslimde otomatik tahsilat |
| Atık alanı | Atığı sürükle | Tek dokunuş | Yanmış tabanı ayır |
## Otomasyonun sınırları
Otomatik makine boş kapasite, yeterli ham madde ve uygun durum yoksa bekler. Tampon dolunca üretim durur. Makine siparişte hangi malzemenin kullanılacağını kendiliğinden seçmez (oyuncu seçim yapar); müşteri teslimi oyuncuda kalır. Oyun açık ve aktif gün dışında üretim, altın veya token oluşmaz.
Her satın alma anında işlev değişir: kapasite/işlem süresi/manuel hareket sayısı. Aynı yükseltme ikinci kez satın alınamaz. Makine çizimleri ve sesleri seviyeye göre değişir. Mağaza, gün ve önceki seviye şartlarını görünür gösterir.
## Veri modeli
`upgrade_id, station_id, level, min_day, prerequisite_ids, gold_cost, token_cost, effects, sprite_set, localization_key`. Geliştirmeler tek JSON/Resource tablosundan beslenir; 60+ geliştirme yayın hedefidir; her istasyonun hız ve kapasite alt yükseltmeleri de sayılır, prototipte 5 tanesi doğrulanır.

---

# 07 | Malzeme ve ürün kataloğu
## Malzeme havuzu (50 hedef)
| Grup | Özgün katalog önerisi |
| --- | --- |
| Hamurlar (5) | Klasik, kakaolu, vanilyalı, Belçika usulü, tarçınlı |
| Çikolata/krema (8) | Sütlü, bitter, beyaz, fındıklı, fıstık, karamel kreması, bisküvi kreması, Hindistan cevizi kreması |
| Meyveler (12) | Çilek, muz, kivi, yaban mersini, mango, ananas, frambuaz, böğürtlen, şeftali, vişne, elma, üzüm |
| Soslar (8) | Çikolata, beyaz çikolata, karamel, çilek, fıstık, bal, vişne, mango |
| Süslemeler (12) | Fındık, fıstık, badem, ceviz, Hindistan cevizi, bisküvi kırığı, kadayıf, renkli şeker, çikolata parçaları, pirinç patlağı, pudra şekeri, mini beze |
| Dondurma (5) | Vanilya, çikolata, çilek, fıstık, mango |
## Ürün türleri (10 hedef)
Klasik waffle; Belçika waffle; bubble waffle; mini waffle; çubuk waffle; dondurmalı waffle; fıstık-kadayıflı waffle; milkshake; kahve; limonata. Tabanlar ayrı makine veya kalıp gerektirebilir; içecekler yardımcı ürün olarak satılır. Yeni tür, benzersiz hazırlama hareketi veya istasyon gerektirmiyorsa yalnızca tarif olarak kalır.
## Tarif yapısı ve örnekler
| Tarif | Gerekenler |
| --- | --- |
| Çilekli klasik | Klasik taban, sütlü çikolata, çilek |
| Muzlu karamel | Klasik taban, muz, karamel sos |
| Meyve şöleni | Klasik taban, beyaz çikolata, kivi, çilek, yaban mersini |
| Fıstık çıtırtısı | Kakaolu/klasik taban, fıstık kreması, kadayıf, bitter sos |
| Bubble dondurma | Bubble taban, vanilyalı dondurma, çilek, sos |
| Milkshake | İçecek istasyonu, seçilen süt/aroma (istasyon reçetesi) |
Tarif kimlikleri ve malzeme miktarları veri tablosunda tutulur; fiziksel stok sayısı sıfırsa istek üretimi, ikmal kapasitesi ve hazırlama süresi dikkate alınır. Koleksiyon paneli açılan tarifleri gösterir; kilitli tariflerin şartı anlaşılır biçimde gösterilir.

---

# 08 | 100 gün ilerleme ve zorluk
## Önerilen erken erişim eşikleri
| Gün aralığı | Yeni açılabilir öğe | Oyun baskısı |
| --- | --- | --- |
| 1-5 | Klasik waffle, başlangıç çikolata/meyveler, yeni meyve | 1-2 müşteri; öğretici |
| 6-10 | Pişirme hızı, ikinci makine | Basit sipariş akışı |
| 11-20 | Yeni çikolata, otomatik hamur | Eşzamanlı pişirme |
| 21-30 | Meyve kesici, ilk içecek istasyonu | İki ürün içeren sipariş |
| 31-40 | Dondurma, otomatik çikolata ve kap dolumu | 3 müşteri; daha kısa boşluk |
| 41-50 | Bubble/çubuk waffle, mini waffle | Birden fazla taban |
| 51-70 | Sos, paketleme, hızlı servis alanı | 3-4 müşteri; karma tarif |
| 71-90 | Gelişmiş pişirme, akıllı kasa | Yüksek hacim, karar yükü |
| 91-100 | Son özel tarifler ve ustalık hedefi | Dengeli en yoğun günler |
| 100+ | Sonsuz ustalık modu | Üst sınır içinde değişken siparişler |
Gün aralıkları satın alma zorunluluğu değil minimum uygunluk önerisidir. Oyuncu yeterli bakiyesi yoksa önceki ekipmanla devam edebilir; oyun sipariş zorluğunu sahip olduğu kapasiteye göre sınırlar. 100. gün hedefi, gerçek zamanlı 100 gün beklemek değil yaklaşık bir oyun günü dizisidir; günde birden çok bölüm oynanabilir.
## Zorluk ayarlayıcısı
Her gün için süre, en fazla müşteri, giriş aralığı, tarif karmaşıklığı ağırlığı ve sabır çarpanı vardır. Otomasyon + stok kapasitesi, beklenen servis hızına bağlanır. Örnek: ilk gün giriş aralığı 20-28 sn; ileride 10-16 sn, 4 müşteri üst sınırı. Sipariş üreticisi, oyuncunun mevcut istasyonlarıyla gerçekçi yapılabilirliği sınar.
## Görevler
3 eksiksiz servis, 5 ideal pişirme, 3 farklı tarif gibi günlük oyun içi görevler; normal altın verir. Görevler ulaşılamayan ürün istemez. Bahşiş ve görev ödülleri günlük özette ayrı gösterilir. Tamamlanan görev ödülü tek kez alınır.

---

# 09 | Sanat, animasyon, ses ve özgünlük
## Varlık üretim listesi
| Grup | İstenen varlıklar |
| --- | --- |
| Arka plan | Duvar, tente, servis penceresi, sokak görünümü, sıcak ışık, ön tezgâh |
| Makineler | Açık/kapalı, boş/dolu, çalışma/durma, her seviyede görünüş ve gölge |
| Malzemeler | Kap içi sprite, kesilmiş/dolu/boş, tabağa konmuş katman, ikon |
| Waffle tabanları | Çiğ/ideal/yanmış; çikolata kaplama maskesi, meyve ve sos katmanları |
| Müşteriler | 25+ özgün siluet; bekleme, mimik ve konuşma, ödeme, ayrılma döngüleri |
| Arayüz | Özgün düğmeler, kartlar, paralar, token bileti, kilit, sayaç, erişilebilir metin |
| Efektler | Buhar, küçük parıltı, kırıntı, madeni para toplama; azaltılabilir titreşim |
Öncelik: ilk prototip için 2 müşteri, 1 makine, 5 malzeme, 1 tabak, 1 arka plan; sonra onaylanan sanat diliyle ayrı sprite setleri. PNG/WebP kaynakları, saydam katmanlar, atlasta uygun boşluklar; animasyon için farklı parçalar ayrı dosya.
## Ses
Özgün kısa müzik döngüsü; hamur dökme, pişirme cızırtısı, kapak, meyve kesme, sos, kasa ve müşteri tepki sesleri. Müzik/efekt/seslendirme ayrı ses kontrolüne sahip. İlk prototip basit özgün efektlerle; 8 dilde yerelleştirilmiş metin önceliklidir, tüm dillerde seslendirme bütçe ve kaliteye göre planlanır.
## Fikri mülkiyet sınırı
Döner Efsanesi'nden yalnızca genel tür mekanikleri ve yayımlanmış oynanışın gözlenebilir ilkeleri ilham kaynağıdır. Kaynak kodu, çıkarılmış oyun varlıkları, karakter, diyalog, müzik, arayüz çizimi, tam geliştirme sırası ve fiyat tablosu kullanılmaz. Teknik APK incelemesi yapılmadı. Her varlık için üretici, kaynak, kullanım hakkı, tarih ve dosya yolu kaydedilir. Geçici "Waffle Ustası" adı mağaza açılışından önce marka/isim uygunluğu açısından kontrol edilir. Tasarım yaklaşımı risk azaltır, hukuki garanti değildir.

---

# 10 | Teknik mimari ve veri güvenliği
## Önerilen ortak Godot yapılandırması
| Alan | Sorumluluk |
| --- | --- |
| scenes/ | MainMenu, Counter, DaySummary, UpgradeShop, Settings, Tutorial |
| scripts/core/ | DayController, GameClock, OrderManager, Inventory, Economy |
| scripts/stations/ | StationBase, Cook, Batter, Fruit, Chocolate, Drinks, Packaging |
| scripts/platform/ | AdsAdapter, PurchaseAdapter, Android/iOS uygulamaları, mock |
| data/ | ingredients, products, recipes, upgrades, day_curve, customers |
| assets/ | backgrounds, sprites, ui, sfx, music, fonts, localization |
| tests/ | Kural testleri, kayıt senaryoları, platform smoke testleri |
| docs/ ve design/ | GDD, değişiklik günlüğü, sanat referansı ve hak kayıtları |
Godot sahneleri üretim nesnelerini görselleştirir; ekonomi, zaman, stok ve tarif kuralları sahne görselinden bağımsız test edilebilir modellerdir. Sinyallerle kullanıcı arayüzü güncellenir. İçerikler sabit sayılar yerine veriden okunur. Android ve iOS farklı derleme/imza ve reklam köprüleri kullanır, temel oyun kuralları ortaktır.
## Kayıt
Yerel `user://` veri dosyası: şema sürümü, gün, altın, token, satın alınmış ekipman, açılan içerik, görev ödülleri, aktif gün/istasyon durumu, ayarlar. Kaydetme: teslimat, satın alma, gün kapanışı, arka plana geçiş. Atomik geçici dosya + yeniden adlandırma + son geçerli yedek. Bozuk kayıt yedekten yüklenir; otomatik sıfırlama yerine oyuncuya seçenek gösterilir. Şema değişimi için migrasyon testi.
Sıfır ücretli sunucu hedefi nedeniyle hesaplar arası otomatik senkronizasyon yok. Kaldırılan uygulamada yerel kayıt kaybolabilir; sonraki sürümde güvenli dışa/içe aktarma değerlendirilebilir. Yerel ekonomi saldırıya dayanıklı finans sistemi olarak tasarlanmaz.
## Performans
Uyumlu 2D render modu ilk tercih. Hedef 60 FPS, düşük cihazlarda kararlı 30 FPS; sprite atlası, nesne havuzu, sınırlı parçacık. Başlatma, bellek, pil ve farklı ekran oranları gerçek cihazlarda ölçülür.

---

# 11 | Gelir, dil ve platform yayın hazırlığı
## Reklam ve satın alma
Ödüllü reklam ilk gelir modeli: kullanıcı token miktarını görerek seçer. Reklam sadece uygun gün aralığı/ödül panelinde; oyun süresi durur. İlk prototipte gerçek reklam yok, mock reklam ile başarı/başarısızlık/iptal testi. Gerçek SDK seçimi Godot uyumluluğu, mağaza kuralları, gizlilik ve hedef yaş değerlendirmesi sonrası yapılır. Ödül yalnız tamamlanma geri bildirimiyle bir kez verilir. Reklam hatası oyunu kilitlemez. İlk sürümde zorunlu geçiş reklamları önerilmiyor.
İsteğe bağlı reklamsız satın alma daha sonra; temel otomasyon ve tarifler gerçek paraya kilitlenmez. Yayın öncesi mağaza test satın alımı ve geri yükleme akışı doğrulanır. Öneri niteliğindedir, kullanıcı onayı ve mağaza politikaları şart.
## Global yerelleştirme
Türkçe, İngilizce, Almanca, Fransızca, İspanyolca, Portekizce, Arapça ve Japonca. İlk prototip TR/EN. Tüm metinler anahtar tablosundan yüklenir; tarif isimleri ve sayı biçimi yerelleştirilir. Arapça sağdan sola menü ve yazı; Japonca karakter desteği ve uygun font hakları test edilir. Gömülü metinli grafiklerden kaçınılır.
## Platform ve yayın
| Android | iOS |
| --- | --- |
| Geliştirme/test APK, imzalı AAB | iPhone/iPad prototip, Xcode derleme, TestFlight |
| Dokunma, geri tuşu, ekran oranı, düşük cihaz | Güvenli alan, yön, arka plan, dokunma |
| Kullanıcının Play geliştirici hesabı | Kullanıcının Apple geliştirici hesabı ve macOS/Xcode ortamı |
Geliştirme motoru ve yerel çalışma ücretsiz hedeflenir; mağaza üyelikleri, iOS derleme ortamı, sertifikalar ve olası servis limitleri ayrı maliyet doğurabilir. Yayın öncesinde güncel mağaza gereklilikleri ve izinler teyit edilir; gerçek çocuk hedef kitlesi seçilirse reklam yaklaşımı ayrıca belirlenir. Gereksiz konum, kişi listesi, kamera, mikrofon izni istenmez. SDK verileri için doğru mağaza beyanı ve gizlilik politikası hazırlanır.

---

# 12 | Kalite kriterleri ve test
## Prototip kabul senaryoları
| Test | Geçme şartı |
| --- | --- |
| Sipariş zinciri | Hamurdan servise eksiksiz 1 waffle; altın bir kez eklenir |
| Pişirme | Çiğ/ideal/yanmış sonuçlar; otomatik seviye doğru durur |
| Yanlış sipariş | Hatalı teslim reddedilir, tekrar ödeme yok |
| Kilitler | Gün/öncül/para şartı eksikse satın alma olmaz |
| Alternatif ödeme | Altın VEYA token seçilir; yalnız seçilen bakiye düşer |
| Malzeme/otomasyon | Makine tamponu doluyken üretim durur; stok negatif olmaz |
| Müşteri ve süre | Sabır biter; müşteri ayrılır; bekleme/arka plan süresi durur |
| Kayıt | Kapat-aç ve uygulama arka planında ilerleme korunur |
| Reklam mock | Tamamlama 1 ödül; hata, iptal ve tekrar callback 0 ek ödül |
| Ekran uyumu | Farklı oranlarda taşma yok, çentikler dışında, tüm hedefler dokunulabilir |
## Yayın kabulü
- Tüm temel akışlar çevrimdışı; açık olmayan ürüne sipariş yok; satın alma sonrası ekipman davranışı gerçekten değişir.
- İlk 10 gün en az iki gerçek cihazda tekrar oynanır. 100 gün ve sonsuz modun üretilebilir siparişleri otomatik simülasyonla sınanır. Ekonomi testinde minimum ilerleme yolu reklam gerektirmez.
- 30 dakikalık oyun oturumunda gözlenen kilitlenme, veri kaybı, hatalı ödeme veya ciddi performans sorunu kalmaz. Farklı cihazlarda FPS/bellek kaydedilir.
- Android imzalı test APK'sı ve gerçek iOS cihaz/TestFlight testi yapılmadan çapraz platform tamamlandı denmez. Lokalizasyon ve reklam gizlilik ayarları cihazda kontrol edilir.
- Sürüm etiketi, değişiklik notu, test raporu, kullanılan varlık hak kayıtları ve elde edilen APK/AAB/iOS derleme kanıtı depoda tutulur; platform sırları depoya yüklenmez.

---

# 13 | Geliştirme yol haritası
| Aşama | Çıktı ve geçiş kapısı |
| --- | --- |
| 0 - Tasarım | GDD, onaylanan görsel, repo ve asset envanteri; kullanıcı onayı |
| 1 - Prototip | 10 gün, temel waffle, 2 müşteri, 5 malzeme, 5 geliştirme, TR/EN, kayıt, Android test APK |
| 2 - Sipariş/otomasyon | 4 müşteri kapasitesi, zaman, ilk otomatik hamur/pişirme/meyve, mağaza, altın/token mock |
| 3 - Ürün havuzu | Yeni tabanlar, içecek, dondurma, 50 malzeme ve özgün tariflerin testli eklenmesi |
| 4 - Denge/atmosfer | 100 gün, 60+ yükseltme, sonsuz mod, müşteri animasyonu, ASMR/ses |
| 5 - Platform/beta | 8 dil, reklam SDK'sı, Android AAB ve iOS TestFlight, performans/gizlilik |
| 6 - Yayın | Mağaza içerikleri, gerçek cihaz ve sürüm testleri, kullanıcı onayı |
## Aşamalı GitHub çalışma kuralı
Özel ve ayrı oyun deposu hedeflenir. Ana dal kararlı sürümler içindir; `phase-01-prototype` benzeri geliştirme dalları, küçük commitler ve PR'lar. CI'da mümkün olan otomatik testler; Android derleme ve macOS erişimi olduğunda iOS derleme. Her aşamada kullanıcıya görsel/işlev demosu, değişiklik listesi, test sonucu ve mevcutsa gerçek test APK'sı gönderilir. Yeni aşamaya geçiş, önceki kabul testleri ve kullanıcı onayıyla.
## Açık kararlar ve riskler
- Son marka adı, yaş derecelendirmesi, reklam sıklığı, ödeme fiyatları ve iOS derleme ortamı henüz kesin değildir.
- 50 malzeme, 60+ geliştirme, 100 gün ve 25+ müşteri yayın hedefidir; ilk prototipin kalitesi içerik miktarından önce gelir.
- 3 token/reklam, 5 reklam/gün, süreler ve fiyatlar örnektir; ilk testten sonra dengelenir.
- Onaylanan tek konsept görseli ayrı animasyon/ses varlıklarına dönüştürülmelidir. Bu iş henüz tamamlanmadı.
- Kullanıcı adına depo oluşturma/erişim ve imzalama işlemleri gerektiğinde kullanıcı yetkisiyle tamamlanır. Hesap parola, erişim tokeni ve imza anahtarları kaynak kodda tutulmaz.
**Sonraki adım:** ayrı GitHub deposuna GDD ve onaylı referansı ekleyip Aşama 1 çalışma dalını oluşturmak; Godot altyapısı ve ilk oynanabilir waffle akışına başlamak.
