# Waffle Ustası v0.3.0 — Aşama 3
Tarih: 15 Aralık 2026

## Teslim edilen içerik
- 50 tekil malzeme, 56 tarif (10'dan fazla tarif/ürün ailesi), 72 satın alınabilir geliştirme, 12 işlevsel istasyon kategorisi.
- 25 normal müşteri profili ve üç özgün özel olay karakteri (evsiz misafir, bir ödeme yapmayan dilenci/misafir, hırsız). Ayrıca görevli portresi atlas içinde hazır.
- 100 günlük veri tabanlı süre, sabır profili, müşteri kapasitesi, giriş aralığı, hedef ve olay eğrisi; 101. günden itibaren sonsuz mod. Bu 100 tekil el yapımı bölüm değil, ayrı gün parametreleriyle çalışan ilerleme eğrisidir.
- Altın veya test tokeni ile malzeme ve istasyon açma; reklam zorunlu değildir. 50 malzeme 7 sayfaya yayılır; sipariş seçince Tarif filtresi gerekli içerikleri getirebilir.
- Waffle tabanı, milkshake kabı ve dondurma kasesi (üç ayrı hazırlama yolu), paketleme işlemi, 56 tarif; paketli tarif için paket gerekir. Ürün aileleri çeşitlenmiş olsa da 10 bağımsız üretim minioyunu değildir.
- Yeni yükseltmeler kapasite (hamur 4, stok 5), pişirme 5 sn, meyve kesme 2 hareket, otomatik hamur/meyve/çikolata/sos/kuru malzeme/dondurma/shake ikmali, otomatik paketleme, güvenli kasa, hızlı kasa bahşişi, otomatik yanmış ürünü temizleme, sipariş talebine göre otomatik tabak aktarma, güvenlik indirimi sağlar. Altın bakiyesi eksiye inmez; kilit ve öncül kontrolü vardır.
- Günlük teslimat hedefi ulaşıldığında tek seferlik altın bonusu; gün sonu satış, bahşiş, israf, çalınan altın, ödenmeyen alacak, güvenlik ücreti ve gönüllü yardım görünür.
- Kayıt şeması 2: v1 yerel kaydı bakiyeleri ve ilerlemeyi koruyarak dönüşür. Yeni olay durumları da kaydedilir.

## Özel olaylar (kullanıcının fikri, özgün uygulama)
Bu olaylar kurgusal bireylerdir; evsiz olmak ile hırsızlık eşleştirilmez.

| Olay | Başlangıç | Oyuncu kararı | Sonuç |
|---|---|---|---|
| Hırsız | Gün 7 ve sonrası | 10 sn içinde Alarm; 15 altın (indirimle 8) | Ödeme yalnız uygun olayda, yeterli bakiye varsa alınır; hırsız uzaklaştırılır. Süre dolarsa mevcut kasadan %18, en az 25/en çok 180 altın (mevcut bakiye üst sınırı) çalınır. Güvenli kasa kaybı yarıya indirir. |
| Ödeme yapmayan dilenci / misafir | Gün 12 ve sonrası | Zabıta: 10 altın (indirimle 6) | Servis öncesi çağrı riskli siparişi kaldırabilir. Servis sonrası 8 sn içinde çağrı, fiyatı tek sefer tahsil eder. Müdahale edilmezse yediği ürünün parası alınmaz. |
| Evsiz misafir | Gün 5 ve sonrası | İsteğe bağlı 5 altınlık ikram | İkram yapılırsa memnuniyet +3 (en fazla 100); yapılmazsa misafir ayrılır, kasa kaybı yok. |

Olaylar gün ve kapasiteye bağlı ayrı zamanlayıcı ile sırayla gelebilir, her gün en fazla 1; gün 40 ve sonra 2. Eşzamanlı güvenlik olayı/ödenmemiş sipariş açılmaz. Oyun dışı gerçek ödeme, gerçek zabıta çağrısı, şiddet veya gerçek güvenlik talimatı yok. Bedeller/limitler tasarımcı tarafından prototip dengesi için seçildi; kullanıcı testleriyle değiştirilebilir.

## Yeni görsel dosyalar
Aşama 2'nin özgün referansları korunmuştur. Yeni dosyalar yerleşik görsel üretimiyle önceki kullanıcıya ait atlas tarzına göre oluşturuldu ve ayrı atlas hücreleri olarak oyuna bağlandı.
- `assets/art/toppings-a.png`: 5×5 atlas; frambuaz, böğürtlen, mango, ananas, şeftali, kiraz, elma, armut, üzüm, portakal, limon, Hindistan cevizi, nar, incir, karpuz, çarkıfelek, bitter, fıstık, fındık, vanilya ve kurabiye kremaları, çilek/meyve/çikolata sosları ve bal.
- `assets/art/toppings-machines-b.png`: 5×5 atlas; 17 yeni süsleme/dondurma/shake görseli ve 8 makine grafiği (blender, dondurma, kutu, kasa, kesici, çikolata, sos, atık).
- `assets/art/customers-v3.png`: 5×5 atlas; 21 normal karakter, yardım isteyen evsiz misafir, ödeme yapmayan misafir, hırsız ve görevli.
Görsel üretim prompt seti: önceki kullanıcıya ait parlak özgün mobil waffle oyunu tarzına uyumlu, her hücrede merkezli, 5×5 ayrı nesne, gerçek alfa, metin/logo yok; tezgâh varlıkları metal kap ve 3/4 açı, karakterler özgün ön yarım gövde portreleri; özel misafirler saygın ve şiddetsiz sunulur. Atlas A'nın bazı hücrelerinde yumuşak zemin/gölge görülebilir; görsel cihaz testi bekler.

## Doğrulama
Godot 4.7.2 stable Linux, headless:
- 69 temel model testi; 31 eski etkileşim testi; 9 eski ekran sınırı kontrolü.
- 49 yeni Aşama 3 testi; 103 ilerleme testi (100 gün boyunca reklamsız/alışverişsiz en az bir doğru servis ve kapanıştan sonraki güne geçiş dahil).
- Toplam 261 otomatik kontrol, ayrıca ana sahne açılış smoke testi.
- Tüm 72 yükseltme test parasıyla öncül sırasına göre alınabiliyor; 50 malzeme ve 56 tarif açılabiliyor. Gerçek oyundaki ekonomi ve 100 gün içinde tüm yükseltmeleri edinme süresi henüz kullanıcı testinden geçmedi.
- Mobil SDK/export şablonları yok; Android/iOS paketi ve gerçek cihaz görsel/performance testi yapılmadı. Gerçek reklam adaptörü yok.
