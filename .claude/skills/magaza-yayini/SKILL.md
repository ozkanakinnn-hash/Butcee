---
name: magaza-yayini
description: Uygulamayı Google Play ve Apple App Store'a yayınlama — imzalı AAB (telefon + Wear OS), test kanalına güncelleme olarak yükleme, Mac/iPhone olmadan GitHub Actions ile App Store'a imzalı yükleme (geçici dağıtım sertifikası), App Store Connect ve Play Console'da kullanıcıyı adım adım yönlendirme, mağaza metinleri ve ekran görüntüleri. "Play'e yükle", "App Store'a gönder", "yeni sürüm/kod hazırla", "AAB gönder", "TestFlight" isteklerinde kullan.
---

# Mağaza yayını (Play + App Store)

Kullanıcı: Özkan (Türkçe konuş). Cihazı Android telefon; **Mac ve iPhone yok** — iOS işlemleri bulutta, kullanıcı tarayıcıdan yapar.
Uygulama kodu Android'de Kotlin/Compose, iOS'ta SwiftUI + XcodeGen (`ios/project.yml`). Ayrıntılı geçmiş: `android-compose-app` becerisi.

## Başka depoya taşıma
Bu klasör kendi kendine yeter. Yeni depoda: `bash .claude/skills/magaza-yayini/kur.sh <hedef-depo-yolu>`
→ beceriyi `<hedef>/.claude/skills/` altına, iOS şablonlarını `<hedef>/ios/scripts/` ve `.github/workflows/` altına kopyalar (var olanın üzerine yazmaz).

## Kalıcı kurallar
- Paket adı: `akin.ai<N>` (Android applicationId = iOS bundle id; widget `akin.ai<N>.widget`, App Group `group.akin.ai<N>`).
  1) Haber Akışı (`akinai.app1` — eski düzen; Flutter, kodu `claude/haber-akisi-2026-11` dalında `news-aggregator/`) 2) Ezan & Vakit (`akin.ai2`) 3) İşimBu (`akin.ai3`) 4) Waffle Ustası (`akin.ai4`, kullanıcı teyidi bekliyor) 5) Makara (`akin.ai5`) 6) Buka (`akin.ai6`) 7) Nazarella (`akin.ai7`) → yeni uygulama `akin.ai8`. **Numarayı vermeden önce Apple'a sor**: herhangi bir `asc_durum.py` çalışması kayıtlı bütün `akin.ai` kimliklerini yazar (başka oturum aynı numarayı almış olabilir; Aralık 2026'da oldu). Yayından sonra değişmez: kullanıcıya teyit ettir.
- Gizli dosyalar ASLA depoya girmez, şifre sohbete/loga yazılmaz: `*.jks`, şifre dosyası, `google-services.json`, `.p8`. Kullanıcıya "değerleri sohbete yazma, yalnızca GitHub sırlarına gir" de.
- Gizlilik/destek sayfaları: `ozkanakinnn-hash/Butcee` deposu `gh-pages` dalı, uygulama başına klasör → `https://ozkanakinnn-hash.github.io/Butcee/<uygulama>/privacy-policy.html` ve `support.html`. gh-pages'e göndermek için kullanıcıdan açık izin al.
- Açıklamada yalnız o platformda olan özellikleri yaz (Apple 2.3.1). Başka markanın adını anahtar kelimeye koyma.
- Kullanıcı yönlendirirken: tek seferde 3–5 kısa adım, düğme adlarını ekranda göründüğü dilde (çoğunlukla İngilizce) **kalın** yaz, kopyalanacak metni ayrı kod bloğunda ver. Ekran görüntüsü atarsa önce ne gördüğünü söyle, sonra tek sonraki adımı ver.

## A) Google Play — yeni sürüm (güncelleme olarak inmesi için)
1. `gradle.properties`: `APP_VERSION_CODE` +1 (öncekinden **büyük** olmalı; reddedilen yüklemeden sonra da artır), `APP_VERSION_NAME`.
   Wear aynı ilanda: wear kodu `1_000_000 + APP_VERSION_CODE`.
