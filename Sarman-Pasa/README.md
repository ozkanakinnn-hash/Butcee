# Sarman Paşa: İstanbul Turu

Kasketli, pos bıyıklı sarman kedi Paşa, minderini kaçıran martı Kaptan Rıfkı'nın peşinden İstanbul'un dokuz semtini gezer. Türkçe, internetsiz çalışan mobil oyun.

- **Sokaklar (2B):** Kadıköy, Eminönü, Balat, Levent, Taksim, Galata, Sultanahmet, Üsküdar, Ortaköy. Tırman, mırla, eşya devir, yemek aşır, güvercin hoplat, kestir.
- **Kedinin gözünden (3B):** Paşa'nın evi, Levent ofisi, Galata kahvecisi, Sultanahmet halıcısı.
- **Yolculuklar:** vapur (simit kapma), tramvay (çatıda koşu), metro (denge), metrobüs (ayakların arasından geçme).

## Dosyalar
| Yol | İçerik |
|---|---|
| `web/semtler.js` | Semtler, görevler, hikâye metinleri, kasketler (yeni içerik buraya) |
| `web/art.js` | Bütün 2B çizimler: kedi, insanlar, yapılar |
| `web/dunya.js` | Sokak motoru: fizik, görevler, semt çizimi |
| `web/goz.js` | 3B bölümler (Three.js r160, `web/three.min.js`) |
| `web/yol.js` | Ulaşım oyunları |
| `web/ses.js` | Kodla üretilen müzik ve efektler |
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
