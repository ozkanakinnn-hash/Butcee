# Uygulama ve devir notu | 15 Aralık 2026

## Kaynaklar, kesin kararlar
- Onaylı görsel: `Renkli Waffle Ustası Dükkanı(1).png`; orijinal baytlar korunarak `design/references/waffle-counter-approved.png` adıyla kaydedildi.
- SHA-256: `8dc1d806870ab0fc541d5d735e0dd081c8e1ec386f2f580eb299091519bc74c2`.
- GDD Markdown SHA-256: `83468917627436fade5fbbf53f329f9e1f430c9fe372200949df849472aeffe2`.
- GDD PDF SHA-256: `c980fca07669371776d18e7b4ec9e0a1676cbb0ff84e4e645b0d88616548edb4`.
- Görselde üçüncü para birimi görülse de GDD doğrultusunda yalnızca altın ve reklam tokeni uygulanır.
- Özgün çizgi film estetiği, tek geniş tezgâh, fiziksel hazırlıktan otomasyona geçiş, çevrimdışı altın yolu ve ücretli sunucu kullanmama temel kararlardır. Başka bir oyunun kodu/varlığı kullanılmamıştır.

## Uygulanan
| Sistem | Durum |
|---|---|
| Ekonomi | 100 altın başlangıç; 45+ satış; 0–12 bahşiş; fiyatlar katalogda. İki para biriminden yalnızca seçilen kesilir. |
| Reklam tokeni | Gerçek reklam yok. Günde 5 tamamlanmış mock, tamamlanma başına 3, iptal/tekrar ödülsüz; yerel cihaz tarihine dayanır. |
| Tezgâh | Sol pişirme, geniş orta malzeme alanı, sağ servis; ikinci göz ve tabla yükseltmeyle. Kilitli kaplar gösterilir. |
| Otomasyon | Hızlı pişirme → kapasite artışı; otomatik hamur, ideal noktasında duran otomatik pişirme, otomatik meyve ikmali. Hamur ve stok sınırlı, müşteri seçim ve servis manuel. |
| Tarifler | 6 tarif, 8 malzeme; tarif üretiminde açılmayan malzemeler kullanılmaz. |
| Gün | 1–4 müşteri kapasitesi, 2 profil, sabır, gün sonu, kapanış aralığı; ilerleme kayıt. |
| UI | GDD'nin işlevsel bölgeleri korunur; sıcak renkli geçici kontrol paneli. Onaylı konsept oyunun düz arka planı olarak kullanılmaz. |
| Veri | Yerel JSON, geçici dosya ve önceki geçerli yedek; veri şeması v1. Kullanıcı onayı olmadan bozuk kayıt sıfırlanmaz. |
| Ortak altyapı | Godot 4, yatay görünüm, GL Compatibility, TR/EN, Android/iOS export reçeteleri. |

## Test ve doğrulama
Motor: Godot 4.7.2 stable, headless Linux. Model: 69 başarılı, 0 başarısız. Ekran geometrisi: 16:9, 20:9, 4:3'te mağaza, erken ve genişletilmiş tezgâh olmak üzere 9 kontrol. Ana sahne açılış smoke testi: başarılı. Bunlar cihaz üstü görsel/performans testinin yerine geçmez.

## Bekleyenler
- Sprite, katmanlı müşteri/makine animasyonu, özgün ses ve ASMR; onaylı resimden üretilecek ayrı varlıkların onayı.
- Prototipte dokunma alternatifi uygulandı; basılı tutma, kaydırarak kesme ve çikolata yayma animasyonları henüz yok.
- Tüm 100 günü düzenleyerek dengeleme, 60+ yükseltme, 50+ malzeme, içecek/paketleme ve 8 dil tamamlanmadı. Mevcut gün döngüsü veri/kapasiteye göre tekrar eder.
- Gerçek reklam SDK/mağaza uyumluluğu; yerel token sistemi hileye dayanıklı değildir ve tarih değiştirilebilir. Canlı SDK eklendiğinde doğrulanmış callback ile ödüllendir; mock fonksiyonunu yayın sürümünden çıkar.
- Android/iOS derleme/export templates, cihazlar, SDK/imza araçları mevcut değildi. Reçeteler başlangıç şablonudur; test APK/IPA veya imzalı AAB üretilmedi.
- Şema geçişi ve iç içe kayıt verilerinin daha sıkı doğrulanması, otomatik kalite ve ekran görüntüsü testleri.
- GDD'deki örnek fiyatlar/geçiş günleri, bundle ID ve prototip detayları tasarım hipotezleridir; cihazda ve kullanıcıyla test edilip kesinleştirilecek.
