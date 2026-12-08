# Minik Gurme — Devir Notu (yeni sohbet için)

Son güncelleme: 2026-12-07 · Dal: `ccr-dff3b76b-rqd2l4` (önceki: `ccr-f8bd35e4-4wxlck`, `ccr-2e754343-d9gh2t`) · Depo: ozkanakinnn-hash/Butcee · Klasör: `minik_gurme/`
Önce oku: kökteki `CLAUDE.md` (kullanıcı kuralları) ve `.claude/skills/android-compose-app/SKILL.md` (öğrenilen kalıplar, hata çözümleri).

## Durum özeti (8 Aralık 2026)
- **Abonelikler Apple'da onaylandı.** Aylık fiyat yanlışlıkla ₺1.299,99/$29,99 girilmişti; `tool/asc_set_prices.py` ile
  **10 Aralık'tan geçerli** fiyat değişikliği girildi: aylık ₺149,99 / $4,99, yıllık ₺1.299,99 / $29,99 (diğer ülkeler ABD'den eşdeğer).
  Onaylı abonelikte ilk fiyat değiştirilemez, değişiklik en erken 2 gün sonrası için girilir; artışta mevcut aboneler eski fiyatta kalır.
- **iOS 1.0.1 (yapı 9) + Plus abonelikleri + grup 8 Aralık'ta İNCELEMEYE GÖNDERİLDİ** (durum WAITING_FOR_REVIEW), kullanıcı isteğiyle
  API üzerinden: `.github/workflows/minik-gurme-ios-prepare-submission.yml` + `tool/asc_prepare_submission.py`
  (tetik: `docs/store/appstore/ASC_PREPARE`; `SUBMIT=1` satırı varsa gönderir). Salt okunur tanı: `tool/asc_diag.py`.
  Not: yeni abonelik grubunun **grup sürümü** (`/v1/subscriptionGroups/{id}/versions`, `subscriptionGroupVersion` ilişkisi)
  aboneliklerle aynı reviewSubmission'a eklenmeli; `subscriptionGroupSubmissions` yeni grupta 409 verir.
  Uygulama Apple kimliği 6837536740, grup 22673745.
- **iOS 1.0.1 (yapı 9) TestFlight'a yüklendi** (GitHub Actions `minik-gurme-ios-release.yml`, `iosApp/RELEASE_VERSION`). Plus AÇIK (`PURCHASES_ENABLED = true`).
  App Store Connect'te abonelik grubu **Minik Gurme Plus**: `minikgurme_plus_yearly` (₺1.299,99 / $29,99, **7 gün ücretsiz deneme**),
  `minikgurme_plus_monthly` (₺149,99 / $4,99); TR/EN ad-açıklama + inceleme görseli (1290×2796) yüklendi. Ücretli Uygulamalar sözleşmesi:
  banka işleniyordu (7 Aralık). Kalan: TestFlight'ta satın alma denemesi, 1.0.1 sürüm sayfasında iki aboneliği seçip incelemeye gönderme,
  açıklamaya Koşullar/Gizlilik linkleri. **Android Play fiyatları da aynı olmalı (149,99 / 1.299,99 TL)** — PLAY rehberindeki 59,99/399,99 eski.
- Deneme ekranda: `Plan.trialDays` (iOS: `StoreBridge.trialDays`, yalnızca uygun kullanıcıya) → "7 gün ücretsiz dene" + deneme sonrası ücret metni.
- iOS'ta ödüllü reklam yok → yasal metinde Reklamlar bölümü gizli; web sitesi (gh-pages) iki platformu anlatır (`build_site.py` `WEB` değişimleri), 7 Aralık'ta yayınlandı.
- **iOS 1.0.0 App Store'da YAYINDA** (27 Kasım onaylandı, durum "Ready for Distribution"). Plus kapalı (`IosStore.PURCHASES_ENABLED = false`).
- Kullanıcının kararı: önce yayın, **abonelik 1.0.1'de**, **banner reklam şimdilik yok** (bebek sağlığı uygulamasında güveni zedeler, gelir düşük, iOS'ta ATT + gizlilik etiketi gerekir).
- **Android 2.2.4 (kod 21) imzalı AAB 4 Aralık'ta kullanıcıya gönderildi** (kod 21 Play'de daha önce kullanılmıştı → **kod 30**; sonraki sürüm 31+) (test reklamlı, kapalı test için; anahtar Drive'dan alındı,
  SHA1 A2:1A:…:2D doğrulandı). Kullanıcıya verilen rehber: sürüm notları TR/EN, Veri güvenliği (reklam kimliği), abonelik ürünleri
  (önerilen 59,99 / 399,99 TL), lisans testi, AdMob kurulumu. Üretim AAB'si gerçek AdMob kimlikleri gelince `-PprodAds=true` ile.

