# Sarman Paşa: İstanbul Turu

Kasketli sarman kedi Paşa, minderini kaçıran martı Kaptan Rıfkı'nın peşinden İstanbul'un dokuz semtini gezer. Türkçe, internetsiz çalışan mobil oyun.

Oyunun tamamı 3B çizilir (WebGL yoksa aynı oyun 2B çizimle açılır). Her semtin ve taşıtın kendi şehir sesi vardır.

- **Sokaklar:** Kadıköy, Eminönü, Balat, Levent, Taksim, Galata, Sultanahmet, Üsküdar, Ortaköy. Tırman, mırla, eşya devir, yemek aşır, güvercin hoplat, kestir.
- **Kedinin gözünden:** Paşa'nın evi, Levent ofisi, Galata kahvecisi, Sultanahmet halıcısı.
- **Yolculuklar:** vapur (simit kapma), tramvay (çatıda koşu), metro (denge), metrobüs (ayakların arasından geçme).

## Dosyalar
| Yol | İçerik |
|---|---|
| `web/semtler.js` | Semtler, görevler, hikâye metinleri, kasketler (yeni içerik buraya) |
| `web/art.js` | 2B çizimler: cephe dokuları, harita, simgeler, WebGL yoksa yedek görüntü |
| `web/dunya.js` | Sokak motoru: fizik, görevler, semt çizimi |
| `web/uc.js` | 3B görüntü katmanı: sokak, yolculuk ve kapak sahneleri, 3B kedi ve insanlar |
| `web/goz.js` | Kedinin gözünden oynanan odalar (Three.js r160, `web/three.min.js`) |
| `web/yol.js` | Ulaşım oyunları |
| `web/ses.js` | Kodla üretilen müzik, efektler ve şehir sesleri |
| `web/ana.js` | Ekran akışı, kayıt, dokunmatik kumanda |
| `android/` | WebView kabuğu, paket `akin.sarmanpasa`; oyunu `../web` klasöründen alır |

## Komutlar
```bash
cd android && LC_ALL=C.UTF-8 gradle --no-daemon :app:assembleDebug   # APK
node test/akis.js            # telefonda baştan sona dokunuşla akış
node test/sokak-bot.js       # dokuz semt ve dokuz yolculuk
node test/goz-bot.js ev      # 3B odalar: ev | ofis | kahve | hali
```
Kayıt anahtarı `localStorage: sarman-pasa-v1`. Alan eklerken varsayılan değer ver, alan adını değiştirme.
Yazı tipi Baloo 2 (OFL), 3B kütüphane Three.js (MIT). Görsel ve sesler bu depoda kodla üretilir.