2. Testler: `./gradlew --max-workers=1 :app:testDebugUnitTest` (Maven 429 / Robolectric indirme hatasında 45 sn bekleyip tekrar).
3. İmzalı paket (anahtar ve şifre kullanıcının yüklediği dosyalardan; şifreyi `grep -oP` ile değişkene al, ekrana basma):
   `KEYSTORE_PATH=$PWD/my-upload-key.jks STORE_PASSWORD=$PW KEY_PASSWORD=$PW ./gradlew --max-workers=1 :app:bundleRelease :wear:bundleRelease`
   build.gradle.kts: `signingConfigs.release { storeFile=file(env KEYSTORE_PATH); keyAlias="upload"; şifreler env'den }`.
4. **Güncelleme kontrolü (her teslimde tabloyla kullanıcıya bildir):**
   - paket adı aynı: `grep -oE 'package=|versionCode=' <modül>/build/intermediates/merged_manifest*/release/**/AndroidManifest.xml`
   - imza aynı: `keytool -printcert -jarfile x.aab | grep SHA1` → önceki sürümle aynı parmak izi (Ezan & Vakit: `E5:7E:0E:27:…:0F:A5`)
   - veri kaybı yok: Room/SQLite şeması değiştiyse migration yaz; SharedPreferences anahtarlarını yeniden adlandırma.
