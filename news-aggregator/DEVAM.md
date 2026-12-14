# Haber Akışı — devir notu (yeni sohbet buradan devam etsin)

Yeni sohbete şunu yaz: **"news-aggregator/DEVAM.md dosyasını oku ve oradan devam edelim."**

Son güncelleme: 2 Aralık 2026. ⚠️ §5 başındaki 🔔 HATIRLAT maddesini kullanıcıya hatırlat.

---

## 1. Proje nedir, nerede

| | |
|---|---|
| Uygulama | Flutter — `news-aggregator/flutter_app` |
| Paket adı | **`akinai.app1`** (değiştirilemez; sonraki uygulamalar `akinai.app2`, `akinai.app3`…) |
| Uygulama adı | Haber Akışı |
| Firebase projesi | `haber-68a3c` (Blaze), bölge `europe-west1` |
| Sunucu kodu | `news-aggregator/firebase/functions` (Node.js 22) |
| Kod deposu | Bitbucket **`ozkan45/haber-akisi`** (dal `main`, uygulama `haberler/` klasöründe) |
| Yedek depo | GitHub `ozkanakinnn-hash/Butcee`, dal **`claude/haber-akisi-2026-11`** (16 Kas 2026'da açıldı). ⚠️ Oradaki eski `ccr-*` dallarının geçmişi buradan **bağımsız**; o dallara zorla gönderme yapma. |
| Yasal site | https://haber-68a3c.web.app (Firebase Hosting, `firebase/hosting/public`) |
| Beceri notları | `.claude/skills/flutter-firebase-app/SKILL.md` — öğrenilen dersler, kullanıcı tercihleri |

**Zamanlanmış işler (Cloud Functions):** `fetchRssFeeds` (20 dk), `cleanupOldArticles` (04:00),
`footballTick` (1 dk). Gizli anahtarlar: `HIGHLIGHTLY_API_KEY`, `FOOTBALL_API_KEY`.
⚠️ GitHub Actions'ta **zamanlanmış görev çalıştırma** (hesap bir kez askıya alındı).

---

## 2. Bu kapta olan, depoda OLMAYAN dosyalar
Yeni bir oturumda bunlar yok; kullanıcıdan istenmeli:

| Dosya | Ne için | Nereden |
|---|---|---|
| `flutter_app/android/app/google-services.json` | Firebase bağlantısı (derleme) | Firebase Console → Proje ayarları → `akinai.app1` |
| `flutter_app/android/akinai-app1-upload.jks` + `android/key.properties` | Play yükleme imzası | Kullanıcıda: **akinai-app1-yukleme-anahtari.zip** |

Yükleme anahtarı parmak izi (SHA-256):
`B6:1C:F6:EC:EF:EB:D2:37:B3:ED:2B:44:7A:E1:27:50:2D:B0:DD:60:0F:5D:33:52:87:EB:43:9E:BE:3B:53:76`

---

## 3. Nasıl çalışılır (bu ortamda denenmiş)

```bash
export PATH=<scratchpad>/flutter/flutter/bin:$PATH     # Flutter 3.47.9

# Uygulama
cd news-aggregator/flutter_app
flutter analyze && flutter test                        # 31 test
flutter build apk --release --split-per-abi --target-platform android-arm64 --build-number=NN
flutter build appbundle --release                      # Play için (sürüm kodu 100'den devam)

# Sunucu
cd news-aggregator/firebase/functions
npx -y firebase-tools@15 emulators:exec --only firestore --project demo-haber "npm test"   # 83 test

# Depoya gönderme (GitHub yerine Bitbucket)
news-aggregator/tool/push-haberler.sh "mesaj"
```

**Kullanıcı sunucuyu Cloud Shell'den yüklüyor.** Paket: `git archive --format=zip -o Haber-Akisi-kodNN.zip HEAD news-aggregator`
```
cd ~ && rm -rf haber && unzip -o "Haber-Akisi-kodNN.zip" -d haber && cd haber/news-aggregator/firebase \
  && (cd functions && npm ci --omit=dev) \
  && npx -y firebase-tools@15 deploy --only functions,firestore,hosting --project haber-68a3c
```

---

## 4. Durum: ne bitti

**Yayın öncesi temizlik**
- Investing.com kaynakları kaldırıldı (ticari yeniden yayın yasak); mevcut kurulumda bir kerelik kapanıyor.
- Piyasa paneli: döviz **TCMB** gösterge kurlarından; BIST 100 ve Brent kaldırıldı (lisans); "yatırım tavsiyesi değildir" notu.
- MET Norway atfı (CC BY 4.0) görünür; hava durumu konumu ≈1 km'ye yuvarlanıyor.
- Yasal sayfalar yayında: `/gizlilik`, `/privacy`, `/kvkk`, `/kullanim-kosullari`, `/kunye` (Özkan Akın, haberakisinfo@gmail.com, +90 540 511 55 70, Saruhanlı / Manisa).
- Crashlytics + App Check (Play Integrity) eklendi. ⚠️ App Check "Zorunlu kıl" **henüz açılmayacak** (Play'den dağıtım başlayınca).

**Marka**
- Logo: lacivert + kırmızı canlı nokta (`docs/brand/logo.svg`, `play-ikon-512.png`); uygulama paleti lacivert
  (#0B1F3A / vurgu #16345F, koyu temada #7FA6E3), kırmızı (#D62828) yalnızca son dakika/canlı.

**Bildirimler — "az ama önemli"**
- Önem = aynı olayı veren farklı yayıncı sayısı (3+); kritik haberler (deprem/afet/savaş) tek kaynakla gider.
- Tıklama tuzağı/magazin başlıkları bildirime girmez.
- 3 seviye: Sadece önemli / **Dengeli (varsayılan)** / Tümü + günde 3 bülten (08:30, 13:00, 19:00).
- Bildirimde "Daha az bildirim" düğmesi; gece 00:00–08:00 sessiz.

**Canlı skor paneli (kullanıcı onaylı tasarım)**
- Kilit ekranında görünür; aşağı kaydırınca zaman çizelgesi: goller, sarı/kırmızı kartlar, "İLK YARI" ayırıcısı.
- Dakika futbol biçiminde ("62'", "45+2'"), telefonda her dakika ilerler.
- Sesler: gol → telefonun sesi; **başlama, devre arası, maç sonu, kırmızı kart → düdük** (5g, `res/raw/whistle_kickoff.ogg`);
  sarı kart sessiz. Ayrı bildirim kartı YOK — panelin kendisi sesli uyarır (panel kapalıysa normal bildirim).
- Türkiye milli maçları: futbol ilgisi seçili + panel açık herkese (`national_tr`); bayraklar 🇹🇷 🇧🇪; penaltılar yalnızca panelde.
- Maçtan 10 dk önce panel başlama saatiyle gelir.

**Play Store hazırlığı** — `docs/play-store/`
- `YUKLEME_REHBERI.md` (tüm form cevapları, veri güvenliği tablosu, 12 testçi × 14 gün süreci)
- `magaza-girisi.md` (TR/EN metinler, karakter sınırları içinde)
- `one-cikan-gorsel-1024x500.png`, `brand/play-ikon-512.png`
- `tanitim-gorselleri/` — 7 adet 1080×1920, **uygulamanın gerçek ekranlarından** üretildi
  (`flutter_app/tool/promo/capture.dart` + `yakala.sh` + `olustur.js`; yöntem `BENIOKU.md`'de)
- **AAB hazır:** sürüm 1.0.0+100, yükleme anahtarıyla imzalı (kullanıcıda `Haber-Akisi-1.0.0-play.aab`).

---

## 5. Durum: ne bekliyor

### 🔔 HATIRLAT — Planlanan iş: Yerel haberler (kullanıcı 27 Kasım'da erteledi)
Kullanıcı "şimdilik kalsın, ileride yapacağız, hatırlat" dedi. **Bir sonraki planlama/yeni iş konuşmasında kullanıcıya
bunu hatırlat ve onay iste** (onaysız başlama). Önerilen tasarım (kullanıcıya sunuldu):
- **Sunucu:** `src/cities.js` → başlık/özette 81 il (+ ekli hâller: "İzmir'de", "Ankara'nın") tespiti, haberlere `cities: [...]`;
  belirsiz iller (Ordu, Aydın, Van, Batman…) yalnızca kesin kalıpla ("Ordu'da", "Van Gölü"). Kaynağa Firestore'dan
  `city: "izmir"` yazılırsa tüm haberleri o ile sayılır (yerel gazeteler güncellemesiz eklenir). Bülten belgesine
  `by_city` (son 14 saat, il başına en çok kaynaklı ≤3 haber). Dizin: `cities` array-contains + `published_at` desc.
- **Uygulama:** "Yerel" ilgi alanı (sekme = kullanıcının ilinin haberleri). İl: konum izni varsa hava servisinin bulduğu
  ilden (`administrativeArea`), yoksa Ayarlar'dan elle seçim (önerildi, kullanıcı cevabı bekleniyor). Gündem ekranında
  "Öne çıkanlar"dan sonra **"İZMİR'DEN"** bölümü (o ilde haber yoksa görünmez).
- Açık soru: konum izni yoksa elle il seçimi olsun mu? (öneri: evet)

### ✅ ŞU ANKİ DURUM — 27 Kasım 2026 gece (oturum session_01Q1LBDkPx3yja1bEy3kGg36)
**Çalışma dalı bu dal (`claude/haber-akisi-2026-11`).** Bağımsız `ccr-e3d7c6b8-cccl41` dalı artık kullanılmıyor.
Kullanıcı bu dala push için izin verdi. GitHub'ın VARSAYILAN dalı `claude/taslak-uygulamasi-vn0y2s` (eski kod).

**Yayın durumu**
- **Android 1.0.4 (kod 200)** Play'de *Dahili test*'te. Kapalı test (alpha) hâlâ 1.0.3/123 ve **0 test kullanıcısı** →
  12 kullanıcı × 14 gün şartı başlamadı, üretim/açık test kilitli. Kullanıcı Play'den değil APK'dan kurmuştu → Play
  "Güncelle" göstermez; kaldırıp dahili test katılım bağlantısıyla kurması söylendi. Sonraki kod **201**.
- **iOS 1.0.4 (yapı 12)** 27 Kas 22:27 TR **incelemeye gönderildi** (WAITING_FOR_REVIEW; 1.0.0 kaydı DEVELOPER_REJECTED idi,
  numarası 1.0.4 yapıldı). iOS AdMob kimlikleri GitHub'da yok → iOS'ta reklam yok.
- **Sonraki sürüme birikenler:** `docs/play-store/sonraki-surum.md` (şimdilik uçtan uca ekran düzeltmesi, commit effdfca).

**Sunucu (Firebase, kullanıcı Cloud Shell'den deploy etti — 27 Kas ~22:20 TR, doğrulandı)**
- Çalışan: fetchRssFeeds (20 dk), briefingTick/briefingTickLate (bülten güvencesi), footballTick (Highlightly),
  earthquakeTick, cleanupOldArticles. AI özeti (Gemini `gemini-flash-latest`) çalışıyor; Make (`make.js`) çalışıyor
  (`notify_state/make`). Telegram akışı ayrı.
- Projede depoda OLMAYAN iki fonksiyon var: `haberIsleVePaylas` (25 Kas) ve `notifyBreakingNews` (19 Kas), ikisi de
  `articles/{id}` oluşturulunca tetikleniyor. Deploy'da silme sorusuna **N** denildi. Çift son dakika olursa bunlar şüpheli.
- **GitHub zamanlanmış iş akışları kapatıldı** (kullanıcı UI'dan): `news-fetch-free` (eski kodla her kategoriye ayrı
  bildirim gönderiyordu — 21:26'daki 7 bildirim) ve `news-football` (eski api-football; Free plan 2026'yı kapsamıyor).
- Deploy komutu (kullanıcı zip'i GitHub'dan indirip Cloud Shell'e yükler):
  `cd ~ && Z=$(ls -t ~/Butcee*.zip | head -1) && rm -rf ~/haber && unzip -oq "$Z" -d ~/haber && cd ~/haber/*/news-aggregator/firebase && (cd functions && npm ci --omit=dev) && npx -y firebase-tools@15 deploy --only functions,firestore --project haber-68a3c`
  GitHub'dan deploy YOK: hizmet hesabında `iam.serviceAccounts.ActAs` yetkisi yok.

**Teşhis aracı:** GitHub Actions → "Haber Akışı - Firebase'e Kur" → `only_report: true` (workflow_dispatch, ref bu dal,
project_id haber-68a3c) → `scripts/durum-raporu.js`: Make/AI durumu, son paylaşımlar, bülten, canlı skor, son 15 bildirim.

**Bu oturumda eklenenler (hepsi bu dalda, testli: sunucu ~154, Flutter 48)**
- Gündem ekranı gazete düzeni (logo künye, manşet+spot, günün özeti, kısa kısa, bölümler, görsel sağda; Roboto + lacivert).
- Bülten güvencesi `src/briefing-job.js`; uygulama dünkü bülteni göstermez (`lib/utils/briefing_slot.dart`); widget sunucudan okur.
- AI özeti `src/gemini.js` (model `app_meta/ai.model`, yedek modeller, durum alanları); bülten bildirim gövdesinde.
- Make `src/make.js`: `tur` = son_dakika / gundem (≥5 kaynak) / bulten; `test_ping` üç türden örnek yollar.
- Uzaktan ayar `app_config/main` (`lib/backend/remote_config.dart`): panelleri, reklamları, duyuru ve güncelleme şeridini yönetir.
- Bildirim yığını: Android `NewsNotifier.kt` — son dakika ve bülten dışındaki haber bildirimleri tek bildirimde ("N yeni haber",
  InboxStyle); iOS `thread-id` grupları (sunucu `toWire`).
- iOS mağaza gönderimi: `news-ios-submit.yml` + `ios/scripts/asc_submit.py` → `ios/SUBMIT_VERSION`'a "SÜRÜM YAPI" yazıp push.
- Android AAB yerelde derlenir (bu kapta: Flutter `/tmp/claude-0/flutter-sdk`, `/root/android-sdk`, yükleme anahtarı
  `android/key.properties` + `.jks` ve `google-services.json` gitignore'da) — `docs/play-store/admob.md` komutu +
  `--android-skip-build-dependency-validation`. İmza SHA-256 `B6:1C:…:53:76` doğrula.

**Bekleyenler / sıradaki**
1. 🔔 Yerel haberler (yukarıda, kullanıcı onayı gerekir).
2. Play: 12 test kullanıcısı topla (davet mesajı önerildi), 200'ü "Sürümü yükselt → Kapalı test - alpha".
3. iOS inceleme sonucu; reddedilirse mesajı al.
4. Sonraki sürüm 1.0.5 (Android 201 / iOS 1.0.5) — `sonraki-surum.md`'den.
5. İsteğe bağlı: iOS AdMob kimlikleri; `haberIsleVePaylas`/`notifyBreakingNews` silinmesi (gözlemden sonra).

### ▶▶▶ EN GÜNCEL — 14 Aralık 2026 (oturum session_01Q1LBDmhKMzavhRnuEuhwVP) — İLK BUNU OKU
- 1.1.1: yalnız doğrulanmış olaylar + AI başlık/özet + lisanslı görseller (4.2.2 ret düzeltmesi), lacivert premium tasarım (Galata saat fotoğrafları, günün bülteni, zigzag Senin İçin, alt menüde Son Dakika; Skorlar menüde).
- Sunucu 1.1.1 deploy edildi; görseller Storage `visuals/` (30 gün); verify_min=75.
- Android 1.1.1 (204) Play alpha + internal'da (üretime yayın kullanıcı onayı ister).
- iOS 1.1.1 (20) metadata + 6 iPhone 6.9" + 3 iPad 13" görsel + inceleme notu + 62 sn video yüklendi; gönderim `flutter_app/ios/SUBMIT_VERSION` ile.
- Arama hatası dersi: articles kuralı `limit <= 50` → `AppConfig.maxArticlesQuery` + `test/query_limits_test.dart`.
- Açık: iOS AdMob gizli anahtarları (ADMOB_IOS_APP_ID, ADMOB_*_ID_IOS) boş → iOS'ta test reklamı çıkar, gelir yok.
- Apple'a ret cevabı: `docs/ios/inceleme-video/cevap-4.2.2.txt` (kullanıcı App Store Connect'te Reply ile yapıştırır).

### ▶▶ EN GÜNCEL — 2 Aralık 2026 gece (oturum session_01Q1LBDmhKMzavhRnuEuhwVP) — İLK BUNU OKU
**Apple 4.2.2 için 1.0.5 (Android 201) yazıldı.** Kullanıcı kararları: tasarım = A (Gazete) + B (Modern pano) karışımı;
sunucuya `story_items` eklensin; her şey 1.0.5'te; bekleyen işler (yerel haber, uzaktan düzen, küçük düzeltmeler, iOS reklam) dahil.
Rapor: `docs/RAPOR-1.0.5-apple-4.2.2.md`, maketler `docs/tasarim/`.
- Uygulama: Bugün panosu (ilk sekme; sekmeler Bugün → Son Dakika → Gündem → ilgi alanları → Tümü), olay dosyası/kaynak
  karşılaştırma, haber detay ekranı, Kitaplık alt menüde (favori, okundu/okunmadı, toplu silme), arama süzgeçleri,
  yerel haberler (il seçimi), pano düzeni (aç/kapat/sırala + `app_config/main.home_sections/home_hidden_sections`),
  iPad NavigationRail, Newsreader başlık yazı tipi (OFL, assets/fonts), AI asistanı arayüzü (`ai_assistant.dart`, sahte sonuç yok).
- Sunucu (DEPLOY BEKLİYOR): `importance.js` story `more` + `storyItems`, `notify.js` haberlere `story_id/story_items/story_conflict`,
  `cities.js` + ingest `cities`, dizin `cities + published_at`. Deploy'da `firestore` dizinleri de gider (komutta zaten var).
- Testler: sunucu 252, Flutter 64. Ekran görüntüsü aracı yeni ekranlar: 17–24, iPad `PROMO_W=1180 PROMO_H=820`.
- Çalışma dalı `claude/haber-1.0.5-gelistirme` → ana dal `claude/haber-akisi-2026-11`'e alındı (ileri sarma).
- ✅ iOS **1.0.5 (yapı 14) 2 Aralık ~19:45 TSİ incelemeye gönderildi (WAITING_FOR_REVIEW)** — kullanıcı "yükle, mesajla
  incelemeye gönder" dedi. Inceleme notu (`notes.txt`, App Review Information) güncel; Resolution Center'a cevap API ile
  yazılamıyor → eski gönderim kapandı, açıklama notta. İstenirse `cevap-4.2.2.txt` metni UI'dan da yapıştırılabilir.
  `asc_submit.py` artık reddedilen sürümün eski gönderimini (UNRESOLVED_ISSUES) iptal edip yenisini açıyor.
- ✅ Android **1.0.5 (kod 201) AAB üretildi** (2 Ara, 68 MB, imza SHA-256 B6:1C:…:53:76, gerçek AdMob kimlikleri) → kullanıcıya
  `Haber-Akisi-1.0.5-201-play.aab` gönderildi. Anahtar + google-services.json Drive'da: klasör `akinai.app1` (zip + jks + key.properties).
  Sonraki Android kodu **202**. Sunucu 1.0.5 deploy'u yapıldı (2 Ara ~19:40 TSİ), cities/story_items yazılıyor.
- ⚠️ SUNUCU DEPLOY'U Apple incelemesinden ÖNCE yapılmalı (olay dosyası + il haberleri için).
- iOS reklam: kod/iş akışı hazır; GitHub sırları eksik: ADMOB_IOS_APP_ID, ADMOB_BANNER_ID_IOS, ADMOB_NATIVE_ID_IOS, ADMOB_INTERSTITIAL_ID_IOS.
- "Crystal Palace 2-3 Hull City (Premier Lig)" = yayıncının (A Spor) başlık hatası; başlıklar değiştirilmeden gösterilir → işlem yok.
- Tanılamadaki "Son hata" zaten başarılı abonelikte temizleniyor (notification_service.dart:463).
- Yeni video yok (eski 1.0.0 kaydı). İstenirse `news-ios-review-video.yml` denenebilir.

### ▶ GÜNCEL DURUM — 2 Aralık 2026 ~18:30 TSİ (oturum session_01Q1LBDmhKMzavhRnuEuhwVP devri) — İLK BUNU OKU
**SIRADAKİ İŞ (kullanıcı onayladı: "2'yi düzelt yükle" + "mesaja cevap ver ve incelemeye de gönder"):**
Apple 1.0.4 (yapı 12) reddi — **4.2.2 Design: Minimum Functionality** (2 Ara, iPad Air 11" M3): "yalnızca internetten
toplanmış bağlantı/içerik, web gezinmesinden yeterince farklı değil". Seçenek 2 = uygulama 1.0.5:
 1. **Yerel haber detay ekranı** (en önemli): `lib/widgets/article_actions.dart` → `openArticle()` şu an doğrudan
    `ArticleWebViewPage.route(...)` açıyor. Yeni `ArticleDetailPage`: başlık, kategori, saat, özet (`summary`), görsel
    (`imageUrl`), "Bu haberi kimler verdi" (`alsoBy`), Kaydet/Paylaş/Kaynağı gizle (`toggleSavedWithFeedback`,
    `shareArticle`, `showArticleOptions` mevcut), en altta "Haberin tamamını yayıncıda oku" → mevcut WebView sayfası.
    (`ArticlesRecord` alanları: id,title,summary,imageUrl,originalUrl,sourceName,sourceLogoUrl,categoryId,publishedAt,
    breakingAt,topicOnly,alsoBy.) Önem/doğruluk puanı istemci tarafında yok (notify_state uygulamaya kapalı).
 2. **Ana ekranda uygulamaya özgü özellikler öne**: Gündem üstünde bülten kartı + editör seçimi (Aşama 8 zaten
    `_editorPicks()` ile ilk sayfaya ekliyor) + canlı skor + deprem + piyasa (home_page.dart'ta InfoStrip,
    LiveMatchesStrip, MarketPanel var).
 3. **iPad düzeni**: geniş ekranda (shortestSide ≥ 600) içerik ortalanmış/max genişlik ya da iki sütun; şu an hiç yok.
 4. (İsteğe bağlı) ilk açılış tanıtımı — interests/team picker mevcut.
 5. Sürüm: `pubspec.yaml` 1.0.4+200 → **1.0.5+201** (Android kodu 201 — sonraki-surum.md). iOS: `ios/RELEASE_VERSION`
    1.0.4 → **1.0.5** (push → `news-ios-release.yml` yükler, yapı = run_number). Yapı TestFlight'a düşünce
    `ios/SUBMIT_VERSION` → `1.0.5 <yapı>` (push → `news-ios-submit.yml` incelemeye gönderir; CANCEL_PENDING=1).
    "Yenilikler": `docs/ios/yenilikler.txt` güncelle.
 6. **Apple'a cevap**: `docs/ios/inceleme-video/notes.txt` güncelle (push → `news-ios-review-reply.yml` notu/eki
    günceller; `resubmit=1` workflow_dispatch). DİKKAT notes.txt "No AI services" diyor → ARTIK YANLIŞ (Gemini: bülten
    özeti, bildirim/X editörü) — düzelt. Cevapta yerel özellikleri madde madde yaz: yerel haber detay ekranı, canlı
    skor paneli + gol bildirimleri, deprem uyarıları/listesi, piyasa+hava paneli, sabah/akşam "5 dakikada gündem"
    bülteni, kişiye göre bildirim seviyeleri, kitaplık (kaydedilen/geçmiş/gizlenen kaynak), çevrimdışı okuma, çok
    kaynaklı haber karşılaştırması, iPad düzeni. Video (`haber-akisi-review.mp4`) eski (1.0.0) — yeni video
    `news-ios-review-video.yml` ile üretilebiliyor mu bak.
 7. Flutter araç zinciri bu kapta YOK: doğrulama GitHub CI `news-aggregator.yml` (flutter analyze + test; APK adımı AGP
    9.1.0<9.1.1 yüzünden eskiden beri düşüyor — sorun değil, kullanıcı APK istemedi; "gönder" demeden APK/AAB yok).
**Araçlar:** GitHub MCP kapatıldı → `gh api` kullan (REST). İş akışı başlatma:
`gh api -X POST repos/ozkanakinnn-hash/Butcee/actions/workflows/<dosya>.yml/dispatches -f ref=claude/haber-akisi-2026-11 -f 'inputs[project_id]=haber-68a3c' ...`
Sonuç okuma: son run → jobs → `actions/jobs/<id>/logs`. Canlı Firestore'a yazan işler (bulten_yenile=uygula vb.)
otomatik izin denetimine takılabilir → kullanıcıdan açık onay al.
**Sunucu tarafı bekleyen deploy:** son paket `Butcee-haber-akisi-eski-hikaye.zip` (a265cd4) — kullanıcı deploy etti mi
teyit et (eski hikâye süzgeci + özet tekrar düzeltmesi + Buffer şema düzeltmesi). Deploy komutu (zamanlayıcı tetikli):
`cd ~ && Z=$(ls -t ~/Butcee*.zip | head -1) && echo "Paket: $Z" && rm -rf ~/haber && unzip -oq "$Z" -d ~/haber && cd ~/haber/*/news-aggregator/firebase && (cd functions && npm ci --omit=dev --ignore-scripts) && npx -y firebase-tools@15 deploy --only functions,firestore --project haber-68a3c && gcloud scheduler jobs run firebase-schedule-fetchRssFeeds-europe-west1 --location europe-west1 --project haber-68a3c`
Deploy sonrası: `buffer_status` (ilk X gönderisi Buffer'dan mı gitti) durum raporunda kontrol.
**30 Kasım–2 Aralık yapılanlar:** Aşama 4–9 + editör Paket 1–3 canlıda (paket2-3/asama5-9 deploy edildi), panel
callback_query ile kuruldu. Akşam bülteni 30 Kas `bulten_yenile` aracıyla yeniden oluşturuldu (scripts/bulten-yenile.js,
workflow girdisi bulten_yenile). Testler 229.
**Bekleyen kullanıcı kararları:** uzaktan tasarım/düzen altyapısı (Seçenek 3) — hangi ayarlar, yönetim yeri (Telegram /
web panel), hangi sürüm; "Crystal Palace 2-3 Hull City (Premier Lig)" başlık sorunu (kaynak A Spor) bakılacak mı.

### ▶ ÖNCEKİ DURUM — 29 Kasım 2026 ~18:30 TSİ (oturum session_01Q1LBDmhKMzavhRnuEuhwVP)
- Faz 4 canlıda; performans denemesi Telegram'a gitti (16–22 Kasım: 18 gönderi, 63 gösterim). İlk gerçek rapor 30 Kasım 12:00+.
- Kullanıcı yol haritasını (`docs/YOL-HARITASI.md`) ve iki önerimi onayladı (yalnız Seviye 2 onaya; X API yerine Buffer API).
- **DEPLOY BEKLİYOR:** Aşama 2 (`src/puan.js`, önem/doğruluk 0–100, hikâyeye yazılır, ai-x'e verilir), Aşama 3
  (`src/panel.js`, yeni HTTPS fonksiyon `telegramWebhook`, invoker public; kurulum `sosyal_ayar: panel_kur=true`),
  gol başlığı ara skor düzeltmesi (aynı turda 2 gol ikisi de "1-5" görünüyordu; çift gönderim DEĞİLDİ). Testler 199.
- Deploy sonrası: panel_kur=true → only_report'ta panel_status; kullanıcı Telegram'da /yardim, /durum, /gundem dener.
- Aşama 2–3 deploy edildi; panel kuruldu ve çalışıyor (/durum, /gundem denendi).
- RSS düzeltmesi UYGULANDI (Actions kaynak_duzelt=uygula): 15 bozuk kaynak pasif (kapatma_nedeni alanı), 10 yeni (probation)
  eklendi — Sabah Spor ×4, SavunmaSanayiST, DefenceTurk, Havayolu 101, Koin Bülteni, Merlin'in Kazanı, Yeşil Gazete.
  Niş kaynak güven=1 (trust.js) sonraki deploy'da devreye girer. Yeni kaynakların ilk çekimini durum raporunda kontrol et.
- **Editör Paket 1 (DEPLOY BEKLİYOR):** editor.js genişletildi (haber değeri ölçütleri, kaynak/teyit, hassas konular,
  başlık kılavuzu, Basın Meslek İlkeleri); preamble SYSTEM_MARK ile Gemini systemInstruction'a gidiyor; ai-x/ai-notify
  responseSchema (+ şema 400 → şemasız tekrar) ve "olcut" alanı. **Yayın yasağı otomasyonu** `src/yasak.js` (kullanıcı
  talimatı: yasak gelince ilgili haber/paylaşım silinsin + bildirim). social.js Telegram mesaj kimliğini saklıyor.
  Testler 206 (social testi saate bağlıydı, sabitlendi).
- Paket 1 deploy edildi (29 Kasım ~21:10 UTC), rapor temiz. İlk kartlı X akışı 20:46 TSİ'de görselle gitti (Buffer assets).
- **Editör Paket 2 (DEPLOY BEKLİYOR):** `src/baglam.js` (hikâye geçmişi, takvim, unvanlar; panel /takvim /unvan),
  "Tümü" son dakika tekrar başlık süzgeci (notify.js similarToRecent). Deploy sonrası panel_kur=true (komut menüsü yenilenir).
- Aşama 4 (Telegram onayı) TASLAK dalda: `claude/asama4-onay-taslak` (kullanıcı önce Paket 2'yi istedi; ana dala alınmadı).
  Not: taslakta make.js/panel.js değişiklikleri var — Paket 2 ile birleştirirken çakışmaya dikkat.
- Gözlem: "Tümü" akışına "F.Bahçe'de Greenwood yıldızlaştı!" gibi spor başlıkları SON DAKİKA olarak düşüyor (kaynak br bayrağı).
- **Paket 3 + Aşama 4 (DEPLOY BEKLİYOR, Paket 2 ile aynı pakette):** taslak dal birleştirildi; `src/ornek.js` (örnek
  bankası, /hata, /ornekler, haftalık editör karnesi), onay kararları örneğe yazılır. Varsayılan onay_seviyesi=seviye2
  (deploy anında devrede!). Deploy sonrası HEMEN panel_kur=true (callback_query için) — yoksa onay düğmeleri çalışmaz.
  Testler 218.
- **Aşama 5–9 (DEPLOY BEKLİYOR, 29 Kasım gece):** x-gonder.js (Buffer createPost → hata → Make; şema TAHMİN:
  CreatePostInput{channelId,text,schedulingType,mode,assets{images[{url}]},metadata.twitter.thread}; ilk gönderiden
  sonra buffer_status'a bak; hata varsa buffer_kesif=true ile şemayı oku ve düzelt — bu arada Make yedeği çalışır),
  gundem-rapor.js (19:00 rapor + app_config/gundem), akış kategori etiketi, X dizisi, stratejiText, onay_muaf/otomatik.
  Uygulama: news_repository.dart _editorPicks (1.0.5 ile mağazaya). Testler 226. Deploy sonrası panel_kur=true. (Seviye 2 için Telegram onayı). Akşam 20:30 ilk kartlı X akışı kontrol edilecek.

### ▶ ÖNCEKİ DURUM — 29 Kasım 2026 ~17:40 TSİ (oturum session_01Q1LBDmhKMzavhRnuEuhwVP)
- Firebase Storage açıldı (us-east1, "no cost location"; kova `haber-68a3c.firebasestorage.app`). kart_test BAŞARILI.
- `fb23552` (akış kartı) deploy edildi; deploy sonrası only_report temiz. Make kredisi 302/1000 = sayaç (eşitleme gerekmedi).
- İlk kartlı X gönderisi: 29 Kasım 20:30 hafta sonu akışı (günlük hak dolmuştu) → Make yürütmesini ve Buffer `assets`'i kontrol et.
- **Faz 4 yazıldı (DEPLOY BEKLİYOR):** `src/performans.js` — Buffer kişisel API (secret `BUFFER_API_KEY` kaydedildi), pazartesi
  haftalık X performansı (Telegram, yalnız istatistik), sınırlı öğrenme ipucu `app_meta/ai.ogrenme` → ai-x istemi. make.js
  social_log'a `cat` ekler. sosyal_ayar yeni anahtarlar: performans_enabled, performans_test, ogrenme, x_kart. Testler 190.
  Deploy sonrası: `sosyal_ayar: performans_test=true` → ~20 dk sonra only_report'ta "Haftalık performans:" satırına bak.
  Filtreli sorgu şeması tahmin; reddedilirse kod filtresiz okur (en fazla 8 sayfa).
- Faz 5: tanımsız. Kullanıcının "Otonom Haber Merkezi" notu → `docs/YOL-HARITASI.md` (9 aşama, her biri ayrı onayla).
- SON DAKİKA "aynı dakikada 2" gözlemi SORUN DEĞİL: biri calm (önemli/dengeli, AI seçimi), diğeri lvl_all ("Tümü") kitlesine;
  uygulamada bir kullanıcı tek seviyeye abone (app_settings.dart: important/balanced → +calm, all → lvl_all). Sınır eklenmedi.

### ▶ ÖNCEKİ DURUM — 29 Kasım 2026 ~17:00 TSİ (oturum session_01Q1LBDnEdHeeDbHVqq6jpJY devri)
**Canlıda (kullanıcı deploy etti):** X akışları, patron raporu, Gemini yayın yönetmeni (bildirim/X/kanal/Son Dakika sekmesi),
Faz 1 (guard: eski tarih, talimat enjeksiyonu, doğrulama kuyruğu; eski `notifyBreakingNews`/`haberIsleVePaylas` SİLİNDİ),
Faz 2 (trust: güven puanı, gündem hızı, çelişki, X özgün başlık), Faz 3 (görsel kart, Gündem Analizi 16:00, pazartesi anket),
kategori konu süzgeci (topic-filter). Son push: `fb23552` (akış gönderilerine kart) — **bu son küçük paket henüz deploy edilmedi**.
**Make:** senaryo 8711611 güncellendi (13:52 UTC): webhook'a `gorsel_kart`, Buffer `useMedia = {{if(1.gorsel_kart; true; false)}}`,
media.picture/thumbnail = gorsel_kart. Yedek/eski hal: useMedia=false, media yok (Make → Previous versions 21 Kasım).
**Bekleyen / ilk iş:**
1. **Firebase Storage açık DEĞİL** (kart testi: `haber-68a3c.firebasestorage.app` ve `.appspot.com` yok). Kullanıcı Console →
   Storage → Başlayın (production mode, europe-west1) yapacak. Sonra Actions → Firebase'e Kur → `kart_test: true` ile doğrula.
2. Kullanıcıya `Butcee-haber-akisi-kart-akis.zip` (fb23552) deploy ettirilecek (akış kartı).
3. İlk kartlı X gönderisini Make yürütme kayıtlarından kontrol et (Buffer görseli reddederse useMedia'yı false yap; Make 3
   ardışık hatada senaryoyu durdurur).
4. Deploy sonrası genel kontrol: only_report → bildirimler 20 dk'da bir SON DAKİKA kesildi mi, make_status "kredi:", hatalar.
5. Kredi sayacı: Make gerçek kullanımı (organizations_get → operations) ile `sosyal_ayar: make_ops_sync=<n>` eşitle.
6. Faz 4 (ölçüm: haftalık performans raporu Buffer metrikleri, sınırlı öğrenme) ve Faz 5 kullanıcı onayı bekliyor.
   Ekonomi kategorisi payı yüksek (Ekonomim/Dünya genel beslemeler) — süzgeç önerilebilir.
7. Hatırlat: Gündem sekmesi editör seçimi (uygulama 1.0.5, sonraki-surum.md) ve 🔔 Yerel haberler.
**Araçlar:** Actions "Haber Akışı - Firebase'e Kur" girdileri: only_report, akis_now/akis_onizle/akis_liste/akis_maddeler,
sosyal_ayar ("k=v, …", izinli anahtarlar scripts/sosyal-ayar.js), kategori_denetim, kart_test. Make/Buffer MCP bağlantıları
okuma için kullanılabiliyor. Bu ortamdan Make webhook/Gemini/Telegram'a doğrudan ağ erişimi YOK.
**Deploy dersleri (29 Kasım gece):** Cloud Shell'de node 26/npm 12 kurulum betiklerini engelleyip `npm ci`'yi hata koduyla
bitirebiliyor → `npm ci --omit=dev --ignore-scripts`. Deploy zamanlayıcıyı yeniden kurar ve 1–2 tur atlanabilir →
deploy sonrası `gcloud scheduler jobs run firebase-schedule-fetchRssFeeds-europe-west1 --location europe-west1 --project haber-68a3c`.
Buffer createPost şeması (keşif): assets ZORUNLU liste [{image:{url,metadata:{altText}}}], needsApproval ZORUNLU.
**Kullanıcı kuralları (ek):** ücretsiz seçenekler; X/akış resmi haber dili, emojisiz; hafta sonu tek akış; patron raporu
yalnız teknik/istatistik; büyük değişiklikte önce liste + onay; deploy'u kullanıcı Cloud Shell'den yapar (zip + komut ver):
`cd ~ && Z=$(ls -t ~/Butcee*.zip | head -1) && rm -rf ~/haber && unzip -oq "$Z" -d ~/haber && cd ~/haber/*/news-aggregator/firebase && (cd functions && npm ci --omit=dev) && npx -y firebase-tools@15 deploy --only functions,firestore --project haber-68a3c`
Önerilen deploy: `cd ~ && Z=$(ls -t ~/Butcee*.zip | head -1) && rm -rf ~/haber && unzip -oq "$Z" -d ~/haber && cd ~/haber/*/news-aggregator/firebase && (cd functions && npm ci --omit=dev --ignore-scripts) && npx -y firebase-tools@15 deploy --only functions,firestore --project haber-68a3c && gcloud scheduler jobs run firebase-schedule-fetchRssFeeds-europe-west1 --location europe-west1 --project haber-68a3c`
Zip: `git archive --format=zip --prefix=Butcee-haber-akisi/ -o <ad>.zip HEAD news-aggregator/firebase`. Testler: 226.

### Kategori düzeltmesi (29 Kasım 2026) — DEPLOY BEKLİYOR
- Kategori denetimi (`scripts/kategori-denetim.js`, Actions → Firebase'e Kur → kategori_denetim): konu kategorilerine
  genel site beslemeleri bağlıydı (shiftdelete-elektrikli, donanimhaber/webtekno-yapay-zeka, haberturk/aa-muzik,
  cnn-moda, cnn/trt-sinema, evrimagaci-cevre). Çözüm `src/topic-filter.js`: bu kategorilere yalnızca konuyla eşleşen
  haber yazılır (ingest). Mevcut yanlış haberler 30 gün içinde silinir.
- Patron raporuna kategori örnekleri eklendi; Gemini uyuşmayan kaynakları "sorun" olarak yazar.
- Not: Ekonomi payı yüksek (Ekonomim 247, Dünya 142 / 48 saat; genel site beslemeleri) — izlenecek.

### Faz 3 — erişim (29 Kasım 2026) — DEPLOY BEKLİYOR
- `src/kart.js`: telifsiz görsel kart (SVG→PNG, @resvg/resvg-js + DejaVu Sans), 1200×675, Storage `cards/<gün>/`,
  indirme bağlantısı Make'e `gorsel_kart` (7–10 gün sonra silinir; hata → kartsız). Kapatmak: social.x_kart=false.
  Make'te Buffer modülü: useMedia = gorsel_kart doluysa, media.picture/thumbnail = gorsel_kart (yapılacak).
  Firebase Storage varsayılan kovası yoksa Console → Storage → Başlayın.
- `src/analiz.js`: hafta içi 16:00 "Gündem Analizi" (Gemini, 3 madde + yayıncı sayısı), tur=analiz, yedek: atla;
  kapatmak social.send_analiz=false; kredi payı make-budget'te (hafta içi +1).
- Patron raporu pazartesi: geçen haftanın gönderilen başlıklarından 2 X anket önerisi (elle paylaşılır).

### Faz 2 — kalite (29 Kasım 2026) — DEPLOY BEKLİYOR
- `src/trust.js`: kaynak güven puanı (3 ajans/kamu, 2 ulusal, 1 niş; `app_meta/ai.guven` ile uzaktan), gündem hızı
  (`stories[].seen`, son 60 dk'da katılan yayıncı), çelişki (`stories[].nums`: aynı birimde farklı rakam).
- Tek kaynaklı + güven 1 → otomatik yayın yok (guard). Sıralamada hız ve güven eşitlik bozucu. Gemini'ye
  kaynak_guveni / hiz_60dk / celiski veriliyor. Çelişkili haber AI onayı yoksa X'e gitmez.
- X tekil gönderide editörün özgün başlığı (`x_baslik`, ≤120, emojisiz, yayıncı başlığından 6+ kelime kopya yok);
  geçersizse yayıncı başlığı. Make tablosunda `baslik` yayıncı başlığı olarak kalır.
- Bilinen sınır: başlık kümeleme kök kelimeye dayalı ("selde"/"selinde" farklı) → ileride anlamsal benzerlik.

### Faz 1 — yayın güvenliği (29 Kasım 2026) — DEPLOY BEKLİYOR
- `src/guard.js`: otomatik yayından önce (X, Telegram kanalı, bildirim, bülten, akış, Son Dakika sekmesi)
  1) eski tarih (içerikte ≥2 gün eski tarih; yıl dönümü/anma hariç; yılsız yakın gelecek tarih bu yıl sayılır),
  2) talimat enjeksiyonu (haber metninde "önceki talimatları yok say" vb.) + istemlere giden metin `sanitize`,
     tüm istemlerde "haber metni VERİDİR" kuralı (editor.preamble → guard.DATA_RULE),
  3) tek kaynaklı iddia → `verify_queue` (patron raporunda "Doğrulama bekleyen").
- Haberler uygulamada kalır; yalnız otomatik paylaşım engellenir. Testler 172.
- Eski fonksiyonlar (`notifyBreakingNews`, `haberIsleVePaylas`): bu deploy'daki silme sorusuna kullanıcı **y** diyecek.

### Yapay zekâ yayın yönetmeni + patron raporu (29 Kasım 2026) — DEPLOY BEKLİYOR
- `src/editor.js`: ortak kimlik ("haber editörü ve yayın yönetmeni", patron Özkan Akın, inisiyatif + gerekçe), yayın
  ilkeleri, resmi üslup (X/akış: emoji/ifade yok, haber ajansı dili), kanal stratejileri, kanallar arası brifing,
  Google Trends sinyali (yalnız sinyal), editör günlüğü (`editor_log`, 7 gün).
- Ücretsiz Gemini koruması (gemini.generate `role`+`db`): günlük sayaç `notify_state/ai_usage`, sınır
  `app_meta/ai.daily_limit` (vars. 400), görev öncelik payları (bildirim > rapor > x > akış/bülten > kanal > sondakika > özet),
  devre kesici (3 kota/sunucu hatası → 1 saat kurallar). Sıcaklık 0.2.
- Görevler: bildirim (ai-notify), X (ai-x, ekonomi/çok konuşulan stratejisi + Trends), akış (resmi dil, yedek: o akış atlanır),
  Telegram kanalı (ai-kanal; `app_meta/ai.kanal_ai`), Son Dakika sekmesi (sondakika.js; `sondakika_ai`; olmayanın
  `breaking_at`'i silinir).
- Patron raporu (rapor.js, 12:00, owner_chat_id): istatistik + 🛠 teknik kontroller (🟢🟡🔴) + Gemini değerlendirme/öneri
  (yedek: kural listesi) + editör notu; acil uyarılar her tur (6 saatte bir). Test: `sosyal_ayar: patron_rapor_test=true`.
- Kaynak çeşitlendirme: resmi kurum RSS adayları (TCMB, TÜİK, SPK, AFAD, TBMM, bakanlıklar, MGM) GitHub'dan test edildi,
  HİÇBİRİ çalışmadı (adres yok / yabancı IP engeli). Eklenmedi. Google Trends çalışıyor (sinyal).
- Ertelenen (uygulama güncellemesi): Gündem sekmesinin editör seçimiyle dolması → `docs/play-store/sonraki-surum.md`.

### Bildirimleri yapay zekâ seçiyor (28 Kasım 2026) — DEPLOY BEKLİYOR
- Sorun: "Dengeli" kullanıcıya sabah 12 bildirim. Neden: seviye 1 (kritik) günlük sınırsızdı ve anahtar kelimeyle
  belirleniyordu ("deprem enkazı tozları araştırması", "taht savaşı", "Kızılay Kanunu: afet alımları" → kritik).
- Çözüm `src/ai-notify.js`: kurallar yalnız ADAY üretir; calm (Sadece önemli + Dengeli) için Gemini karar verir
  (ok/kritik/gece). Karar `notify_state/news.ai_decisions`'ta 24 saat saklanır; bugün gidenler (`breaking.sent_titles`)
  tekrar kontrolü için Gemini'ye verilir. Gemini yoksa eski kurallar (yedek).
- Sınır: calm son dakika/önemli gelişme günde en fazla 4, KRİTİK DAHİL (`CALM_DAILY_CAP`); yalnız AI'nın gece=true
  (gerçekleşmiş can güvenliği) dediği aşar. Dengeli özet 3→2. Bütçe: Sadece önemli ≤6, Dengeli ≤8 (+ olağanüstü).
- Kapatmak: `app_meta/ai.notify_ai = false`. Tümü (lvl_all) değişmedi.

### X akışları eklendi (28 Kasım 2026, oturum session_01Q1LBDnEdHeeDbHVqq6jpJY) — DEPLOY BEKLİYOR
- `src/akis.js`: hafta içi 07:30/12:30/18:30/23:30, Cmt-Paz 20:30 Gemini ile telifsiz özet → mevcut Make webhook'u
  (`tur: "akis"`, aynı alanlar; senaryo değişmez). Tekrar hafızası `bulletin_topics`. `fetchRssFeeds` içinden çalışır.
- Varsayılan KAPALI: `app_meta/social.send_akis = true` (deneme: `akis_dry_run = true`). Açıkken eski `bulten` kaydı
  Make'e gitmez (`akis_bulten_birlikte` ile ikisi birden). Belge: `docs/SOSYAL_PAYLASIM.md` → "X akışları".
- Make Free işlem uyarısı: `make_daily_cap` 12 → 7 önerildi (akışlar ~290 işlem/ay ekler).

### Devir notu — oturum session_01Q1LBDnWcxQXWdkeUuDQJoB (27 Kasım 2026)
⚠️ Bu dalda **iki Claude oturumu paralel çalıştı**. Göndermeden önce her zaman `git pull` yap; çakışmada iki tarafı da koru.

**Bu oturumun yaptıkları (dalda, testli):**
- **Kitaplığım (1.0.1):** `lib/services/library_store.dart` (kaydedilenler ≤300, okuma geçmişi ≤200, gizlenen kaynaklar — yalnızca
  cihazda, SharedPreferences `library_*`), `lib/pages/library_page.dart` (Kaydedilenler / Okuma geçmişi / Gizlenen kaynaklar),
  `lib/widgets/article_actions.dart` (openArticle → geçmişe ekler; kart ⋮ menüsü: Kaydet, Paylaş, "… haberlerini gösterme"),
  `lib/widgets/offline_banner.dart` (ağ hatası + önbellekten haber varsa "Çevrimdışısınız" şeridi). Okunan haber akışta soluk,
  kayıtlı haberde küçük yer imi işareti; okurken üst barda Kaydet. Menü ve Ayarlar → **Kitaplığım** girişleri.
  `ArticlesRecord.reference` artık nullable + `id` alanı + `ArticlesRecord.local(...)`.
- **Canlı maç kartı** (`lib/widgets/live_matches.dart`): tam genişlik, alt alta; ortada üstte durum (CANLI 67'), altında skor;
  goller (dakika + oyuncu, (P)/(KK)) golü atan takımın altında; **takım adı yerine yalnızca kısaltma** + takım rengi noktası
  (tam ad ekran okuyucuya). Kullanıcı önizlemeyle onayladı.
- Testler: `test/library_test.dart`, `features_test.dart` (gol yerleşimi). Önizleme ekranları: `tool/promo/capture.dart`
  10-kaydedilenler … 16-menu (örnek kitaplık verisi `_libraryPrefs`, `_OfflineRepo`).
- `prefetchArticleImages` hatası artık akışı "çevrimdışı" göstermez.
- App Review: Haber ve Minik Gurme için **gerçek iPhone (TestFlight) kaydı** ile 2.1 cevabı verildi (Haber 21 Kasım ~15:00
  Waiting for Review, yapı 7 — sonra diğer oturum yapı 11'i gönderdi). İş akışları: `news-ios-review-reply.yml`
  (push'ta not+ek günceller; yeniden gönderim API'den 409 veriyor → kullanıcı UI'da Reply + Resubmit).

**Yarım kalan iş: Android AAB**
- Kullanıcı "Android AAB üret" dedi. Gerekenler: `android/app/google-services.json` (kullanıcı yükledi; bu kapta
  `/root/.claude/uploads/…/881a7509-google-services.json`, gitignore'da) + **akinai-app1-yukleme-anahtari.zip** (HENÜZ GELMEDİ —
  içinden `android/akinai-app1-upload.jks` + `android/key.properties`; şifre sohbete yazdırılmaz).
- Sürüm: pubspec artık **1.0.2+123** (diğer oturum: "110 Play'de kullanılmış", 120 ve 123'e çıktı). Yeni AAB kodu Play'deki en
  yüksek koddan BÜYÜK olmalı — kullanıcıya Play'de son yüklenen kodu sor; 123 yüklendiyse 124'e çıkar.
- Derleme (denendi, test anahtarıyla başarılı, 67 MB): Flutter 3.50.1 (scratchpad) + `--android-skip-build-dependency-validation`
  (proje AGP 9.1.0, Flutter 3.50 9.1.1 istiyor), `ANDROID_HOME=/root/android-sdk`, `android/local.properties` sdk.dir.
  Maven Central ara sıra 429 veriyor → 60 sn arayla tekrar dene.
- Gerçek reklam kimlikleri: `docs/play-store/admob.md` (ADMOB_APP_ID ortam değişkeni + 3 `--dart-define`).
- İmza doğrulama: yükleme anahtarı SHA-256 `B6:1C:F6:EC:…:53:76` (§2) ile `keytool -printcert -jarfile` çıktısını karşılaştır.

### iOS bildirimleri ÇÖZÜLDÜ (21 Kasım 2026 akşam)
- **1.0.0 yapı 11 incelemeye gönderildi** (yapı 6 geri çekildi: imzada push yetkisi yoktu → iPhone'a hiç bildirim gitmiyordu).
- Kök nedenler (3): imzada `aps-environment` yok (iş akışı artık yeniden imzalıyor + doğruluyor), APNs anahtarı yalnızca Sandbox'tı
  (yeni anahtar "Haber Akisi Push 2" = Sandbox & Production), Firebase'de anahtar yalnızca Development yuvasındaydı (Production'a da yüklendi).
- Uygulamada Ayarlar → **Bildirim tanılama** (izin, APNs/FCM jetonu, konular, son hata, yeniden abone ol).
- Sunucu teşhis aracı: `scripts/mac-teshis.js` (`--duzelt`, `--gonder`, `--deneme <konu>`, `--jeton <fcm>`); Cloud Shell'de `~/haber-kod` (sparse clone).
- iPhone canlı skor: Live Activities YOK; tek bildirim `apns-collapse-id` ile yerinde güncellenir (kod33/kod34 — benim paketlerim;
  diğer oturumun "kod33"ü X otomasyonuydu, isim çakıştı). **kod34 yüklendi mi teyit et.**
- Apple'daki eski "Haber Akisi Push" (Sandbox) anahtarı iptal edilebilir.
- Küçük iş: tanılamadaki "Son hata" başarılı abonelikten sonra temizlenmiyor.

### iOS (20 Kasım 2026)
- **1.0.0 (yapı 6) App Store Connect'e yüklendi** — `.github/workflows/news-ios-release.yml` (Mac'siz, Codemagic'siz; macos-15-intel).
  Yeniden yüklemek: `flutter_app/ios/RELEASE_VERSION` değiştir ya da Actions'tan workflow_dispatch (ref: bu dal).
- Bundle `akinai.app1` (Push açık) ve Firebase iOS uygulaması otomatik oluşturuldu; APNs anahtarı Firebase'e yüklendi (kullanıcı).
- App Store kaydı oluşturuldu (Apple ID 6837488791). 21 Kasım: App Information, yaş (4+), Content Rights, fiyat (Free), App Privacy, sürüm 1.0.0 metinleri, inceleme notu, yapı 6 tamam; 9 görsel (1206×2622) gönderildi. Çin listeden çıkarılıyor (güvenlik değerlendirmesi şartı).
  **21 Kasım 04:15 incelemeye gönderildi (1.0.0 yapı 6), Çin hariç.** Sonucu bekleniyor; red gelirse mesajı al, 4.2 (minimum işlevsellik) riskine karşı inceleme notu hazır.
- Eski bekleyenler: sürüm sayfası (metinler `docs/ios/HAZIRLIK.md`, görseller `docs/ios/ekran-goruntuleri/`),
  AdMob iOS kimlikleri (gelene kadar test reklamı), TestFlight denemesi, incelemeye gönderme.

### X otomasyonu (kod33)
- `social.js`: `x_enabled` + `x_webhook` → Make (Webhook → Google Tablolar → filtre deneme=false → Buffer → X). Belge: `docs/SOSYAL_PAYLASIM.md`.
- **kod33 yüklendi** (21 Kasım 04:03, Cloud Shell, Deploy complete).
- `notifyBreakingNews` fonksiyonu projede var ama depoda YOK (kaynağı bilinmiyor, günde ~600 çalışma); silme sorusuna N denildi. Çift bildirim olursa incele.
- Make: tek webhook `haber-x` (eski webhook'lar silindi).


### ⚠️ Önce bakılacaklar
1. **Son sunucu paketi yüklendi mi?** Kullanıcıya gönderilen son paket **kod27** idi
   (goller/kartlar doğru takımın altında). 12 Kasım akşamı kod17 civarına kadar yüklendiği doğrulandı;
   kod26/kod27'nin yüklenip yüklenmediği **belirsiz** → kullanıcıya sor, gerekirse yeni paket üret.
2. **Bitbucket API jetonu 16 Kasım 2026.da DOLDU** → `push-haberler.sh` çalışmıyor; yenilenmeli (güvenli form ile).
   (Atlassian → Security → API tokens, "API token with scopes", read/write:repository:bitbucket.)
3. **v33'ten sonra uygulamada değişiklikler var** (görsel önbelleği ve hava servisi testte değiştirilebilir,
   bildirim izni Firebase'siz çökmüyor) → bir sonraki APK **v34** olmalı.

### Kullanıcının yapacakları
- **Play Console hesabı onayı bekleniyor** → onaylanınca `YUKLEME_REHBERI.md` adım adım uygulanacak.
- 12 test kullanıcısı toplanması (kapalı test, 14 gün).
- **AdMob gerçek kimlikleri**: uygulama kimliği (`~` içeren), 3 reklam birimi (banner / yerel / geçiş), yayıncı kimliği
  → sonra yeni AAB + siteye `app-ads.txt`.
- Play'de ilk yüklemeden sonra **uygulama imzalama anahtarı SHA-256**'yı Firebase'e ekleme (App Check için).
- Avukat: gizlilik/KVKK/kullanım koşulları incelemesi. Mali müşavir: GVK mük. 20/B vs ticari kazanç.
- Highlightly: gol anında bildirim için Pro plan (~19 $/ay) kararı — ücretsiz planda skor ~1,5 dk gecikmeli.

### Yapılacak geliştirme işleri
- Gerçek AdMob kimlikleriyle derleme yapılandırması + `app-ads.txt`.
- Depo temizliği (FlutterFlow kalıntıları, eski GitHub iş akışları, ios taslağı) + Codemagic derleme hattı.
- İsteğe bağlı: gol sesi (g1a/g1b/g1c hazır, şimdilik sistem sesi kullanılıyor), mağaza görsellerinin İngilizcesi.

---

## 6. Kullanıcının kuralları (unutma)
- **"Gönder" demeden APK gönderme.**
- Büyük değişiklikten önce **ne anladığını yaz ve onay al** (gerekirse görsel taslak).
- Telifli marka/ses taklidi yok (ör. "Maçkolik gol sesi" reddedildi); sesler sıfırdan üretilir.
- Gerçek yayıncı/oyuncu adları tanıtım görsellerinde kullanılmaz.
- Haber Akışı yalnızca `ozkan45/haber-akisi` deposuna gönderilir ("Ramazan rehperi" deposu başka proje).
- Anahtar/jeton sohbete yazdırılmaz; kullanıcıya güvenli form ya da Cloud Shell üzerinden alınır.
- Yanıtlar Türkçe.