## Android 2.2.4 (kod 21) — kullanıcının telefonda bulduğu hatalar (4 Aralık 2026)
1. **100 Gıda tiki yeşile dönmüyor / "Öğüne Ekle" Bugün'de görünmüyor.** Neden: Android'de bebek ekleme vazgeç / bebek silme
   `AppDatabase.closeAll()` + `recreate()` yapıyordu; `recreate()` ViewModel'leri KORUR → aynı anahtarlı eski ViewModel kapatılmış
   veritabanına bağlı kalıyor, yazma oluyor ama Flow'lar güncellenmiyordu. Düzeltme: `MainActivity` `onRestart = { viewModelStore.clear(); recreate() }`,
   yalnız silinen bebeğin DB'si kapanır (`AppDatabase.closeDatabase(name)`). Test: `AndroidFixesTest.triedCheckboxWorksAfterCancellingNewBaby`
   (düzeltme geri alınınca kırıldığı doğrulandı).
2. **Haftalık menü düzenlemesi günün öğünlerine yansımıyor.** Günün Menüsü plandan yalnız 3 öğün de doluysa alınıyordu; artık öğün öğün
   (`menuFor(...) + WeeklyPlan.today()`), `WeeklyPlan.version` ile anında yenilenir. Planlayıcıda bugün vurgulu, dolu öğünde "Değiştir" düğmesi.
   Bugün ekranında Plus'ta "Bugünün menüsü (haftalık plan)" kartı + "Yedi" ile tek dokunuş kayıt.
3. **Öneriler hep aynı.** 6/7/8 ay için 5/4/4 tarif vardı → `data/guide/PediatricRecipesExtra.kt` ile 15 yeni tarif (6 ay 7, 7 ay 4, 8 ay 4; TR+EN,
   tuz/şeker/bal yok). Üretici: tarif verisi + en.json birlikte yazılır (çeviri testi `recipesTranslated`). `WeeklyPlan.autoFill` aynı gün / art arda
   aynı öğünü tekrarlamaz, en az kullanılanı seçer.
4. Tarif "Öğüne Ekle" artık **bugüne** ekler (seçili güne değil); gece yarısı geçince `refreshToday()` (LifecycleResumeEffect).
5. Tarif eklenince / tik atılınca tepki kendiliğinden "Sevdi" yazılmıyor ("📝 Tepki girilmedi", 100 Gıda'da "＋ Tepki").
6. Öğüne yazılan gıdalar 100 Gıda'da otomatik "denendi" (`util/FoodMatcher.kt`: Türkçe ek için kelime başı eşleşme, en uzun ifade önce,
   mevcut tepkiye dokunmaz; belirsiz "mercimek/fasulye/et" eşleşmez).
7. Bildirimler (snackbar) kuyruğa girmez, yenisi eskisini kapatır (`showLatest`).

### iOS İÇİN BEKLEYEN (kullanıcı: "ios için aklında tut")
- 2–7 maddeleri ortak koddadır (`shared/`), bir sonraki iOS derlemesine (1.0.1) otomatik girer. 1. madde Android'e özgüdür
  (iOS `generation++` ile yeni ViewModel kurar), ama iOS'ta da `closeDatabase` kullanılır.
