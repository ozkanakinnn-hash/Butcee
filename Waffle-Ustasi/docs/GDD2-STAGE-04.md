# GDD v2.0 — D: İlerleme, dükkân ve otomasyon

Kapsam: GDD 19–22. C aşamasının servis, güvenlik, sipariş, kamera ve ses ayarları korunur. E aşaması (cihaz, reklam SDK ve yayın) başlamadı.

## Gün sonu
- Net = tahsil edilmiş satış + bahşiş + hedef bonusu − güvenlik gideri − ikram − çalınan altın. Ödenmemiş satış ayrı gösterilir, gelir olmadığı için tekrar düşülmez. İdeal kapanış mevcut tahsil edilmemiş dürüst geliri bir kez toplar.
- `day_ledger` başlangıç altınını takvim eşitlemesinden sonra, kapanış altınını satış günü kapanırken kaydeder. Rapor sonradan alınan ödüllerle değişmez; mevcut altın ayrı sütundur. Bir sonraki güne tek geçiş. Tarihsel şema 1–3 kayıtlarında bilinmeyen açılış/kapanış tutarı uydurulmaz; mevcut gün sonuçları korunur.
- Mağaza, oyun günü dışındadır. Gün sonunda gelir/gider, net, bakiyeler, teslimat, kaçan, israf, memnuniyet ve ödenmemiş tutar görünür. Altın/token miktarları ve katalog fiyatları değişmez.

## Katalog ve tezgâh
- 50 malzeme, 72 geliştirme, 62 tarif korunur. İlk gün beş aktif malzeme, her zaman en çok sekiz. Mağazada seçili yuvalar, kategori filtreleri, açık/kilitli ayrımı, var olan kilitlerin gün ve fiyatı, hazırlanabilen waffle/yan ürün sayacı. Seçili malzemeyi yeni bir malzemeyle atomik olarak değiştir; geçerli waffle bırakmayan değişim reddedilir.
- Siparişler açılan ve aktif olan ürünlerden gelir; takvim değişimi tek uygun mevsimlik waffle tarifini kaldırdıysa yeni gün için önerilen menüye dönülür. Eski açık kayıtlar korunur.
- Ekipman kademeleri yalnız satın alınan geliştirmelerden türetilir. Mevcut özgün çizimler yeniden kullanılır: otomatik mikser ve büyük kap, makine kumanda modülü, hızlı/otomatik meyve kesici, çikolata ve sos pompası, büyük kap desteği, blender/dondurma/paket istasyonu, otomatik atık ünitesi, güvenli/otomatik kasa ve tabla makaraları. İkinci makine ve tabla satın alınmadan görünmez; tezgâhın önceki 5/8 geometrisi korunur, ayrı oda veya yeni dükkân haritası eklenmez.
- Oyuncu ürünü seçip teslim eder. Otomatik yan ürün seçili, gelmiş müşterinin henüz teslim edilmemiş shake/dondurma tarifini tek dokunuşla hazırlar; stok önceden tamamıyla doğrulanır ve tek kere tüketilir. Boş/uyumsuz veya stoksuz işlem hiçbir malzemeyi harcamaz. Otomatik makine kurulmamışsa eski manuel üretim devam eder. Pompa, seçilen sos dozunu gerçek işlemle eşleştirir; eski parmak izi sos yolları korunur. Otomatik paketleme, doğru paket tarifini teslimde kutu olarak hazırlar (önceki işlev korunur).
- İkmal aktif tezgâh malzemelerine öncelik verir, sonra eskiden açılmış kapları yeniler. Otomatik tabla açık waffle ihtiyacını ve boş tabla sayısını kontrol eder; yan ürün bekliyorsa bir boş tabla ayırır. Hamur, pişirme, meyve, ikmal, atık, tahsilat mevcut fiyat ve hızlarda çalışır. Menüde/uygulama duraklatıldığında model ilerlemez. Görsel olay kuyruğu 32 kayıtla sınırlı, geçici ve kayıt yüklemesinde tekrar oynatılmaz.

## Doğrulama
`tests/test_gdd2_progression.gd`: 53 yeni kontrol; önceki 19 Godot test dosyası ve Python ön kontrol regresyonları. `tests/test_ui.gd`: üç ekran oranında net kazanç başlığı/gelir raporu okunabilirlik ve taşma denetimleri. `tools/capture_progression_v2.gd`: birinci gün ve gerçekten satın alınmış gelişmiş ekipmanlarla hazırlanmış ileri gün QA senaryosu, gerçek oyun ekranları, stok ve kapanış hesapları. İleri gün başlangıç bütçesi test verisidir, normal oynanış kazancı iddiası değildir. Cihaz performansı, gerçek reklamlar, üretim imzası veya yeni APK/IPA bu aşamanın kapsamı değildir.
