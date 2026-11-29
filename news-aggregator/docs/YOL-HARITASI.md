# Yol haritası — Yapay Zekâ Destekli Haber Merkezi

29 Kasım 2026. Kullanıcının "Otonom Haber Merkezi" öneri notunun mevcut sistemle karşılaştırması ve aşamalı plan.
Kural: her aşama ayrı onayla başlar, test + deploy + 1–2 hafta gözlemden sonra bir sonrakine geçilir.
Hiçbir aşama mevcut çalışan akışı (RSS → Firestore → bildirim / Make → Buffer → X / Telegram kanalı) kapatmaz.

## 1. Mevcut durum: notun ne kadarı zaten var?

| Notdaki istek | Durum | Nerede |
|---|---|---|
| Haber metnini güvenilmeyen veri sayma, talimat enjeksiyonu kalkanı | ✅ Var | `src/guard.js` (sanitize, DATA_RULE) |
| Eski haberin yeni gibi sunulmasını engelleme | ✅ Var | `guard.js` eski tarih denetimi |
| Kaynak güvenilirliği | ✅ Var (3 seviye) | `src/trust.js`, `app_meta/ai.guven` |
| Aynı haberin kopyalarını birleştirme | ✅ Var (kök kelime) / ⚠️ anlamsal değil | `mergeStories` (notify.js) |
| Son dakika tespiti, önem seviyesi | ✅ Var (seviye 1–4) / ❌ 0–100 puan yok | `src/scoring.js`, `ai-notify.js` |
| Çelişki işareti | ✅ Var (rakam çelişkisi) | `trust.js conflicts` |
| Gündem hızı (yükselen haber) | ✅ Var | `trust.js velocity` |
| Tek kaynaklı iddiayı yayınlamama, doğrulama kuyruğu | ✅ Var | `verify_queue`, patron raporu |
| Yanlış kategori tespiti | ✅ Var | `topic-filter.js`, `kategori-denetim.js`, patron raporu |
| RSS kaynak sağlığı raporu | ✅ Var | patron raporu teknik kontroller |
| Akıllı bildirim (kritik/önemli/sessiz, tekrar önleme, günlük sınır) | ✅ Var | `notify.js`, `ai-notify.js`, `scoring.shouldRenotify` |
| X için özgün başlık | ✅ Var | `ai-x.js` `x_baslik` |
| Sabah/öğle/akşam/gece X akışları (bülten) | ✅ Var | `akis.js` |
| Günlük gündem analizi | ✅ Var (16:00, 3 madde) | `analiz.js` |
| Anket önerisi | ✅ Var (pazartesi, elle) | patron raporu |
| Telifsiz görsel | ✅ Var (kendi kartımız; arşiv fotoğrafı riski yok) | `kart.js` |
| Telegram yönetim: rapor + acil uyarı | ✅ Var (tek yönlü) / ❌ komut ve onay yok | `rapor.js` |
| Haftalık X performansı + sınırlı öğrenme | ✅ Yeni (Faz 4, deneme bekliyor) | `performans.js` |
| Yapay zekâ maliyet koruması (günlük sınır, öncelik, devre kesici, karar önbelleği) | ✅ Var | `gemini.js`, `ai_decisions` (24 sa) |
| Kayıt (audit) | ✅ Var (7 gün) | `editor_log`, `social_log` |
| **Telegram'dan onay / ret / komut** | ❌ Yok | — |
| **0–100 önem puanı + ayrı doğruluk puanı** | ❌ Yok | — |
| **X haber dizisi (thread)** | ❌ Yok | — |
| **Günlük "Top 10 + takip edilecekler" gündem raporu** | ⚠️ Kısmen (analiz 3 madde) | — |
| **Takipçi değişimi** | ❌ Yok (Buffer API'de alan doğrulanmadı) | — |
| **Haftalık strateji önerisi** | ⚠️ Kısmen (yalnız istatistik + ipucu) | — |
| **Anlamsal kopya/gelişme eşleştirme** | ❌ Yok | — |
| **Uygulamada Gündem sekmesini editörün doldurması** | ❌ Yok (uygulama güncellemesi) | `docs/play-store/sonraki-surum.md` |

Sonuç: notun yaklaşık üçte ikisi zaten çalışıyor. Eksikler ağırlıkla **Telegram'dan yönetim/onay**, **puanların
görünür hâle gelmesi**, **içerik çeşitliliği** ve **uygulama tarafı**.

## 2. Nota göre değiştirmeyi önerdiğim iki nokta

1. **"İlk aşamada bütün paylaşımlar onaydan geçsin"** → Önerim: yalnızca **Seviye 2** (siyaset, büyük ekonomi kararı,
   çelişki, tek kaynak, kamu güvenliği) onaya gitsin. Bugün otomatik giden rutin haberler korumalarla zaten güvenli; hepsini
   onaya bağlamak son dakika hızını öldürür (gece/meşgulken hiçbir şey çıkmaz) ve günde 10+ onay mesajı demek.
2. **"X API entegrasyonu"** → Önerim: X API'ye geçmeyelim. X API ücretli/kısıtlı ve fiyatı sık değişiyor (güncel durumu
   bu ortamdan doğrulayamadım). Bunun yerine zaten anahtarı olan **Buffer API** ile doğrudan paylaşım: ücretsiz, Make'in
   gönderi başına 3 işlemini harcamaz (aylık 1.000 → çok daha fazla gönderi). Make yedek olarak kalır.

