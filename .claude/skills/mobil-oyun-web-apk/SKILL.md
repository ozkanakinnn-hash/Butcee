---
name: mobil-oyun-web-apk
description: Tek kod tabanıyla mobil oyun yapma. Canvas ve Three.js ile yazılan oyunu hem bağlantıdan oynanan sayfa hem internetsiz çalışan Android APK olarak çıkarma, bot ile bölümlerin bitirilebildiğini kanıtlama. "Oyun yap", "simülasyon oyunu", "3B oyun", "oynanabilir sürüm" isteklerinde kullan.
---

# Mobil oyun: web çekirdek + Android kabuğu

Örnek proje: `Sarman-Pasa/` (Butcee deposu). Yeni oyunda klasör düzenini oradan kopyala.

## Yapı
- `web/` oyunun kendisi: düz JS dosyaları, derleme adımı yok, dış istek yok. Yazı tipi (woff2) ve `three.min.js` klasörün içinde durur.
- `android/` tek Activity'li WebView kabuğu. `sourceSets.main.assets.srcDirs = ['../../web']`, internet izni yok, `file:///android_asset/index.html` açılır.
- Oyun mantığı ile çizim ayrı durur. Mantık (`dunya.js`, `yol.js`) yalnızca durumu günceller. Çizim katmanı değişebilir: önce 2B, sonra `uc.js` ile 3B. Bu ayrım sayesinde oyun 2B'den 3B'ye fizik koduna dokunmadan geçti.
- Kayıt `localStorage` içinde; yeni alana varsayılan değer ver, alan adını değiştirme.

## 3B katman notları
- 100 oyun birimi = 1 metre, oyun düzlemi z=0. Kaydırmalı mercekle (`makePerspective`) z=0 düzlemi 2B yazı katmanıyla birebir çakışır; balon ve düğme yazıları kaymaz.
- Tüy: aynı gövdeden 6-10 kabuk, `alphaMap` + artan `alphaTest`. Saydamlık sıralaması gerekmez.
- Tek renderer kullan; sahne değişince geometri, malzeme ve dokuları bırak. Malzeme dizi de olabilir (`[].concat(o.material)`), paylaşılan malzemeleri bırakma.
- Kare süresi 25 ms'yi aşarsa önce piksel oranını, sonra gölgeyi düşür.
- `file://` altında resim dosyası WebGL dokusu olamaz; resmi data URI olarak göm.
- Modül içinde `S`, `R`, `E` gibi tek harfli genel yardımcıların adını yeniden kullanma, gölgeler ve "is not a function" verir.

## Ses
Müzik, efekt ve şehir ortamı WebAudio ile kodda üretilir (`ses.js`). Ses ilk dokunuşta başlatılır, uygulama arkaya geçince durdurulur.

## Kanıtlama
- Bot, `requestAnimationFrame` kapatılıp sabit adımla çalıştırılır; dakikalarca süren bölüm saniyeler içinde oynanır. Her görevin, her platformun ve çıkışın ulaşılabilir olduğunu yazdırır.
- Ayrı bir akış denemesi gerçek dokunuşla kapaktan finale gider ve sayfa hatalarını toplar.
- Yazılımsal WebGL yavaştır: denemede `setPixelRatio(.3)` ver.
- Bot ekran kartı hızını ölçmez. Akıcılık gerçek telefonda denenmeden "akıcı" deme.

## Derleme
- `LC_ALL=C.UTF-8 gradle --no-daemon :app:assembleDebug`. Maven Central paket bulamazsa `settings.gradle` içinde `https://maven-central.storage-download.googleapis.com/maven2/` aynasını öne al.
- Debug imzalı APK yalnızca deneme içindir; mağaza için `magaza-yayini` becerisine geç.

## Çalışma sırası
1. Hikâye ve birkaç görselle onay al. Görünüm (gerçekçi mi çizgi film mi, 2B mi 3B mi) kod yazmadan önce netleşsin.
2. Bir bölümü uçtan uca bitir, bağlantıyla telefonda denet, sonra çoğalt.
3. Süre sınırı varsa her aşamada çalışan sürümü kaydet; geri dönmek tek komut olsun.
4. Dışarıdan alınan fotoğraf ve modelde lisansı ve yazar bilgisini kaydet. Wikimedia istekleri sınırlar: tek tek iste, `Retry-After` süresine uy.
