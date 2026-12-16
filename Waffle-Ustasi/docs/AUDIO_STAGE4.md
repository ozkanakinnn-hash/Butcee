# Aşama 4 — Özgün ses ve müzik (v0.9.6 test)
 
- Aynı özgün 32 notalı Waffle Ustası motifi, 100 BPM/19,2 sn döngüler: menü, servis, yoğun servis. Sentezlenmiş özgün bas, tuş, telli çalgı benzeri katmanlar, hafif vurmalı ve stereo yankı; yoğunlukta ritim katmanları değişir.
- 1,25 sn eş-güç çapraz geçiş. Yoğunluğun yükselmesi için 1,5 sn, düşmesi için 3 sn tutulması gerekir. Bekleyen hazır müşteriler, kritik sabır ve aktif demir sayısı kullanılır; ekonomi veya sipariş üretimi değişmez.
- 28 özgün müşteri, 2 dil, her dilde 6 durum: geliş, bekleme, yanlış, memnuniyet, ayrılış, yeniden geliş. 56 sıkıştırılmış banka ve 336 indeksli replik. Başlıklar Stage 3 metinleriyle aynı; konuşma algoritmik (eSpeak NG), gerçek oyuncu kaydı değildir.
- Tek replik kanalı, öncelikli yanlış sipariş ve güvenlik uyarıları, ses üstü müzik kısma, en fazla beş önbellekli ses bankası. İlk gün siparişler yazısız kalır; eski ses tercihleri korunur. Replikleri duymak için Ayarlar > Müşteri replikleri açılmalıdır.
- Mevcut CC0 kayıtlar ve hareket temaslarına bağlı özgün sesler korunur, tekrarlı mutfak temaslarında küçük ses perdesi değişimleri uygulanır.
- Tema şarkısı: yeni Türkçe sözler, mevcut özgün melodinin sentetik vokal düzenlemesi. 38,4 sn, ayarlarda menüden dinlenir. 12 sn sosyal medya kurgusu ayrı MP3 teslimatıdır.
- Bağımsız efekt, müzik, konuşma anahtarları ve seviyeleri; reklam, arka plan ve duraklatma sesleri durdurur. Gerçek fiziksel telefonun hoparlör, kulaklık, ses gecikmesi ve akustik miks testleri ayrı yapılmalıdır.
 
## Şarkı sözleri (özgün)
 
Waffle Ustası, tatlı mola!  
Çilek, muz, çikolata!  
Çırp, pişir, süsle, paylaş!  
İstanbul'da neşe var!  
Sabah dükkân açılır,  
Mis kokular yayılır.  
El emeği, bir gülüş,  
Tadından kalsın hatıra.
 
## Yeniden üretim
 
`python3 tools/generate_audio_stage4.py --output build/audio-stage4` (Python NumPy/SciPy, eSpeak NG ve FFmpeg). Harici ses servisi veya ücretli sunucu yok. Oluşturulan sesler uygulamanın içine gömülüdür, internetsiz çalışır. GitHub Actions yalnızca test için kullanılır. Godot QA testleri içerik, süre, geçiş ve ayar davranışını; sanal pencere render'ları 16:9, 20:9, 4:3 arayüzü kontrol eder.