## 3. Aşamalar (her biri 1 oturumluk iş)

Maliyet sütunu: **₺0** = mevcut ücretsiz kotalar içinde. Gemini ücretsiz sürüm: günlük sınır `app_meta/ai.daily_limit` (400).

### Aşama 1 — Ölçümü oturt (şu an) ✅ kod hazır
- Faz 4 performans raporunun ilk gerçek çalışması, 2–3 hafta veri birikmesi. Diğer kararlar bu veriye dayanacak.
- Maliyet: ₺0 (Buffer API ayda ~10 istek).

### Aşama 2 — Önem puanı 0–100 ve ayrı doğruluk puanı ✅ kod hazır (29 Kasım, `src/puan.js`)
- Ne: mevcut seviye (1–4), kaynak sayısı, güven, gündem hızı ve AI kararından **önem puanı** (0–100); kaynak güveni,
  bağımsız yayıncı sayısı, çelişki ve eski tarih denetiminden **doğruluk/güven puanı** (0–100). İkisi ayrı tutulur
  ("çok sitede çıktı = doğru" sayılmaz: aynı ajansı kopyalayan siteler tek kaynak sayılır).
- Puanlar hikâyeye yazılır; patron raporunda ve X/bildirim kararlarında görünür. Yeni AI çağrısı yok.
- Dosyalar: `scoring.js`, `trust.js`, `notify.js` (hikâye alanları), `rapor.js`. Koleksiyon: `notify_state/news.stories`.
- Maliyet: ₺0. Risk: düşük (yalnız ek alan; karar mantığı değişmez, önce gözlem).

### Aşama 3 — Telegram yönetim paneli (komutlar) ✅ kod hazır (29 Kasım, `src/panel.js`, kurulum `panel_kur=true`)
- Ne: Telegram botuna komutlar: `/durum` (teknik kontroller), `/rapor`, `/gundem`, `/kaynaklar` (bozuk RSS),
  `/performans`, `/x_ac` `/x_kapat`, `/akis_ac` `/akis_kapat`, `/kuyruk` (doğrulama bekleyenler).
- Güvenlik: yalnızca `owner_chat_id` + Telegram webhook gizli başlığı (`secret_token`); diğer herkes yok sayılır;
  her komut `admin_log`'a yazılır.
- Dosyalar: yeni `src/panel.js`, `index.js` (yeni HTTPS fonksiyonu `telegramWebhook`), kurulumda bir kez `setWebhook`.
- Maliyet: ₺0 (Cloud Functions ücretsiz çağrı kotası). Kanal botu ile aynı bot; kanal paylaşımı etkilenmez.

### Aşama 4 — Seviye 2 haberler için Telegram onayı ✅ kod hazır (29 Kasım, `src/onay.js`)
- Ne: X adayı Seviye 2 ise doğrudan gitmez; Telegram'a taslak gelir: metin + kart önizleme + kaynaklar + puanlar,
  düğmeler **Onayla / Reddet / Başlığı düzelt**. 60 dk içinde cevap yoksa düşer (haber bayatlamasın).
- Idempotency: `x_onay/{haber_id}` belgesi, durum geçişi transaction ile (bekliyor → onaylandı → gönderildi); aynı düğmeye
  iki kez basılsa da tek gönderi.
- Dosyalar: `make.js` (yönlendirme), yeni `src/onay.js`, `panel.js`. Koleksiyon: `x_onay`.
- Maliyet: ₺0. Ayar: `onay_seviyesi` (kapalı / yalnız Seviye 2 / tümü).