- iOS 1.0.1'den önce: iPhone simülatöründe 100 Gıda tiki, Günün Menüsü + haftalık plan, Bugün plan kartı, yeni tarifler (TR/EN) denenmeli;
  `:shared:compileKotlinIosSimulatorArm64` ile klib kontrolü. 1.0.1'de ayrıca Plus (abonelik ürünleri `minikgurme_plus_monthly/yearly`) açılacak.
- Sürüm notu (TR/EN) 1.0.1 için: hata düzeltmeleri + 15 yeni tarif + haftalık menü iyileştirmesi.

## Topluluk yazma hakları + ödüllü reklam (4 Aralık 2026, Android 2.2.4'e dahil)
Kullanıcının seçtiği model C (`community/WriteQuota.kt`, test: `WriteQuotaTest`, `CommunityTest.freeUserQuotaRewardedAdAndWeeklyPost`):
- Okumak herkese açık; yazmak için takma adla katılmak yeter.
- **Ücretsiz:** günde 3 yorum; bitince "Reklam izle (+3)" (günde en çok 5 reklam) veya "Plus ile sınırsız"; **haftada 1 gönderi**.
- **Plus:** yorum sınırsız, reklamsız; **günde en çok 3 gönderi** (gereksiz konu açılmasın diye — kullanıcı isteği).
- Plus satılmayan platformda (iOS şimdilik, `purchasesEnabled=false`) herkes Plus kurallarıyla yazar; iOS'ta ödüllü reklam yok.
- Sayaçlar cihazda (sunucu tarafı sınır yok). Sabitler `WriteQuota` içinde.
- Reklam: `platform/RewardedAds.kt` (ortak arayüz) + `app/.../ads/AndroidRewardedAds.kt` (AdMob 25.5.0 + UMP 4.0.0; önce onay, sonra
  `MobileAds.initialize`; içerik derecesi G). Ayarlar › "Reklam gizlilik tercihleri" yalnızca AB/İngiltere'de görünür.
- Kimlikler: varsayılan Google TEST kimlikleri. Üretim: `-PprodAds=true -PADMOB_APP_ID=… -PADMOB_REWARDED_ID=…` (yoksa derleme durur).
  **Kullanıcıdan beklenen:** AdMob'da Minik Gurme uygulaması + ödüllü reklam birimi; hassas kategorileri engelle; app-ads.txt.
- Yasal metinler güncellendi (Reklamlar bölümü, Plus koşulları, tarih 04.12.2026). **gh-pages sitesi henüz güncellenmedi** (`python3 tool/build_site.py`,
  kullanıcı onayıyla yayınla). **Play Console Veri güvenliği formu:** "Reklam kimliği / Cihaz kimlikleri → Reklam, paylaşılıyor (AdMob)"
  eklenmeli; mağaza girişi "Reklam içerir" işaretlenmeli.
- iOS'a taşırken: Google Mobile Ads iOS SDK + UMP + ATT izni; `RewardedAds.provider`'ı iOS'ta kur.

## Kullanıcı kuralları (kalıcı)
- **APK/AAB yalnızca kullanıcı "APK derle" (veya "AAB derle") deyince** üretilir ve gönderilir. CI'dan APK artifact'ı yükleme.
- Her uygulamada **Türkçe + İngilizce**, ayarlarda dil seçici; veri içeriği de çevrilir (`shared/.../composeResources/files/i18n/en.json`).
- Her uygulama depoda **kendi klasöründe**. Öğrenilen kalıplar `.claude/skills/` altına yazılır.
- Dilde Türkçe konuş. Kısa, net, adım adım (kullanıcı çoğunlukla **telefondan** çalışıyor, ekran görüntüsü gönderiyor).
- İmza anahtarı (`minikgurme-upload.jks`, `keystore.properties`) **depoda yok, asla commit edilmez**. İlk anahtar kayboldu; **27 Kasım 2026'da YENİ yükleme anahtarı** üretildi (SHA1 `A2:1A:26:B6:E2:08:0A:B9:5C:02:91:39:35:33:B0:B8:51:C1:0C:2D`), Google Drive › "Minik Gurme (akinai.minikgurme)" klasöründe: `.jks`, `keystore.properties`, `upload_certificate.pem`, `ANAHTAR-BENIOKU.txt`. Yeni oturumda Drive'dan indirip `minik_gurme/` köküne koy.
- Commit mesajı sonuna attribution satırları (sistem hatırlatması neyse) eklenir; commit'lerde model kimliği yazılmaz.

