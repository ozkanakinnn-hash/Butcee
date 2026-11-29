---
name: make-ai-bulten
description: Mevcut bir Make (make.com) senaryosuna (Webhook → Google Tablolar → Buffer → X) dokunmadan, ücretsiz Gemini ile telifsiz zamanlanmış haber özeti "akışları" ekleme — hafta içi günde 4 (sabah/öğle/akşam/gece), hafta sonu günde 1, "gelişme yoksa tekrar etme" hafızası (Firestore), aynı olayı gruplama, Make Free işlem kotası. Make, webhook, otomatik X/sosyal medya paylaşımı, AI özet bülteni isteklerinde kullan.
---

# Make + Gemini Akışları — Öğrenilenler (Haber Akışı, 27–28 Kasım 2026)

Referans: `news-aggregator/firebase/functions/src/akis.js`, `test/akis.test.js`, `docs/SOSYAL_PAYLASIM.md` (X akışları).

## Önce mevcut sistemi bul (kullanıcı "zaten var" diyorsa)
- Varsayılan dal eski olabilir. `git log --all -S <anahtar kelime>` ve `git branch -r` ile asıl dalı bul; `DEVAM.md` /
  `DEVIR_NOTU.md` gibi devir notlarını oku (kullanıcı kuralları orada: GitHub'da zamanlanmış iş YOK, deploy Cloud Shell'den).
- Make kayıtlarını ajan göremez (Make bağlantısı yok). Sunucu tarafı kayıtlar için yalnızca okuyan teşhis aracı:
  Actions → "Haber Akışı - Firebase'e Kur" `only_report: true`, ref = asıl dal (`scripts/durum-raporu.js`).
- Anahtarlar (Gemini vb.) depoda değil **Firebase Secret** olarak durur; asla sohbete/dosyaya yazdırma, mevcut
  `defineSecret('GEMINI_API_KEY')` olan fonksiyonun içinde çalıştır.

## Mevcut senaryoyu bozmamak
- Aynı webhook'a **aynı alan adlarıyla** yeni `tur` gönder (`metin` ≤280, `deneme:false`, `baslik`, `zaman`, `haber_id`).
  Senaryo değişmeden paylaşır; isteyen Router'da `tur` ile ayırır.
- Yeni özellik **varsayılan kapalı** (`send_akis`), ayrı deneme anahtarı (`akis_dry_run`) — ortak `dry_run` diğer
  paylaşımları da durdurur.
- Aynı içeriğin iki kez gitmemesi: akışlar açıkken eski bülten kaydı Make'e gitmez (`akis_bulten_birlikte` ile açılır).
- Ek zamanlayıcı açma: 20 dk'lık mevcut işe ekle, "saat geçti + henüz gönderilmedi (`notify_state/akis.last_id`) +
  ≤100 dk" kuralı. Ücretsiz kalır.

## Akış mantığı
- Saatler (TSİ): hafta içi 07:30/12:30/18:30/23:30; Cmt-Paz 20:30. Aralıklar boşluksuz: Cmt cuma 23:30'dan, Paz cmt
  20:30'dan, Pzt sabah paz 20:30'dan.
- Gruplama: projedeki `storyTokens` + `sameStory` (importance.js) — yeniden yazma.
- Gemini: mevcut `generate()`'e `json`, `maxOutputTokens` (8192; düşünen modeller jeton yer), `timeoutMs` (60 sn) eklendi.
  Hata → `last_id` ilerlemez, sonraki turda yeniden dener. Çıktı JSON çitlerden temizlenir.
- Hafıza: `bulletin_topics/{konu_anahtari}` (son_durum, son_paylasim, paylasim_sayisi), 96 saat AI'ya verilir,
  yalnızca webhook başarılıysa yazılır, 14 gün sonra silinir.
- X metni: başlık + sığan maddeler + uygulama bağlantısı (bağlantı 23 karakter sayılır); Buffer tek gönderi → zincir yok.
- Telif: kopya yok, ≤5 ardışık kelime, alıntı yok, uydurma yok; 6 kelimelik kopya `kopya_uyari` olarak kaydedilir.
  Hukuk: masumiyet karinesi, çocuk/mağdur adı yok.