5. Dosya adı: `<Ad>-<paket>-v<ad>-kod<kod>.aab` → scratchpad/out → SendUserFile (display attach).
6. Kullanıcıya: Play Console → **Test ve yayınla → Kapalı test → (mevcut kanal) → Yeni sürüm oluştur** → AAB yükle (saat AAB'si önceki yere) → sürüm notu → incelemeye gönder. Yeni kanal açtırma (testçiler eski kanalda).
   Yeni kişisel hesapta üretim öncesi 12 testçi / 14 gün kapalı test zorunlu.
7. Mağaza metni değiştiyse `docs/store/magaza-metni.md`'yi güncelle ve hangi satırı değiştireceğini söyle.

Play hataları: Billing kitaplığı ≥ 8 (`billing-ktx` 8.x); sürüm notu etiketi varsayılan dille aynı (`<tr-TR>`); yerel sembol uyarısı engelleyici değil; `USE_EXACT_ALARM` yalnız alarm uygulamalarına.

### Google Play'i API ile doldurma (Waffle Ustası: `Waffle-Ustasi/play/play_magaza.py` + `.github/workflows/waffle-ustasi-play.yml`) — Aralık 2026 API tanımıyla doğrulandı
- API YAPAR: mağaza metni, görseller, .aab yükleme, kanal/sürüm, veri güvenliği (CSV), testçi Google grupları. AdMob API: uygulama/reklam birimi (v1beta, sınırlı erişim).
- API YAPAMAZ (kullanıcı konsoldan): uygulama açma, İLK .aab yüklemesi, içerik derecelendirmesi, hedef kitle, reklam beyanı, gizlilik URL'si; AdMob izin (GDPR) mesajı.
- Gerekli: Play Console'a davet edilmiş hizmet hesabı JSON'u → GitHub sırrı `PLAY_SERVICE_ACCOUNT`. Bir kez kurulur, hesaptaki her uygulamada çalışır (uygulama izni verilerek).
- Kaydederken önce `changesNotSentForReview=true` dene; taslak uygulamada kabul edilmez, düz commit yapılır. Yayında sürüm varsa düz commit incelemeye gönderir → kullanıcı onayı olmadan yapma.

## B) App Store — Mac'siz yükleme (ÇALIŞAN yöntem, Kasım 2026)
Şablonlar: `templates/ios-release.yml`, `templates/asc_signing.py`.
- `macos-15-intel` + en yeni Xcode → XcodeGen → `asc_signing.py setup`: App Store Connect API ile geçici **DISTRIBUTION** sertifikası + her bundle id için **IOS_APP_STORE** profili + geçici keychain → `xcodebuild archive` (Manual, "Apple Distribution") → `-exportArchive` (destination upload) → `cleanup` sertifika/profilleri siler.
- `project.yml`: hedeflerde `PROVISIONING_PROFILE_SPECIFIER: "$(APP_PROFILE)"`, uzantılarda `"$(PROFILE_2)"` …; `CODE_SIGN_STYLE: Automatic` kalabilir (CI komut satırında Manual'a çevrilir).
- **Otomatik imza kullanma**: cihaz kaydı olmayan hesapta "Your team has no devices" hatası verir.
- Sırlar (depo başına): `APPLE_TEAM_ID`, `ASC_KEY_ID`, `ASC_ISSUER_ID`, `ASC_PRIVATE_KEY`. API anahtarı **Admin**. `.p8` yalnız bir kez indirilir — kullanıcıya sakla dedirt. Aynı anahtar hesaptaki bütün uygulamalarda çalışır.
- Telefondan yapıştırılan .p8 tek satıra döner → iş akışı PEM'i yeniden sarar. Android .p8'i açamaz: uzantıyı `.txt` yaptır.
- Tetik: Actions → Run workflow, ya da `ios/RELEASE_VERSION` değiştirip göndermek (kullanıcı yerine başlatmak için). Yapı no = `github.run_number`.
- Sertifika sınırı hatası → developer.apple.com → Certificates'ta eski "Apple Distribution"ları iptal ettir.
- İşlem 20–40 dk + Apple işlemesi 10–30 dk; yapı TestFlight'ta görünür. İnceleme genelde 24–48 saat.

### Flutter uygulamasında (Haber Akışı kalıbı: `.github/workflows/news-ios-release.yml`) — ÇALIŞTI: 1.0.0 (yapı 6) 20 Kasım 2026, ~24 dk
- `runs-on: macos-26` (Firebase iOS SDK Swift 6.2 → Xcode 26). `flutter build ios --release --no-codesign --build-name/--build-number --dart-define=…`
  (Pod'lar + Generated.xcconfig) → imza ayarları **yalnızca Runner hedefine** pbxproj'a yazılır (CODE_SIGN_STYLE Manual, DEVELOPMENT_TEAM,
  "Apple Distribution", PROVISIONING_PROFILE_SPECIFIER; komut satırından verilirse Pod hedefleri "does not support provisioning profiles" der)
  → `xcodebuild -workspace Runner.xcworkspace archive` → exportArchive upload. Entitlements `aps-environment` CI'da `production` yapılır.
- `asc_signing.py` ek özellikler: `BUNDLE_CAPABILITIES=PUSH_NOTIFICATIONS` → bundle kimliği yoksa API ile kaydedilir, yetenek açılır;
  `REQUIRE_APP_RECORD=1` → App Store Connect'te uygulama kaydı yoksa "UYGULAMA_KAYDI_YOK" ile durur (uygulama kaydı API ile oluşturulamaz → kullanıcı New App).
- Firebase iOS ayarı elle kopyalanmaz: `firebase_ios_config.py` servis hesabıyla (FIREBASE_SERVICE_ACCOUNT sırrı) Firebase Management API'den
  iOS uygulamasını oluşturur/bulur, `GoogleService-Info.plist` değerlerini maskeli GITHUB_ENV'e yazar → `--dart-define=FIREBASE_IOS_*`.
  APNs anahtarı (.p8) Firebase'e yalnızca konsoldan yüklenir (kullanıcı işi).
  Telefondan yapıştırılan servis hesabı JSON'u bozuk gelir (sarılmış satırlar, `\` + satır sonu + `n`): katı JSON okuma yerine
  sunucudaki `scripts/init-admin.js` onarım mantığı (olduğu gibi → satır sonu kaçışla → sarmayı sil, anahtarı base64'ten yeniden kur).
- `macos-26` etiketi Kasım 2026'da kuyrukta 12+ dk sunucu alamadı → `macos-15-intel` (Xcode 26 var) kullan.
- App Store görselleri: Play için `flutter test tool/promo/capture.dart` ile yakalanan gerçek ekranlar → Playwright ile 440×956 @3x
  iPhone çerçevesi (dynamic island, 9:41) → 1320×2868. Çerçeve ekranı yakalanan ekranın oranında olsun (alt menü kesilmesin).

### Kotlin Multiplatform (Compose MP) uygulamasında (Minik Gurme kalıbı: `.github/workflows/minik-gurme-ios-release.yml`) — ÇALIŞTI 21 Kasım 2026
- `macos-15-intel` + `actions/setup-java` 21 + XcodeGen; `local.properties`'e `sdk.dir=$ANDROID_HOME` (Gradle projesi Android eklentisi ister).
  Xcode ön-derleme betiği `./gradlew :shared:embedAndSignAppleFrameworkForXcode` çalıştırır; tek hedef olduğu için imza ayarları komut satırından
  (`CODE_SIGN_STYLE=Manual … PROVISIONING_PROFILE_SPECIFIER=$APP_PROFILE`). Kotlin/Native yayın derlemesi Intel'de ~30 dk → timeout 120.
- İlk sürüm aboneliksiz: ortak kodda `PlusManager.purchasesEnabled` bayrağı; iOS'ta kapalıyken kilitli/satın alınamayan öğe gösterme (Apple 2.1/3.1.1).
- Mağaza görselleri: Robolectric ekran testinin kopyası `qualifiers = "w402dp-h874dp-xxhdpi"` → doğrudan 1206×2622 ham ekran.
'te kullanıcıyı yönlendirme (2026 arayüzü)
Sıra (`templates/APPLE-HESAP-REHBERI.md`): Developer Program (Bireysel, 99$) → Team ID → Identifiers (App Group, App ID'ler, widget) → **Business**: Paid Apps sözleşmesi, banka, W-8BEN, DSA → New App → API anahtarı → GitHub sırları → AdMob iOS → sürüm sayfası → yükleme → Submit.
- Menü: uygulama adının yanındaki **›** → General (App Information, App Compliance, **App Review**), Trust & Safety (**App Privacy**). Sürüm: "1.0.0 Prepare for Submission".
- "Add for Review" eksik listesi: Content Rights, Primary Category (boş kalabiliyor), **Privacy Policy URL her dil için ayrı**, "Sign-in required" işaretli kalmışsa kaldır. Sonra **Draft Submission → Submit for Review**.
- Açıklamada emoji ve `→` "invalid characters" hatası verir. Ekran görüntüsü 6,9" **1320×2868**; yalnız "medium display" yuvası açıksa **1206×2622**.
- Banka (Türkiye): IBAN değil **Banka kodu + Şube kodu + 7 haneli hesap no**; hesap sahibi adı Apple hesabıyla aynı.
- W-8BEN: Foreign TIN = TCKN, Treaty ülkesi Türkiye. DSA: reklam/satın alma varsa **Trader** (AB'de iletişim bilgisi görünür).
- App Privacy (AdMob varsa): yaklaşık konum, cihaz kimliği (tracking **Evet**), ürün etkileşimi, reklam verisi, çökme/performans/diğer tanılama; hiçbiri kimliğe bağlı değil.
- Yaş: hepsi None, reklam Evet → 4+. Ürünü olmayan Premium ekranını ilk sürümde bayrakla gizle (2.1 reddi). Abonelikte EULA + gizlilik bağlantısı + "Geri yükle" şart (3.1.2).
- In-App Purchase için önce Paid Apps sözleşmesi + banka onayı (~24 saat).

## D) Ekran görüntüleri
- iOS: `templates/appstore_shots.ornek.sh` kalıbı — simülatör "iPhone … Pro Max", `simctl status_bar override --time 9:41`, @AppStorage değerleri `-anahtar DEĞER` başlatma argümanıyla (tema, demo verisi, saat), ısınma açılışı + boş kare kontrolü. İş akışı `macos-15-intel`, sonuç `docs/appstore/raw/{tr,en}` dalına commit.
- Görüntülerde kişisel ad olmasın ("Merhaba Özkan" yerine saate göre "Hayırlı Akşamlar"); uygulamanın renk temalarını görüntülere dağıt.
- Play: Robolectric ile ekran render testleri (`StoreShotsTest` kalıbı) + tanıtım videosu (`android-compose-app` → "Play tanıtım videosu").

## Teslim kontrol listesi
- [ ] Testler geçti, sayısını söyle
- [ ] Sürüm kodu arttı, paket adı ve imza aynı (tabloyla)
- [ ] Değişiklikler commit + çalışılan dala push
- [ ] AAB'ler gönderildi + Play adımları + sürüm notu metni
- [ ] Mağaza metni değiştiyse kopyalanabilir blok
- [ ] Öğrenilen yeni hata/çözümü bu dosyaya ekle

## App Review "2.1 Information Needed" (ekran kaydı + 6 soru) — kanıtlanmış yol
- Apple **gerçek cihazda** ekran kaydı ister; simülatör kaydı (XCUITest/integration_test + `simctl recordVideo`) 1,5 saat sürüyor ve klavye tanıtımı, boş topluluk gibi engellere takılıyor → **kullanıcıya TestFlight ile ödünç iPhone'da çektir**.
- TestFlight: ASC → App → TestFlight → **Create Group** (Internal) → Testers (+) kendisi → davet maili; bağlantıyı herhangi bir tarayıcıda açınca 8 haneli kod çıkar. iPhone'da TestFlight → **Kodu Kullan** (ikinci uygulamada: sağ üst profil simgesi → Kodu Kullan). Telefondaki Apple hesabı başkasının olabilir.
- Videoya giren adımları madde madde ver: uygulamayı kapalıyken kaydı başlat, ilk açılış, ana ekranlar, UGC varsa **başka kullanıcının** gönderisinde Şikâyet/Engelle (kullanıcı Android'den gönderi yazar) ve hesap silmeyi **onaylayarak** göster.
- Video alma: Google Drive bağlantısı 10 MB'a kadar indirir; büyükse dosyayı "Bağlantıya sahip herkes" yapıp GitHub Actions'ta `drive.usercontent.google.com/download?id=..&confirm=t` ile indir (bu ortamda drive.google.com engelli). WhatsApp'tan geçen video 384×832'ye düşer ama kabul edilir.
- Not + ek: ASC API (`appStoreReviewDetails` PATCH notes, `appStoreReviewAttachments`) çalışıyor. Notta "physical iPhone, TestFlight build X" yaz.
- **Yeniden gönderim API'den olmuyor** (409 "Version is not ready"): sürümü videodaki derlemeye bağla (Build → eskiyi (–), yeniyi ekle), App Review'da Apple mesajına **Reply**, sonra **Resubmit to App Review** (kullanıcı UI'da yapar) → "Waiting for Review".
- `workflow_dispatch`-only iş akışı varsayılan olmayan dalda kayıtlı değildir (404): bir kez `push` tetikleyicisiyle gönder, sonra sayısal workflow id ile dispatch et.

## Godot oyunu (Waffle Ustası kalıbı, Aralık 2026)
- Tek komut: `tools/yayin/derle.sh test X.apk` (Google test reklamlı) · `yayin X.aab` (gerçek kimlikler `data/ads.json`'dan) · `yayin X.aab reklamsiz`. Geçici kopyada derler, depoya dokunmaz; imza `KEYSTORE_PATH/KEY_ALIAS/KEYSTORE_PASSWORD` ortamından.
- Kimlik yoksa/hatalıysa yayın derlemesi durur. Hata ayıklama derlemesi her zaman Google demo birimini kullanır; gerçek reklamı kendi telefonunda tıklama.
- AdMob eklentisi kurulduktan sonra bir kez `--import` çalıştır, yoksa "Could not find base class" hatası çıkar.
- Test APK'sı büyükse `gradle_build/compress_native_libraries=true` (203 MB → 99 MB).
- Denge: `service_pace()` son günlerin servis oranına göre müşteri sayısını ayarlar; üç oyuncu hızıyla (yavaş/orta/uzman) 100 gün simüle et, yavaş oyuncunun itibarı düşmemeli.
- İlk gün adım adım yönlendirme şart; her adımın metni ekran testiyle doğrulanır (`test_first_day_guide.gd`).
- Uzun çeviriler için metni küçülten ortak düğme/yazı yardımcısı kullan; Almanca ve Arapça ekranları mutlaka gör. OptionButton RTL'de `*_mirrored` stil ister.
- Mağaza ekranları: `tools/yayin/magaza_gorselleri.gd` (xvfb + gl_compatibility, 1920×1080, TR/EN).

### Godot iOS (Waffle Ustası, `.github/workflows/waffle-ustasi-ios-release.yml` + `-ios-asc.yml`)
- ÇALIŞTI 22 Aralık 2026 (Waffle Ustası 1.1.0, yapı 3): kullanıcı New App açar → `durum` ile kayıt doğrulanır → `waffle-ustasi-ios-release.yml` (`yukle=true`) ve
  `waffle-ustasi-ios-asc.yml` (`islem=magaza`) AYNI ANDA başlatılır; `magaza` yapının işlenmesini bekleyip bağlar. Toplam ~15 dk.
- `macos-15` kuyruğu 30+ dk sunucu vermedi → simülatör dahil her iş `macos-15-intel` (ARCHS=x86_64).
- Artifact indirme bu ortamda engelli: `islem=ekran` simülatör görüntülerini küçültüp günlüğe base64 yazar, oradan okunur.
- Açılışta Godot logosu çıkmasın: `storyboard/custom_image@2x/@3x` ile kendi logonu ver.
- Yeni uygulamada `appPriceSchedule` ve `appAvailabilityV2` GET 404 döner; normaldir, POST ile oluşturulur.
- Xcode projesi **Linux'ta** üretilir (`application/export_project_only=true`, şablon olarak yalnız `ios.zip` yeter); macOS yalnız arşiv/simülatör için gerekir. Takım kimliği boşsa Godot dışa aktarmaz → yer tutucu ver, gerçeğini `xcodebuild DEVELOPMENT_TEAM=` ile geç.
- Info.plist: boş `NSCamera/NSPhotoLibraryUsageDescription` anahtarlarını sil; mikrofon metni dolu olsun (motor sembolü içeriyor). Godot `ITSAppUsesNonExemptEncryption`'ı kendisi ekler, ikinci kez ekleme.
- `privacy/*_access_reasons` bit maskesi: dosya zamanı 2=C617.1, açılış süresi 1=35F9.1, disk 1=E174.1, kullanıcı ayarları 4=CA92.1.
- Simge 1024×1024 ve saydamsız olmalı; 192 px simgeyi büyütme, logodan yeniden üret.
- Reklam kimliği yoksa reklam düğmesi hiç görünmesin (`ads.offered`): ölü düğme Apple 2.1 riski.
- `asc_kimlik.py` bundle kimliğini kaydeder; uygulama kaydını (New App) ve **App Privacy** anketini yalnız kullanıcı yapabilir. `asc_magaza.py` gerisini doldurur, inceleme iletişimini hesaptaki başka uygulamadan alır (herkese açık günlüğe yazmadan), incelemeye göndermez.
- Yatay oyun görselleri: 2868×1320, `appstore_cerceve.py`.

## AdMob'lu Godot oyunu iPhone'da (Waffle Ustası 1.1.1, Aralık 2026)
- Hat: `Waffle-Ustasi/tools/ci/ios_reklam.py gercek|deneme|kapali SÜRÜM` geçici kopyayı hazırlar; `waffle-ustasi-ios-release.yml` girdisi `reklam`. `deneme` paketi (Google örnek birimleri) asla yüklenmez.
- Poing eklentisi 5.1.0, Godot 4.7: Swift paketi yaması `call_deferred` ile yapıldığı için `--headless` dışa aktarmada **hiç uygulanmaz**, hata da vermez. Dışa aktarmadan sonra `pbxproj_service.gd.patch(...)` ayrıca çalıştırılır (`ios_spm_yama.gd`) ve pbxproj'da `PoingGodotAdMobDeps in Frameworks` aranır.
- Swift paketi varken imza ayarlarını `xcodebuild` komut satırından verme; yalnız uygulama hedefine, pbxproj içine yaz.
- iOS için AdMob'da **ayrı uygulama ve ayrı birimler** gerekir (Android kimlikleri kullanılamaz). Otomatik reklam için birim türleri: Geçiş (Interstitial), Uygulama açılışı (App open), Ödüllü (Rewarded).
- İzleme izni (ATT) istenmiyorsa reklam isteğine `npa=1` ekle. App Privacy: yaklaşık konum, cihaz kimliği, ürün etkileşimi, reklam verisi, çökme, performans, diğer tanılama; amaç üçüncü taraf reklam + geliştirici reklamı + analiz. Google bildirimi ilk dördünü "kimliğe bağlı" sayar.
- App Privacy yanıtı API ile değiştirilemez; reklamlı sürüm yayına çıkmadan kullanıcı günceller. Güncellemede `whatsNew` zorunlu (ilk sürümde yazılamaz), yaş beyanında `advertising` = true.
- Otomatik reklam kuralları: iş/oyun ortasında değil doğal geçişte; aralarında en az 1 dk; kendi açtığımız bağlantıdan dönüşte açılış reklamı gösterme; süreyi `unix time` ile ölç (monotonik saat uykuda durur); açılış reklamı 4 saatte, geçiş 1 saatte bayatlar.
- Değerlendirme düğmesi: mağaza yıldız sayfasını aç (`itms-apps://apps.apple.com/app/id<NO>?action=write-review`). Düğmeye `requestReview` bağlama, ödül verme, "beğendin mi" diye eleme yapma. Mağaza numarası = App Store Connect uygulama kimliği.
- İlk gönderim 22 Aralık 2026'da yapıldı, ertesi gün onaylandı.

## Yayındaki iPhone oyununa reklamlı güncelleme (Waffle Ustası 1.1.1, Aralık 2026 — ÇALIŞTI)
- Sıra: AdMob kimlikleri → simülatörde Google örnek reklamı → gerçek kimlikle yükleme → mağaza bilgisi + yapı bağlama → gönderme (`asc_gonder.py`, yalnız açık onayla) → onaydan sonra kullanıcı **Release This Version**.
- Yayındaki uygulamada düzenlenebilir `appInfos` kaydı yoktur: API'de **önce yeni appStoreVersions kaydını aç**, sonra ad/kategori/yaş yaz. `whatsNew` güncellemede zorunlu, ilk sürümde yasak.
- Kullanıcının elle yaptığı üç iş (API yok): App Privacy, AdMob birimleri, AdMob → Gizlilik ve mesajlaşma → Avrupa tüzükleri mesajı ("İzin vermeyin" seçilmeden **Yayınla** gri kalır).
- App Privacy, ATT istemeyen ve yalnız `npa=1` isteyen uygulama: konum/cihaz kimliği/etkileşim/reklam verisi = üç amaç, linked Yes; performans/diğer tanılama = üç amaç, linked No; çökme = Analytics, linked No; tracking hep No.
- Simülatör reklam denemesi: Godot `print` çıktısı `simctl launch --console-pty`'ye düşmez → uygulama kabındaki `Documents/logs/godot.log` okunur. Sunucu 1–3 kare/sn çizer: gerçek saatle bekle, "request timeout" (kod 5) olursa yeniden iste, ekran görüntüsüyle doğrula.
- Poing AdMob 5.1.0 iPhone'da açılış reklamının "showed" olayını hiç göndermez (impression ve dismissed gelir): akışı "showed"a bağlama.
- "The job was not acquired by Runner": Mac sunucusu bulunamadı, hata değil → `rerun-failed-jobs`.

## Yeni depoda sır istemeden iPhone hattı (Nazarella, Aralık 2026)
- Apple sırları Butcee deposunda var, yeni depoya yeniden girdirme: hat Butcee'de durur (`.github/workflows/nazarella-ios.yml`), oyunun **herkese açık** deposunu `git clone` ile indirir. Girdi `islem`: durum | kimlik | dene | yukle | testflight.
- İş akışı `push` + `paths` ile kendini kaydettirir (yalnız `durum` çalışır), sonra sayısal kimliğiyle başlatılır.
- `asc_testflight.py`: yapının işlenmesini bekler, iç test grubunu kurar, hesap sahibini testçi yapar, deneme notunu yazar.
- Deponun görünürlüğü (gizli/açık) buradan değiştirilemez (403): kullanıcı GitHub → Settings → General → Danger Zone → Change visibility.
- Kullanıcıya kalan iki iş: görünürlük ve App Store Connect'te New App. Bundle ID listede çıksın diye önce `kimlik` çalıştır.

## Godot oyununda iPhone satın alma (Nazarella 1.1, Aralık 2026 — oyun tarafı bitti, gerçek ödeme henüz denenmedi)
- Eklenti: `hrk4649/godot_ios_plugin_iap` **0.5.0** (MIT, StoreKit 2, iOS 15+). 0.4.0 işlemi jeton verilmeden kapatır; kullanma. 0.5.0 paketi Godot 4.8 içindir → 4.7.2 için kaynaktan derle (`nazarella-eklenti.yml`). `GodotApplePlugins` iOS 17 ister.
- Sıra: `setAutoFinish=false` → `startUpdateTask` → `proceedUnfinishedTransactions`; ödeme gelince ürünü ver → diske yaz → `finishTransaction`. Yanıt arka iş parçacığından gelir: `CONNECT_DEFERRED`.
- İşlem numarasını **metin** olarak sakla (JSON sayısı 19 haneyi bozar); aynı numara ikinci kez ürün vermez. Disk yazılamazsa geri al, işlemi açık bırak.
- Fiyatı koda yazma, `displayPrice` göster. Ürün listesi gelmezse dükkânı gizle.
- Jeton = tüketilir ürün: geri yükleme gerekmez. Reklamsız = kalıcı ürün: "geri yükle" düğmesi şart. İlk ürünler bir uygulama sürümüyle birlikte incelemeye gider.
- Aynı arayüzlü sahte dükkân + sahte video ile vazgeçme, veli onayı, çift gelen işlem, yarıda kapanma ve disk hatası telefon olmadan denenir (`nazarella/tests/shop.gd`).
- App Store hattı: `yukle` ve `magaza` aynı anda başlatılır; ~20 dakikada yapı bağlanır. Bitince ayrı bir `durum` çalıştırıp Apple'dan doğrula.
- Simülatörde `print` işaretleri yayın derlemesinde bellekte bekler: deneme projesine `run/flush_stdout_on_print=true` ekle.
- Ürünler API ile açılır: `asc_urunler.py` + `ios/magaza/urunler.json` (ÇALIŞTI 24 Aralık 2026). Sıra: `POST /v2/inAppPurchases` → `/v1/inAppPurchaseVersions` → `/v2/inAppPurchaseLocalizations` (ilişki `version`) → `inAppPurchaseAvailabilities` → `inAppPurchasePriceSchedules` (taban USA, `manualPrices`) → inceleme görseli. Sonuç `READY_TO_SUBMIT` olmalı. Kimlik kalıcı: önce kullanıcı onayı.
- İncelemeye gönderme: `islem=gonder` (`asc_gonder.py`), yalnız kullanıcı "gönder" deyince; Nazarella 1.0 böyle gönderildi, ilk sürümde de çalışıyor.
- Satın alma + AdMob aynı pakette çalışıyor (Nazarella 1.1.0, 25 Aralık 2026: imzalı paket, simülatörde Apple'dan 4 ürün, Google örnek reklamı açıldı). Kurulum: `nazarella/tools/ci/ios_reklam.py` + `nazarella-ios.yml` girdisi `reklam`. Simülatörde video siyah çıkar, ödül alınamaz, ilk istekler zaman aşımına uğrar: kapatma/ödül ve gerçek satın alma TestFlight'ta denenir.
- Yayınlanmamış uygulama için de AdMob'da uygulama ve birim açılır ("mağazada listeleniyor mu?" → Hayır); yayından sonra mağaza kaydına bağlanır. app-ads.txt yayıncıya aittir, yeni uygulamada tekrar gerekmez.
- `yukle` paketi `print`i bellekte tutar: simülatör adımında günlük işareti bekleme (60 dk boşa gitti), yalnız oyunun açık kaldığına bak.
