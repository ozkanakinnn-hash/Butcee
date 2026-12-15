# Profesyonel görsel revizyon — 3. aşama: karakter ve güvenlik animasyonları

Kaynak revizyonu: v0.8.0-alpha.3, 15 Aralık 2026. v0.8.0-alpha.2 mutfak, sipariş ve ekonomi altyapısı korunur. Bu aşama özgün karakter grafiği, durum yönetimi ve oyun olaylarına bağlı hareketlerdir. Başka oyunun özgün karakterleri veya görselleri kullanılmamıştır.

## Kaynaklar ve üretim

Yeni özgün, alfa kanallı WebP atlasları, mevcut projenin onaylı çizim stilini referans alan yerleşik görsel üretim aracı ile oluşturuldu. Ayrı pozlar temiz saydam çerçevelere yerleştirildi; baş merkezi ve bel çizgisi hizalandı, aynı karakterin farklı pozları aynı ölçekte korundu.

| Dosya | Çözünürlük | Hücreler |
| --- | --- | --- |
| `assets/art/characters-adult-v083.webp` | 960×1920 | 18: yaşlı kadın, yetişkin erkek, yetişkin kadın; kişi başı 6 |
| `assets/art/characters-young-v083.webp` | 960×1920 | 18: genç erkek, genç kadın, yaşlı erkek; kişi başı 6 |
| `assets/art/characters-security-v083.webp` | 1280×960 | 12: yardım isteyen misafir, ödeme yapmayan müşteri, hırsız, zabıta; kişi başı 3 |

Üretim istemi özeti: Şeffaf arka plan, özgün sıcak 2.5D el boyaması görsel dil, ayırt edilebilir yüz/saç/kıyafet, karakter kimliği ve ölçüleri pozlar arasında korunarak bel üstü kadraj. Normal karakterlerde iki kol-salınımı adımı, sipariş verme/dinlenme, sabırsızlık, yiyecek alma/çiğneme ve teşekkür; güvenlik rollerinde giriş, etkin durum ve çıkış. Gözle görülür marka/yazı, silah, kopya oyun karakteri kullanılmadı. Yaş ve cinsiyet profilleri mevcut ses profilleriyle eşleştirildi. Yardım isteyen kişi ayrı, saygılı bir rol olarak kaldı; ödeme yapmama ve hırsızlık ayrı oyun durumlarıdır.

- `scripts/ui/character_art.gd`: 48 görsel hücrenin kaynak eşlemesi ve çizimi.
- `scripts/ui/character_motion.gd`: görsel durum zamanlaması; bağımsız sipariş kimliği; güvenlik olayları; kayıptan sonra gerçek tutar. Modeli değiştirmez.
- `scripts/ui/playfield.gd`: sipariş, teslim, yanlış teslim, ses, müşteri ayrılışı, alarm, yardım ve zabıta işlemlerine entegrasyon.
- `tests/test_phase8_characters.gd`: atlas, poz ve oyun davranışı testleri.

## Durum döngüsü

- Müşteri: 0,72 sn girişte iki farklı kol-yürüyüş pozu dönüşümlü, uygun yönde yansıtma; sabit sipariş alanına ilerleme. Sipariş görseli ve sabır göstergesi koruma altında. Bekleme sırasında hafif hareket; sabır kırmızıya düştüğünde ayrı sabırsız yüz ve kol pozu. Yanlış teslim 0,90 sn tepki.
- Geçerli ürün: 0,48 sn elden teslim, 0,76 sn yeme/içme animasyonu (gerçek tarif görünümü ve azalan porsiyon), 0,48 sn teşekkür, 0,72 sn çıkış. Paketlenmiş ürün elde taşınır, yenmez ve ısırma sesi çıkmaz. Isırma foley'i ürün ulaştığında bir kez istenir; bağımsız kırmızı sipariş uyarısı ve müşteri ses ayarı korunur.
- Sabır bitmesi: üzgün/sabırsız ifade ardından 1,20 sn çıkış. Başarılı zabıta işlemiyle ayrılan kişi normal hayal kırıklığı sesini çıkarmaz.
- Hırsız: pencere tarafında giriş/etkin/çıkış pozu, geçerli alarmda ışık halkaları, zaman aşımında modelde gerçekten çalınmış altın tutarı. Yardım: giriş/istek/teşekkür. Ödeme riski: sipariş veren ve yeme animasyonu olan ayrı karakter; ödeme olayı sürerken sağ bölgeye geçer, zabıta geldiğinde ayrı görevli pozu. Başarısız, uygunsuz ya da karşılanamayan ücretli işlemler yeni görsel tepki veya yeni harcama oluşturmaz.

Oyun modeli işlemleri hemen yapar; görsel süreler modelde sabır, ücret, gelir, kayıp, kayıt ve otomasyon kurallarını değiştirmez. Müşteri sesleri mevcut altı farklı sentetik Türkçe profili kullanır ve ayarlardan kapatılabilir. Ürün ve sipariş dokunma alanları model mantığıyla korunur. Aynı anda en fazla beş ayrılma animasyonu; düşük/orta/yüksek ayarda mikro hareket farklılaşır.

## Kapsam ve doğrulama

- 28 normal müşteri katalog profili (tarif seçimi, isim, sabır, davranış ve ses) korunur. Bu aşamada 28 farklı tam animasyon seti değil, 6 paylaşılan yaş/cinsiyet görsel karakteri ve 4 özel rolün toplam 48 pozu üretildi. Eski özgün portre atlasları silinmedi.
- Kamera tezgâh arkasını gösterdiğinden hareketler bel üstü 2D pozlar, zamanlama ve kol-salınımı ile gerçekleştirilir. Tam vücut 3D iskelet veya gerçek video hareket yakalama değildir.
- Yeni sayımlı karakter testleri: 123 geçti, 0 başarısız. Tüm regresyon: önceki 702 ve yeni 123 dahil toplam 825 sayımlı kontrol, ek 30 UI ekran/durum kontrolü, motor içe aktarımı ve ana sahne başlatma testi geçti (0 hata). Atlas pikselleri ayrı incelendi; testler Godot 4.7.2 headless modunda çalışır. 3 ekran oranı ve 3 grafik kalitesi, 30/60/120 FPS adımları, ödeme/kayıp, iptal, ses ve geçişler denendi.
- Fiziksel cihazda piksel/görsel kalite, performans, ses oynatma ve yeni Android APK/iOS IPA dışa aktarımı yapılmadı. Mobil paket sürümü değiştirilmedi. Önceki v0.7 paket tarihsel olarak korunur.