## Uygulama
Android (Kotlin/Compose) + iPhone (Kotlin Multiplatform / Compose Multiplatform). Paket: `akinai.minikgurme`, sürüm 2.2.4 (30).
```
minik_gurme/
  app/      Android: MainActivity, GooglePlayBilling, AndroidReminders, AndroidPlatformServices, Firebase topluluk, yedek/PDF
  shared/   ORTAK kod: tüm ekranlar, Room DB, i18n, tema, topluluk, DateKit, BackupCore, StoreEvents/PlusManager
            iosMain: IosPlatformServices, IosReminders, IosStore (StoreKit köprüsü), MainViewController, IosFiles
  iosApp/   XcodeGen project.yml, iOSApp.swift, StoreBridge.swift (StoreKit 2), AppIcon, GoogleService-Info.plist
  docs/     YAYIN-HAZIRLIK.md, firestore.rules, site/ (web sayfaları), store/ (Play görselleri + metinler), DEVIR-NOTU.md
  tool/     build_site.py, store_graphics.py, promo_graphics.py, smoke.sh
```
Özellikler: Bugün, 100 Gıda (100 ayrı 3D görsel), Tarifler, Rehber (Bu Ay + bilgi bankası), Topluluk (Firebase forum; okumak herkese açık, yazmak Plus'a özel), büyüme takibi (WHO), alerjen planı, çoklu bebek (Plus), haftalık menü (Plus), doktor raporu PDF (Plus), yedek/geri yükle, bildirimler, açık/koyu tema.
Test: `./gradlew --no-daemon --no-configuration-cache --max-workers=2 :app:testDebugUnitTest` (ANDROID_HOME=/opt/android-sdk; Maven 429 olursa yeniden dene) → ~45 test, hepsi yeşil. iOS klib kontrolü: `:shared:compileKotlinIosArm64 :shared:compileKotlinIosSimulatorArm64`.

## iOS App Store (21 Kasım 2026)
- **1.0.0 (yapı 2) App Store Connect'e yüklendi** — `.github/workflows/minik-gurme-ios-release.yml` (GitHub Actions `macos-15-intel`, Mac/Codemagic'siz; arşiv ~30 dk). Yeniden: `minik_gurme/iosApp/RELEASE_VERSION` değiştir ya da Run workflow (ref bu dal).
- App Store Connect: Apple ID **6837536740**, ad "Minik Gurme: Ek Gıda Takibi", TR + EN, 13+, Çin hariç, gizlilik/yaş/kategori/metinler girildi; görseller `docs/store/appstore/{tr,en}` (1206×2622, `olustur.js`, ham: `IosStoreScreenshotsTest`). Rehber: `docs/store/APP-STORE.md`.
- **27 Kasım: App Review 2.3.10 + 1.4.1 düzeltmeleri.** Görseller artık GERÇEK iPhone simülatöründen (`minik-gurme-ios-screenshots.yml`,
  tetik `iosApp/SCREENSHOTS_RUN`, uygulama `-mgDemo 2` ile örnek kayıtlarla) → `appstore/raw-ios` → `node olustur.js` (sahte durum çubuğu yok).
  Kaynak bağlantıları her sağlık ekranında (`SourcesLink`). Yapı 7 sürüme bağlandı, not `inceleme-video/notes-v2.txt`, yanıt `apple-yanit-2.txt`.
  Sürüme yapı bağlama/not: `minik-gurme-ios-asc-update.yml` (tetik `appstore/ASC_UPDATE`, içinde `build=N`). iOS'ta Kotlin/Native regex `\p{L}` desteklemez.
