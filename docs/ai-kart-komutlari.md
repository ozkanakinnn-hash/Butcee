# Özel gün kartları: yapay zekâ görsel komutları (Midnight Blue)

Bu komutlar paylaşılabilir özel gün kartlarının **arka plan görsellerini** ürettirmek içindir.
Kartlardaki yazılar (Türkçe mesaj, Arapça ibare, ayet/hadis, uygulama adı) uygulama tarafından eklenir. Bu yüzden görselde **hiç yazı olmamalı**.

## Nasıl kullanılır
1. Ücretsiz bir görsel aracını aç: ChatGPT (görsel oluşturma), Google Gemini, Microsoft Designer / Bing Image Creator vb.
2. Aşağıdaki **ortak stil** paragrafını ve ardından o günün komutunu birlikte yapıştır.
3. Oran **9:16 dikey** olsun (araç sorarsa "portrait 9:16" / 1080×1920).
4. Kontrol listesi (görsel bunlara uymuyorsa yeniden ürettir):
   - Görselde harf, rakam, Arapça yazı ya da imza yok
   - İnsan, yüz ya da hayvan figürü yok
   - Alt yarı sakin ve koyu (yazı buraya gelecek)
   - Mavi tonlar baskın, süsler renkli ama göz yormuyor
5. Beğendiğin görseli bana gönder; dosya adı fark etmez, hangi gün olduğunu yazman yeterli. Ben kırpar, WebP'ye çevirir ve iki uygulamaya (iOS + Android) yerleştiririm.

## Ortak stil (her komutun başına ekle)
> Vertical 9:16 illustration, premium night scene in deep midnight blue tones (#06152F, #081C3B, #102D55) with soft glowing light blue accents (#55C8FF, #16B9FF). Elegant Ottoman-Islamic aesthetic, cinematic soft lighting, subtle stars, gentle haze. The main scene sits in the TOP 45% of the image; the BOTTOM 55% is a calm, dark, almost empty gradient area for text overlay. Absolutely NO text, NO letters, NO calligraphy, NO numbers, NO watermark, NO people, NO faces, NO animals. High detail, clean, not cluttered.

## Günlere göre komutlar

| Gün | Dosya | Komut (ortak stilden sonra) |
|---|---|---|
| Cuma | `card_bg_cuma` | A grand mosque silhouette with two slender minarets at blue hour, warm golden window lights, a few colorful hanging lanterns (ruby, emerald, amber) at the top edge. |
| Regaip Kandili | `card_bg_regaib` | A quiet mosque courtyard at night, many small oil lamps (kandil) glowing warm amber along the arches, emerald and turquoise lantern accents, peaceful atmosphere. |
| Miraç Kandili | `card_bg_mirac` | A luminous path of soft light rising from a mosque dome into a starry sky, Iznik-tile style turquoise ornaments framing the top corners, sense of ascension. |
| Berat Kandili | `card_bg_berat` | A full moon over a mosque on a hill, glowing kandil lamps in a row, emerald green and gold accents, serene night. |
| Ramazan | `card_bg_ramazan` | A crescent moon above a mosque with a mahya light string between the minarets, colorful Ottoman lanterns (ruby, emerald, amber, turquoise, violet) hanging at the top. |
| Kadir Gecesi | `card_bg_kadir` | A deep starry night sky with a soft beam of light descending onto a mosque, thousands of tiny golden stars, very calm and sacred mood. |
| Ramazan Bayramı | `card_bg_ramazan_bayrami` | A festive mosque scene at dusk, cheerful strings of candy-colored lights (pink, yellow, mint, sky blue, lilac), colorful lanterns, small sparkles, joyful but elegant. |
| Kurban Bayramı | `card_bg_kurban_bayrami` | A mosque by a calm hillside at dawn, soft pastel festive lights and lanterns, golden first light on the horizon, joyful and peaceful (no animals). |
| Hicri Yılbaşı | `card_bg_hicri_yilbasi` | A thin new crescent moon rising over a mosque skyline, a subtle circular geometric Islamic pattern glowing faintly in the sky, sense of a new beginning. |
| Aşure Günü | `card_bg_asure` | A warm, cozy night scene: an ornate copper bowl and pomegranates on a carved wooden table in front of a mosque window, soft amber and ruby accents (no people). |
| Mevlid Kandili | `card_bg_mevlid` | A rose garden in front of a mosque at night, pink and red roses glowing softly, rose-colored and gold lanterns, gentle and loving mood. |

## Teknik not (yerleştirirken)
- Uygulama kartı 1080×1920 çizer; görsel 900 px genişliğe küçültülüp WebP (kalite ~72) yapılır.
- Android: `app/src/main/res/drawable-nodpi/card_bg_*.webp` (eski altın temalı görsellerin yerine) ve `GreetingCards.kt` içindeki `CardStyle` değerleri koyu (gece) stile alınır.
- iOS: aynı görseller `Resources/Images/` altına eklenir; iOS'ta henüz kart ekranı yok, Android'deki ekranın karşılığı yazılacak (Dahası → Özel Gün Kartları, paylaş düğmesi).
