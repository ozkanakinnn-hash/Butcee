---
name: godot-eslestirme-oyunu
description: Godot 4 ile telefon oyunu (özellikle üçlü eşleştirme / bulmaca) kurma. Önce oynanabilir ekran taslağı, sonra ekrandan bağımsız kural motoru, bölüm verisi, zorluğu ölçen otomatik oyuncu, Blender Python ile 3B görsel üretimi, numpy ile ses ve müzik, gerçek dokunuşla uçtan uca test, deneme APK'sı, bölüm ve gelir planı. "Yeni oyun yap", "candy crush gibi", "bölüm ekle", "zorluk ayarla", "oyun görseli/sesi üret" isteklerinde kullan.
---

# Godot ile eşleştirme oyunu (Nazarella kalıbı, Aralık 2026)

Örnek depo: `nazarella`. Mağazaya yükleme için `magaza-yayini` becerisi.

## Sıra (kullanıcı böyle istiyor)
1. Hikâyeyi **sohbette kısa ve komik** anlat; ad öner, beğenilmezse değiştir. App Store'da aynı ad var mı: `itunes.apple.com/search?term=…&country=tr&entity=software`.
2. **Yalnız ana oynanış ekranını** oynanabilir taslak olarak göster (claude.ai tasarım sayfası). Deneme görsellerini, yazı tipi testlerini gönderme; kafa karıştırıyor.
3. Onay gelince depo (`offer_new_repository`), sonra kod. İlk teslim: 10 bölüm + video + telefonda denenecek APK.

## Mimari
- `board.gd` (RefCounted): bütün kurallar. Hamle → adım listesi (`swap, combo, convert, clear, fall, shuffle, fiesta, end`). Ekran yalnız bu listeyi oynatır; test ve otomatik oyuncu aynı motoru kullanır. Her taşın değişmeyen `id`'si olur: "adımları uygula, tahtayla karşılaştır" testi bütün animasyon hatalarını yakalar.
- Güçler: 4'lü sıra → satır/sütun, 2×2 → hedefe uçan, L/T → patlama, 5'li → bir renk. İkililerin hepsi birleşir.
- Bölüm = JSON: harita, renk sayısı, hamle, hedef, isteğe bağlı öğretici dizilim (`?` rastgele).
- Öğretici: yeni kural bölümünde uygun dizilim ver, 1,4 sn sonra el işareti hamleyi göstersin. Uzun anlatım yok; tek cümleyi komik karakter söyler.

## Zorluk
- Otomatik oyuncu (%15 dikkatsiz) bölüm başına 300 oyun; 4 işlemle 10 bölüm yaklaşık 20 sn. Kazanma oranı hedefi: ilk bölümler %97+, 7. bölüm ~%84, 10. bölüm ~%60, 8. bölüm nefes. Kaybedenlerin çoğu %85 üstü ilerlemede kalmalı.
- Gerçek oyuncu daha kötü oynar; TestFlight verisiyle yeniden ayarla.

## Görsel (Blender Python, `pip install bpy`)
- `bpy` ayrı bir venv'de; Cycles CPU, 32 örnek + gürültü giderme: karakter 700 px yaklaşık 25–45 sn. 4 çekirdekte 2–3 işi yan yana çalıştır.
- Cam boncuk: renk geçişli cam malzeme + içte koyu göz + küçük parlak nokta. Gölgeyi PIL ile taşın renginde bulanık olarak göm.
- Karakterin yüz ifadeleri (mutlu, şaşkın, bıkkın) aynı kamerayla ayrı ayrı alınır, oyunda doku değiştirilir; ucuz ve çok etkili. Kuyruk gibi uzantıları inceltip kıvır, küt silindir kötü görünür.
- Geniş ekran için arka planı `sensor_fit='VERTICAL'` ile yanlara genişlet; telefon ve iPad aynı görseli kullanır.

## Ses (numpy + ffmpeg)
- Cam çınlaması: uyumsuz üst tonlar (1, 2.76, 5.4, 8.9) + hızlı sönüm; zincirde beşli dizide yükselen 8 nota. Tel: Karplus-Strong. Müzik: hicaz ezgi, kuyruğu başa ekleyince dikişsiz döngü.