- **İlk iOS sürümü Plus'sız:** `IosStore.PURCHASES_ENABLED = false` → `PlusManager.purchasesEnabled` false: Plus kartı/kilitli satırlar/"Plus'a geç" gizli, toplulukta yazma herkese açık, yasal metinlerde satın alma bölümleri yok. Abonelik ürünleri oluşturulunca true yapıp 1.0.1.
- **21 Kasım 05:41 incelemeye gönderildi (1.0.0 yapı 2), "Waiting for Review".** Tıbbi cihaz beyanı: Hayır. Red gelirse mesajı al.

## Google Play AAB (27 Kasım 2026)
- v2.2.1 (kod 15) imzalı AAB üretildi (yeni anahtar), 59 test yeşil; Play görselleri yeniden üretildi, metinler güncellendi (35 tarif, alerjen sürdürme, servis şekilleri, kaynaklar).
- Play'e daha önce eski anahtarla AAB yüklendiyse: Play Console › Uygulama bütünlüğü › Uygulama imzalama › **Yükleme anahtarı sıfırlama isteği** + `upload_certificate.pem`.
- iOS 1.4.1/2.3.10 düzeltmelerinin hepsi ortak kodda, Android'de de var. Android'de Plus açık (`purchasesEnabled` true): Play'de abonelik ürünleri yoksa satın alma ekranı ürün bulamaz.