### Aşama 5 — Buffer API ile doğrudan paylaşım (Make yedekte) ✅ kod hazır (`src/x-gonder.js`)
- Ne: X gönderisini Make yerine Buffer API ile oluştur (önce deneme modunda paralel). Make kredisi sorunu biter;
  hata/tekrar kontrolü bizim kodda olur. Önce Buffer'ın gönderi oluşturma ve dizi (thread) desteği doğrulanır.
- Dosyalar: yeni `src/buffer.js`, `make.js`/`akis.js` (gönderici seçimi). Ayar: `gonderici=make|buffer`.
- Maliyet: ₺0 (Buffer ücretsiz: ayda 1.000 API isteği, kuyrukta en fazla 10 gönderi — "hemen paylaş" kullanılır).

### Aşama 6 — Günlük gündem raporu (Top 10) ✅ kod hazır (`src/gundem-rapor.js`)
- Ne: günde 1 (ör. 19:00) Telegram'a: günün en önemli 10 gelişmesi (önem puanı), en hızlı yükselenler, takip edilecekler
  (gelişme bekleyen hikâyeler), kaynak çelişkileri, X için önerilen 3 içerik. Gerçek veri yoksa "veri yok" yazar.
- Dosyalar: `analiz.js` genişletme veya yeni `src/gundem-rapor.js`. Gemini: günde 1 çağrı.
- Maliyet: ₺0.

### Aşama 7 — İçerik çeşitliliği (X) ✅ kod hazır (dizi: make.js/x-gonder.js, kategori etiketi: akis.js)
- Haber dizisi: önemli + çok kaynaklı gelişmede 3–4 paylaşımlık dizi (Aşama 5'te dizi desteği doğrulanırsa; yoksa
  Telegram'a "elle paylaş" taslağı).
- Akışlarda kategori başlıkları (Türkiye, Dünya, Ekonomi, Spor, Teknoloji…).
- Anket ve "günün 3 gelişmesi" taslakları Telegram onayına.
- Maliyet: Gemini günde +2–5 çağrı; Buffer istekleri kota içinde.

### Aşama 8 — Uygulama tarafı (uygulama güncellemesi: 1.0.5) ✅ kod hazır (sunucu app_config/gundem + news_repository.dart; mağaza sürümü bekliyor)
- Gündem sekmesini editör seçimi doldurur, önem puanına göre sıralama, "Takip edilen gelişme" etiketi.
- Sunucu tarafı (bozuk kaynak, kategori, tekrar) zaten var; burada yalnızca ekran.
- Maliyet: ₺0; mağaza incelemesi süresi (App Store 1–3 gün).

### Aşama 9 — Haftalık strateji + kontrollü otonomi ✅ kod hazır (performans.js stratejiText, onay.js otomatik)
- Haftalık performans raporuna Gemini "gelecek hafta stratejisi" (veriye dayalı 3 öneri; doğruluk/tarafsızlık kuralı sabit).
- Onay geçmişi: bir kategori 2 hafta boyunca %90+ değiştirilmeden onaylandıysa Telegram'da "Bu türü otomatiğe al?" sorusu;
  karar her zaman sizde. Seviye 3 (engel) kuralları hiçbir zaman otomatiğe alınmaz.
- Anlamsal kopya/gelişme eşleştirme (ücretsiz gömme modeli kotası doğrulanırsa).

## 4. Yapılmayacaklar / sınırlar
- Kaynaksız iddia, doğrulanamayan bilgi, eski görsel: otomatik yayın yok (zaten engelli).
- Yayıncı fotoğrafı kullanılmaz (telif); yalnızca kendi kartımız.
- API erişimi olmayan metrik (ör. takipçi sayısı) varmış gibi raporlanmaz.
- Etkileşim için kışkırtıcı başlık yok; öğrenme yalnızca ipucu.

## 5. Önerilen sıra ve takvim (esnek)
1. Aşama 1 — bu hafta (gözlem)
2. Aşama 2 + 3 — sonraki hafta (ikisi de düşük risk, birbirini besler)
3. Aşama 4 — panel oturduktan sonra
4. Aşama 5 — Make kredisi sıkışırsa öne alınabilir
5. Aşama 6, 7 — Aralık ortası
6. Aşama 8 — bir sonraki uygulama sürümüyle
7. Aşama 9 — en az 1 ay veri ve onay geçmişinden sonra