## Godot 4.7 tuzakları
- Değişken yazı tipinde ağırlık: `variation_opentype` anahtarı metin değil `TextServerManager.get_primary_interface().name_to_tag("wght")`; yoksa sessizce ince yazar.
- `canvas_item` gölgelendiricide `COLOR` zaten dokuyu içerir; `texture() * COLOR` rengi iki kez çarpar, ekran koyulaşır.
- `z_index` verilen taşlar açılan kartın üstüne çıkar: karta daha yüksek `z_index` ver.
- `-s betik.gd` içinde autoload adları derlenmez: `root.get_node("Save")` kullan.
- Türkçe için yazı tipinde İ, Ğ, Ş var mı bak (Lilita One, Bagel Fat One, Chango, Titan One'da eksik; Grandstander ve Rubik tam).
- Tahta çerçevesi: hücre başına yuvarlak kutu çizip yalnız dış köşeleri yuvarla, yoksa kenar dalgalı olur.
- Ekran: 780×1688, `expand`; görünen alan hiçbir telefonda bundan küçük olmaz, içeriği ortala, kediyi/altı aşağı kaydır.

## Test ve teslim
- `tests/play.gd`: gerçek fare/dokunma olayıyla oynar, her hamleden sonra ekrandaki taşları tahtayla karşılaştırır, görüntü alır. 750×1334, 540×1200, 768×1024 boyları ayrıca.
- Tanıtım videosu: `xvfb-run godot --write-movie f.avi --fixed-fps 30 …` (ses dahil), ffmpeg ile mp4.
- Deneme APK'sı Gradle'sız: `android_debug.apk` şablonu + build-tools `apksigner` + `editor_settings-4.7.tres` içinde SDK/Java/debug anahtar yolu; yalnız arm64 yaklaşık 32 MB.
- **Gizli depoda GitHub Actions başlamaz** (hesap ödeme sınırı: "job was not started because recent account payments have failed"). Herkese açık depolar ücretsiz. iPhone derlemesi macOS ister; depoyu açmadan önce kullanıcıya sor.

## Gelir
Önce oyunu sevdir: 1–30. bölümlerde para yok. Sonra ödüllü video (+5 hamle, günlük hediye), jeton paketi, reklamsız. Rastgele kutu yok (Apple 3.1.1), can ile kilitleme yok. "Candy", "Crush", "Saga" kelimeleri ve şeker görseli kullanılmaz (Apple 4.1, 5.2.1).

## Ara sıra çıkan hatayı yakalama (Nazarella, Aralık 2026)
- Oynama testi bir kez hata verip ikincide geçiyorsa "geçti" sayma. Çizimsiz hızlı kip yaz: `--headless --fixed-fps 60` ile aynı dokunuşlar 45 sn'de ~200 bölüm oynar, hata çıkan tohumu yazar.
- Sabit kare hızında çıkmayan hata için kare süresini rastgele uzat (`OS.delay_msec`, `Engine.time_scale = 4`): takılan telefonun aynısı. Hata böyle bulundu: 31 bölümde 37 "yer kaymış".
- Sebep: animasyon süresini ayrı saatle (`create_timer`) beklemek. Tween'in bitişini bekle; aynı taşa yeni tween kurarken eskisini `kill()` et; ölçeği o anki değerden değil taban değerden al (ezilme efekti kalıcı olmasın).
- Günlüğü süzerken hata satırını da bastır; yalnız "SON hata=1" görünürse neden kaybolur.
- iOS simülatöründe parmak olmadığından oyun kendini oynar: `SIMCTL_CHILD_AD=...` ortam değişkeni + `scripts/ui/demo.gd`.

## 10 bölümden 100 bölüme (Nazarella, Aralık 2026 — ~1,5 saatte bitti)
- **Önce bütün engellerin kuralı, sonra ekran, sonra bölümler.** On engel üç türe iner: yuvayı kaplayan (mermer, kireç, sandık, patron: içinde boncuk yok, düşen taş arkasından geçer), yolcu (balon, kedi, anahtar: kimliği var, eşleşmez), üste konan (kafes, sis, kül, soluk). Her tür tek kod yolu; `movable(i)` tek karar yeri. "Hepsi bir arada" rastgele oyun testi türlerin birbirini bozmasını yakalar.
- **Hamle ayarı tek geçişte:** otomatik oyuncu sınırsız hamleyle oynar, kaçıncı hamlede kazandığı yazılır, hamle sayısı = hedef kazanma oranının yüzdelik dilimi. 100 bölüm × 60 oyun, 3 işlemle ~1 dk. Kazanınca şenliği atla (`party=false`), ölçüm 3 kat hızlanır.
- Boncuk hedefini de ölçekle: istenen hamle / ölçülen hamle oranıyla 3–5 tur. 4 renkli tahtada zincir çok olur, hedef 60'a fırlar; rahat bölümlerde 5 renk kullan.
- Haritalar elle tasarlanır (`tools/levels/yap.py`, bölüm başına tek satır), hamle ve hedefi araç yazar. Kartta en çok 3 hedef; test bunu denetler.
- Diyar = veri (`journey.gd`: yer adı, tanıtım, bitiş, şaka, bölüm başına kedi sözü). Diyar sonundaki şaka on ayrı küçük animasyon; oyunun en sevilecek kısmı, atlama.
- Arka planlar: aynı zemin ve ışıkla diyarın maketini (diorama) ufka koyup 951×1266, 16 örnek → diyar başına ~75 sn, webp ~70 KB.
- Hata: toplanan son boncuk güç taşına dönüşünce karta uçmuyor, sayaç 1'de kalıyordu. Ekrandaki sayacı da tahtayla karşılaştır, yalnız taşları değil.
- Hata: hazır güç taşı tahtadaki tek hamlenin üstüne konabilir; başlangıç denetimini güçler yerleştikten **sonra** yap.
- `Control` ağaca girmeden `get_viewport_rect()` boş döner: açılışta kart göstereceksen `ready` sinyaline bağla. Yeni `class_name` ekleyince `--import` çalıştır, yoksa "Identifier not declared".
- İngilizce başlıklar daha uzun: `Ui.fit(label, genişlik)` ile küçült, her diyar ekranını İngilizce de gör.
- Uzun testleri böl (`run.gd -- 0/3`), yalnız bakmak için "3 hamle + görüntü" kipi yaz (`play.gd bak 21,45 3`).
- iPhone hattı kodu dal ucundan değil **kayıt numarasından** alsın: yarım iş varken sağlam sürüm denenebilir.
