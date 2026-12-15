# Aşama 5 — Oyuncu bağlılığı ve oyun deneyimi (v0.5.0)

15 Aralık 2026. Godot 4.7.2 ile geliştirilen çevrimdışı prototip. Önceki onaylı çizimler, tezgâh, ücretli alarm/zabıta, altın-token ekonomisi, ücretsiz ilerleme ve isteğe bağlı ödüllü reklam kuralları korunmuştur.

## Uygulanan sekiz madde

1. **Müşteri davranışları:** 28 normal profil (ayrıca önceki üç olay karakteri); farklı sabır ve bahşiş katsayıları, basit/klasik/zengin/meyveli/etkinlik tarifi tercihleri. Minik gurme ailesiyle gelir. VIP ve özel müşteri yalnızca mevcut malzeme ve istasyonlarla yapılabilen tarifi alır. Yeni profil davranışları için mevcut portre atlasları tekrar kullanıldı; tüm profiller için ayrı kare kare animasyon yapılmadı.
2. **Kişiselleştirme:** mağaza Dekorasyon sekmesi, 15 seçenek (5 kategoride klasik seçenekler dâhil: duvar, tezgâh, aydınlatma, tabela, süs). Altın/token ile açma ve takma; görsel önizleme ve tezgâh üstünde uygulanma. Sadece görünüm değişir, ücretli güç avantajı yok.
3. **Günlük giriş:** 100 G, 150 G, 2 token, 250 G, 3 token, 400 G, özel altın yıldız tabelası. Tekrar yedinci ödülde tabela zaten varsa 200 G. Bir gün kaçırmak döngüyü sıfırlamaz, her yerel takvim günü bir alım; önceki güne geri alınan tarih ödül vermez.
4. **Görevler:** üç günlük, üç haftalık, beş kalıcı başarım; teslimat, bahşiş, oyun günü, geliştirme, etkinlik ve kusursuz seri hedefleri. Kusursuz sipariş: ilk denemede doğru teslimat ve en az %45 sabır kalması. Hatalı servis ve kaçan müşteri seriyi keser. Tamamlanmış fakat alınmamış süreli görev ödülleri dönem geçişinde hesaba bir kez eklenir. Haftalık takvim Pazartesi-Pazar.
5. **Etkinlikler:** kış (20 Aralık–7 Ocak), sevgi (10–17 Şubat), yaz (20 Haziran–31 Ağustos); altı özgün etkinlik tarifi, 56 kalıcı tarifle toplam 62. Tarifler ilgili sezonda ve gerekli malzemeler açıkken kullanılır; müşteri profillerinin tercihleri olasılıksaldır. Aktif oyun günü başlangıçtaki takvim koşullarını korur.
6. **Ses/animasyon:** özgün prosedürel 8 kısa efekt (karıştırma, dökme, pişirme, hazır bildirimi, malzeme, kasa, hata, hediye), küçük dokunma efekti ve 16 vuruşluk döngü müzik; ayrı ses/müzik anahtarları kayıtlıdır. Müşteri sabır animasyonu, servis parıltısı, malzeme damlacıkları ve mevcut buhar/toast efektleri. Sesler sentezdir; gerçekçi kayıt/ASMR ve fiziksel cihazda dinleme değerlendirmesi henüz yapılmadı.
7. **Kozmetik gelir altyapısı:** envanter, fiyat, kilit ve takma doğrulaması hazır; gerçek para ödemeleri, mağaza ürün kimlikleri veya geliştirici destek paketi satın alma akışı bu prototipte etkin değildir. Reklam ödüllü ve isteğe bağlı kalır.
8. **AdMob ve kalite:** Poing v5.1.0 resmi sürüm arşivi ile Android ve iOS Godot 4.7.2 yerel arşivleri SHA-256 doğrulamasıyla geliştirici ortamına kuruldu; Godot editör içe aktarma ve SDK API/dosya kontrolü geçti. Gerçek Android/iOS cihaz reklam testi yapılmadı. Android dışa aktarım denemesi SDK platform/build-tools ve Godot Android export şablonu eksikliği, ayrıca Java SDK yolunun editörde tanımlanmaması nedeniyle durdu. Linux ortamında iOS Xcode ve imzalama yok. APK/IPA üretilmedi.

## Kaydetme ve güvenlik sınırları

Kayıt şeması 3; eski 1/2 kayıtları yükseltme, bakiye, tabak ve reklam makbuzlarını koruyarak dönüştürülür. Önceden bilinen tamamlanan oyun günü ve geliştirme sayısı aktarılır; bilinmeyen geçmiş satış, kusursuz seri, görev ve ödül verileri uydurulmaz. İşlemler modelde bir kez uygulanır. Yerel takvim/yerel dosya kullanılır, sunucu gerektirmez. Cihaz saatini ileri almak veya kayıt dosyasını düzenlemek tamamen engellenemez. Çevrimdışı kozmetikler gerçek para harcamaları değildir.

## Tekrar üretme ve test

Godot 4.7.2 kullan, proje klasöründeki `project.godot` aç. Mağaza sekmeleri: Geliştirmeler, Ödüller, Dekorasyon, Ayarlar. Gün sonu ekranından görev ödüllerine erişilir. Kullanıcıya özel gerçek reklam kimliği girilmez.

`python tools/install_admob.py --native --enable` pinned editör ve yerel eklenti paketlerini kuruluma uygun ortamda indirebilir ve yerel editör eklentisini etkinleştirebilir. Mevcut editör eklentisine yalnızca yerel paketleri eklemek için `--native-only --enable`. Doğrulanmış ZIP'ler eldeyse `--archive` / `--native-dir` ile kullanılabilir. Üçüncü taraf paketler depo yerine sabitlenmiş kurulum betiğinden elde edilir, temiz proje eklentisiz de açılır. Android/iOS gerçek test reklamı yalnızca debug cihaz yapısında mümkündür.

Test komutları README içindedir. Paket testi yalnızca kurulu SDK varsa çalışır; gerçek ağ reklam isteği oluşturmaz.

## Tamamlanma tahmini

Ağırlıklı yayın planı (tahmin, kesin ölçüm değil): tasarım/altyapı 15/15; temel mekanikler 20/20; ilerleme ve içerik 22/22; reklam altyapısı 9/12 (cihaz gösterimi ve üretim ayarı eksik); oyuncu bağlılığı 12/13 (prototip hazır, cihaz üstünde görsel/ses kalite ve ekonomi dengesi değerlendirmesi eksik); mobil optimizasyon/cihaz testleri 0/13; mağaza/yayın 0/5. Toplam **78/100**. Sonraki aşama: Android/iOS derleme ve performans, gerçek cihaz dokunma, ses ve AdMob debug testleri. Yayın hazırlığı daha sonra yapılacaktır.