## Durum
**Bitti:** Android uygulaması; Play Store web sayfaları (GitHub Pages yayında: https://ozkanakinnn-hash.github.io/Butcee/minik-gurme/ — gizlilik, koşullar, hesap-silme); mağaza görselleri + metinleri (`docs/store`, TR/EN, 7 ekran görüntüsü, öne çıkan görsel, tanıtım görselleri); iPhone uygulaması **Codemagic simülatöründe derlendi ve açıldı** (ilk ekran doğrulandı); iPhone'da bildirimler, topluluk (Firebase REST), yedek, PDF, Plus kodu (StoreKit 2 + `StoreEvents`) yazıldı.
**Doğrulanmadı:** iPhone'da onboarding sonrası ekranlar, bildirim izni, yedek, PDF, gerçek Plus satın alma (Apple üyeliği gerekir). Android release (R8) APK'sı iOS hazırlığı değişikliklerinden sonra **hiç derlenip telefonda denenmedi** (CI emülatör duman testi yeşildi).

## Bekleyenler (kullanıcıdaki bağımlılıklar)
1. ~~Apple Developer ödemesi onayı~~ (tamam; iOS yayında) → kalan: App Store Connect'te uygulama (`akinai.minikgurme`, ad "Minik Gurme") + abonelik grubu + ürünler `minikgurme_plus_monthly`, `minikgurme_plus_yearly`; Codemagic `ios-testflight` iş akışı (App Store Connect API anahtarı entegrasyonu "Minik Gurme ASC", `APP_STORE_APPLE_ID` değişkeni); TestFlight'ta satın alma denemesi.
2. **Google Play kimlik doğrulaması** (Google e-posta gönderecek) + "satıcı statüsü" + telefon doğrulama → sonra Play Console'da uygulama oluştur, `docs/store` içeriklerini yükle, abonelik ürünleri (aynı iki kimlik), veri güvenliği formu, **12 test kullanıcısıyla 14 gün kapalı test**, yükleme için **AAB** ("AAB derle" denince).
3. Firebase: Authentication › Anonim ve Firestore kuralları (`docs/firestore.rules`) **yayında**; kendini moderatör yapmak için `mods/<uid>` belgesi (uygulamada Ayarlar › Topluluk › Topluluk kimliğim).
4. `LegalTexts.CONTACT_EMAIL` dolu; ayrı destek adresi açılırsa değiştirilip `python3 tool/build_site.py` çalıştırılır.

## Sıradaki önerilen işler
- **Yapıldı, Codemagic'te doğrulanmadı:** (a) onboarding alt boş şeridi — alt kenar boşluğu artık kaydırılan içeriğin sonunda
  (`windowInsetsBottomHeight(navigationBars)`); (b) Codemagic "Ana ekranlar" adımı — `TestHooks` (`-mgDemo 1 -mgLang en -mgTab foods100`)
  ile formu örnek profille geçip TR/EN × 6 sekmenin ekran görüntüsünü alır. Codemagic'te bu dalı (`ccr-2e754343-d9gh2t`) seçip
  "iOS derleme kontrolü" çalıştırılmalı, `shots/*.png` incelenmeli.
- **Tarifler 2026-11-14:** 10/11/12+ ay için 16 yeni tarif (toplam 35), filtrelerde ayrı "11+ Aylık" ve "12+ Aylık"; çeviri testi `recipesTranslated`.
- **Hukuki risk azaltma 2026-11-14:** tarif detayında alerjen kartı (`RecipeAllergens`) + uyarı, Ayarlar › Kaynaklar (`LegalTexts.sources`, web: kaynaklar.html/sources.html), "pediatrik" iddiaları yumuşatıldı. Kullanıcıya öneri: içerik bir çocuk doktoru/diyetisyene kontrol ettirilsin, koşullara avukat baksın.
- **2026-11-15 sadeleştirme + yeni özellikler** (rapor: `docs/RAKIP-ANALIZI.md`): 3 Gün Kuralı 100 Gıda sekmesinde (`foods_section_allergen`),
  Rehber tek seviye; Tarifler tek satır filtre + "Filtrele" penceresi (varsayılan "Bebeğime Uygun"); Günün Menüsü yaşa uygun (`PediatricRecipesData.menuFor`)
  ve Plus'ta haftalık planın bugünü (`WeeklyPlan.today`); sepet Tarifler'de (`open_shopping`); moderatör kimliği: Ayarlar'da sürüm yazısına 5 dokunuş.
  Yeni: alerjen sürdürme (`util/AllergenSafety.kt`, Bugün uyarısı), ilk açılışta alerji riski sorusu (`AllergyRisk`, Ayarlar › Bebek'te değiştirilir),
  yaşa göre servis çizimleri (`util/ServeShape.kt` metinden otomatik + `ServeShapeIcon` Canvas). Sonraki adaylar raporda ⭐⭐.
- Kullanıcı isterse: Tarifler simgesi alternatifi, kuzu eti/tavuk ciğeri ve bal kabağı/bezelye görselleri, Android'e "APK derle".

## Önemli teknik dersler (ayrıntı SKILL.md'de)
- GitHub Actions macOS makineleri bu hesapta atanmıyor → iPhone derlemesi **yalnızca Codemagic** (`codemagic.yaml`, kökte olmak zorunda). Codemagic bu depoya bağlı; dal `ccr-2e754343-d9gh2t` (eski: `ccr-bceb93e8-r8e22i`), iş akışı "iOS derleme kontrolü (imzasız)". Varsayılan dalın eski `codemagic.yaml`'ı başka uygulamaya ait, onu seçme.
- iOS simülatör derlemesi `ARCHS=arm64` ile (x86_64 hedefi yok; yoksa `syncComposeResourcesForIos` "no value" hatası).
- CI'da `cmd | xcpretty` hatayı yutar → `set -o pipefail`. Yeşil derleme kanıt değildir; uygulamayı simülatörde aç + ekran görüntüsü.
- Compose BOM 2025.10.01 ↔ Compose Multiplatform 1.9.3 eşleşmeli. Room 2.8.4 KMP: `@Database` companion'ında kod olmasın.
- Robolectric: `PdfDocument` ve dialog+TextField (ekran niteleyicili) sorunlu; Compose kaynakları için `TestResources.init()`.
- CI botu `docs/screenshots` commit'i atar → push reddedilirse `git pull --rebase origin <dal>`.
- Test/ekran görüntüleri: `StoreScreenshotsTest` (mağaza), `AppSmokeTest` (genel), `CommunityTest`, `RestCommunityEmulatorTest` (Firebase emülatörü ile; `npx firebase emulators:exec`).