## Maliyet
- Make Free 1.000 işlem/ay; kayıt başına modül sayısı × gönderi. Mevcut günlük sınırı hesapla ve aşacaksa
  kullanıcıya düşürmeyi öner (ör. `make_daily_cap` 12 → 7).
- X API ücretli; Buffer ücretsiz planla X'e gönderim yapılıyor.

## Kullanıcı tercihleri
- Ücretsiz seçenekler; hafta sonu günde tek "Hafta Sonu Akışı"; büyük değişiklikte önce ne yapılacağını anlat.

## Yayın yönetmeni yapısı (29 Kasım 2026)
- Tüm Gemini görevleri tek kimlik + ilkeler (`src/editor.js` preamble) ile; X/akış için resmi haber dili (emoji yok).
- Ücretsiz Gemini: merkezi kota sayacı + öncelik payları + devre kesici; her görevin kural tabanlı yedeği olmalı
  (akışta yedek = atla; ham başlık yayımlama).
- Patron (sahip) Telegram'da haber değil teknik durum ister: istatistik, 🟢🟡🔴 kontroller, çözüm adımı, öneri; acil uyarı
  throttle'lı. Gemini'ye giden teknik veride webhook/jeton maskele.
- Türk resmi kurum siteleri (gov.tr) çoğunlukla RSS sunmuyor ya da yurt dışı IP'leri engelliyor; GitHub runner'dan test
  başarısız olur. Kaynak eklemeden önce mutlaka test et.
- Test dosyalarına gerçek webhook adresi YAZMA (güvenlik denetimi engeller); örnek alan adı kullan.

## Ölçüm: Buffer kişisel API (Faz 4, 29 Kasım 2026)
- Buffer ücretsiz planda **kişisel anahtar** var: publish.buffer.com → Settings → API → "Create a Personal Key" (OAuth "New Client" DEĞİL). Ayda 1.000 istek.
- GraphQL `https://api.buffer.com/graphql`, `Authorization: Bearer <anahtar>`. `posts(input: PostsInput!, first, after)` Relay bağlantısı
  (`edges{node}` + `pageInfo`); `PostsInput{organizationId!, filter, sort}`; `Post.metrics: [PostMetric{type,value,unit}]`,
  tipler: impressions, clicks, reactions, reposts, comments, engagementRate. `assets` dolu → görselli. Metrikler ~günde bir güncellenir.
- Anahtar Secret Manager'da (`firebase functions:secrets:set BUFFER_API_KEY`); şema bilinmiyorsa Cloud Shell'de `__type` introspection
  çalıştırtıp ekran görüntüsünden alan adlarını çıkar (anahtarı sohbete yazdırma). Filtre şeması tutmazsa filtresiz okuyup kodda süz.
- Gönderi türü Buffer'da yok → `social_log` (zaman ±3 dk + bağlantı; Buffer bağlantı kısaltabilir) ile eşleştir.
- Öğrenme yalnızca ipucu (en iyi kategori/saat/tür, grupta ≥3 gönderi), kapatma anahtarı şart.

## Buffer ile doğrudan X paylaşımı (Aşama 5, 29 Kasım 2026)
- `createPost(input: CreatePostInput!)`: channelId, text, schedulingType "automatic", mode "shareNow", needsApproval false
  (ZORUNLU), assets ZORUNLU liste `[{ image: { url, metadata: { altText } } }]` (görsel yoksa `[]`), dizi için
  `metadata.twitter.thread [{text, assets}]`. Yanıt: `... on PostActionSuccess { post { id } } ... on MutationError { message }`.
- Her zaman Make'i yedek tut: Buffer hatasında aynı yükü Make webhook'una gönder; hatayı durum alanına yaz.
- Şemayı tahmin etme: `__type(name:"CreatePostInput"){inputFields{...}}` introspection'ı fonksiyon içinden bir bayrakla
  çalıştırıp sonucu Firestore'a yaz (anahtar Secret Manager'da kalır, sohbete gelmez).
- Firebase deploy sonrası Cloud Scheduler "every N minutes" yeniden çapalanır, tur atlanabilir: deploy komutunun sonuna
  `gcloud scheduler jobs run firebase-schedule-<fonksiyon>-<bölge>` ekle. Cloud Shell npm 12: `npm ci --ignore-scripts`.
