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
  1) Haber Akışı (`akinai.app1` — eski düzen; Flutter, kodu `claude/haber-akisi-2026-11` dalında `news-aggregator/`) 2) Ezan & Vakit (`akin.ai2`) 3) İşimBu (`akin.ai3`) 4) Waffle Ustası (`akin.ai4`, kullanıcı teyidi bekliyor) → yeni uygulama `akin.ai5`. Yayından sonra değişmez: kullanıcıya teyit ettir.
- Gizli dosyalar ASLA depoya girmez, şifre sohbete/loga yazılmaz: `*.jks`, şifre dosyası, `google-services.json`, `.p8`. Kullanıcıya "değerleri sohbete yazma, yalnızca GitHub sırlarına gir" de.
- Gizlilik/destek sayfaları: `ozkanakinnn-hash/Butcee` deposu `gh-pages` dalı, uygulama başına klasör → `https://ozkanakinnn-hash.github.io/Butcee/<uygulama>/privacy-policy.html` ve `support.html`. gh-pages'e göndermek için kullanıcıdan açık izin al.
- Açıklamada yalnız o platformda olan özellikleri yaz (Apple 2.3.1). Başka markanın adını anahtar kelimeye koyma.
- Kullanıcı yönlendirirken: tek seferde 3–5 kısa adım, düğme adlarını ekranda göründüğü dilde (çoğunlukla İngilizce) **kalın** yaz, kopyalanacak metni ayrı kod bloğunda ver. Ekran görüntüsü atarsa önce ne gördüğünü söyle, sonra tek sonraki adımı ver.

## ⛔ YÜKLEMEDEN ÖNCE ZORUNLU ÇÖKME KAPISI (her sürümde, istisnasız)
Ders (Aralık 2026, Ezan & Vakit): 9–12. sürümlerde tanıtım (ilk açılış) ekranı `painterResource(R.mipmap.ic_launcher)` yüzünden
Android 8+ cihazlarda açılır açılmaz çöktü; yeni yükleyenlerin ~%42'si (≈57 kişi) uygulamayı hiç açamadı. Testler ekranları tek tek
açtığı, uygulamayı **baştan başlatan** test olmadığı ve sürüm doğrudan üretime gittiği için yakalanmadı. Kullanıcı: "Bir daha böyle hata istemiyorum."
Aşağıdakilerden biri başarısızsa **yükleme yapma**, önce düzelt:
1. **Gerçek açılış testi** — `AppLaunchTest` (şablon: `AppLaunchTest.kt.sablon`): `Robolectric.buildActivity(MainActivity).setup()` +
   ana döngüyü ~15 sn ilerlet; iki durum: **yeni kurulum** (onboarding tamamlanmamış, boş veri) ve **eski kullanıcı** (ayarlar dolu).
   Yeni bir ilk-açılış yolu/izin ekranı/tanıtım adımı eklendiyse teste o durumu da ekle. Yeni uygulamada bu test ilk gün yazılır.
2. **Tam test paketi** yeşil (sayısını söyle). Maven 429 verirse init betiğiyle `maven-central.storage-download.googleapis.com/maven2` aynasını öne al; Robolectric `android-all-instrumented` jar'ını da aynadan `~/.m2`'ye indir (sha512 doğrula).
   Ardından `android-acilis-denemesi.yml` (API 26–36, TR+EN, gerçek alarm ölçümü) çalıştır; "SONUC" satırlarında çökme/ANR 0, "VAKIT" satırlarında gecikme yok.
   Deneme betiklerinin dersleri (Aralık 2026): `hide_error_dialogs 1` ver (emülatörün "Launcher yanıt vermiyor" penceresi ekranı kapatır);
   çökme kaydı olmadan kapanmayı da hata say ve `dumpsys activity exit-info` yaz; bir adım "bulunamadı" ise önce görüntüye bak,
   betik hatası deyip geçme (ilk açılıştaki konum kusuru böyle bulundu). Android 26 ve 36 geçip 31–35 kalabilir: hepsini çalıştır.
   Konum: ağ, GPS ve fused kaynaklarını AYNI ANDA sor, ilk bulan kazansın; biri boş dönünce vazgeçme (`AutoLocation.firstFound`).
3. **Bilinen çökme kalıpları taraması** (hepsi 0 sonuç vermeli):
   - `grep -rn "painterResource(.*R\.mipmap" app/src/main` → uyarlanabilir simge çizilemez, çöker. Logo için PNG ön katman kullan.
   - `painterResource` ile kullanılan her `R.drawable.X`, `<vector>` ya da PNG/WEBP olmalı (`<shape>`, `<selector>`, `<layer-list>` çöker):
     `for f in app/src/main/res/drawable*/*.xml; do head -c 400 $f | grep -q "<vector" || echo $(basename $f .xml); done` → listede çıkanlar painterResource'ta geçmemeli.
   - `grep -rnE "requestSingleUpdate|requestLocationUpdates" app/src/main` → minSdk < 30 ise dinleyici **lambda olamaz**: Android 8–10'da
     `onStatusChanged` çağrılınca AbstractMethodError ile çöker (yayındaki 1.2.1'de vardı, Aralık 2026'da emülatör denemesi yakaladı). Dört yöntemi de yaz.
     Genel kural: sonradan varsayılan (default) yöntem eklenmiş Android arayüzlerini eski sürümde lambda ile uygulama.
   - Swift: sözlük literalinde aynı anahtar iki kez → çalışma anında çökme.
4. **Önceki sürümün Play çökme kayıtları**: `python3 tools/play_vitals.py sa.json <paket>` (Reporting API açık: ezan-vakit-10190).
   Açık bir çökme varsa bu sürümde düzeltildiğini (ve teste girdiğini) doğrula; yığın izini kullanıcıya özetle.
5. **Yayın derlemesi** imzalı + R8 açık derlenir; `-PprodAds=true`; `google-services.json` gerçekten yerinde (yoksa Firebase/Remote Config sessizce çalışmaz;
   Drive'da `google-services.json` adıyla 3 dosya var — `project_id` ile doğru olanı seç).
6. **Kademeli yayın:** önce **kapalı test / dahili test** kanalına yükle → Play'in **Ön lansman raporu** (otomatik cihaz testleri) çökme göstermiyorsa
   üretime terfi ettir. Kullanıcı acil diyorsa bile üretime en az %20 kademeli (`userFraction`) çık, 24 saat sonra vitals temizse %100.
7. **Yayından 24 saat sonra** `play_vitals.py sa.json <paket> <yeni_kod>` → TEMİZ değilse hemen kullanıcıya bildir.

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
- [ ] ⛔ Çökme kapısı 1–6 tamam (açılış testi yeni kurulum + eski kullanıcı, tarama 0, önceki sürüm vitals incelendi)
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

## Apple 4.3(a) "Spam / benzer uygulama" reddi (Ezan & Vakit dersi, Aralık 2026)
- Anlamı: hata değil, **kavram** reddi. "Doymuş" türlerde (ezan vakti, kıble, fal, el feneri, basit not…) 1.0.0 reddedildikten sonra
  aynı kavramın üstüne özellik eklemek (takip, tarif, Canlı Etkinlik) ve uzun yanıt yazmak **yetmedi**; 1.0.1 de aynı maddeden reddedildi.
- Yapılacak: uygulamanın **cevapladığı soruyu** değiştir. Ezan & Vakit'te "vakit kaçta?" yerine "bugün ne zaman boşum?" → Gün Planı.
  Yeni işlev ilk ekran, ikinci sekme, ilk açılış adımı, ilk widget, Siri, ilk üç mağaza görseli, alt başlık ve açıklamanın ilk cümlesi olmalı.
- Ana ekrandan türün klişelerini çıkar (günün sözü, geri sayım kutuları, isim önerileri, sayaçlar); araçlar "Dahası"nda kalabilir.
- Kullanılmayan SDK/izin metni bırakma (reklam, IDFA, fotoğraf…). Gizlilik sayfası, App Privacy formu ve uygulama aynı şeyi söylemeli.
- İnceleme notu ≤ 4000 karakter: önce 1 dakikalık deneme adımları, sonra izinlerin nedeni, sonra redde kısa ve dürüst yanıt (haklı noktayı kabul et,
  kavram değişikliğini anlat, telefon görüşmesi öner). "Şablon değil" gibi doğrulanamayacak iddia yazma.
- Kategori de sinyal verir: kavram değiştiyse birincil kategoriyi değiştir (`appInfos` → `primaryCategory`, `asc_metadata.py` yapıyor).
- Yine reddedilirse: App Review Board itirazı (developer.apple.com/contact/app-store/?topic=appeal), yeni özellik ekleyip hemen yeniden göndermekten önce.
- İtiraz/yanıt metni Resolution Center'a API ile yazılamaz; inceleme notuna konur.

## Mac'siz hızlı Swift denemesi (bu bulut ortamında çalışır)
- `download.swift.org` kapalı ama Docker Hub açık: `library/swift:6.1-noble` katmanı curl ile indirilip açılır (0,9 GB, 1 dk) → `swiftc`, `swift test`.
- Saf mantık dosyaları (yalnız Foundation) geçici bir pakete sembolik bağla konur, XCTest dosyası aynen çalışır (~10 sn). SwiftUI dosyaları için
  `swiftc -frontend -parse` yalnız yazım hatasını yakalar; tür hatası için CI şart.
- Bu yüzden yeni özelliğin hesabını UI'dan ayrı, saf bir dosyada yaz (örnek: `ios/RamazanRehberi/Core/DayPlanner.swift`).
- GitHub Mac sunucuları: ARM (`macos-15`, `macos-26`) yoğunlukta 15 dk sonra işi hiç başlatmadan iptal edebilir ("not acquired by Runner"); Intel de
  kuyrukta kalabilir. iOS iş akışlarına `runner` girdisi koy, ikisinde birden başlat, ilk biten sonucu kullan.
- "Failed to get background assertion for target app" (XCUITest açılışı) simülatör sorunudur; yine de aynı kodla yeniden çalıştırıp geçtiğini gör.
- İnceleme notundaki deneme adımlarını bire bir izleyen bir XCUITest yaz (`ReviewPathTests`): not ile uygulama ayrışmaz, İngilizce ekranda Türkçe kalan düğme de yakalanır.
- Mağaza görsellerini büyütüp oku: tekil/çoğul ("1 prayers"), İngilizcede "%0", deneme tarihiyle çelişen tarih, saatin altına giren yazı burada yakalandı.
- App Privacy formu API ile değişmez. Reklam kodu kaldırıldıysa göndermeden önce kullanıcıya formu düzelttir (izleme işaretli + ATT izni yok = ayrı red nedeni).
- İlk yayından önce `whatsNew` alanı 409 verir; normaldir.

## App Review "4.3(a) Spam" (kalabalık kategori: ezan/namaz vakti, hava durumu, fener vb.)
- Kod kopyası iddiası değildir: "konsept ve meta veri, kategorideki çok sayıda uygulamaya benziyor" demektir. Az değiştirip tekrar göndermek hesabı riske atar → **tek seferde** belirgin farkla git.
- Etkili fark: platforma özgü özellikler (Canlı Etkinlik + Dynamic Island, etkileşimli widget "Kıldım", Siri/Kestirmeler), ürünü tek fikre daraltma (ör. "vakit + namaz takibi + seri + kaza"), türün herkesteki ikincil içeriğini (tebrik kartı, kandil listesi, esmaül hüsna) ilk sürümden çıkarma.
- Mağaza: türün genel kelimeleri olmayan yeni ad + alt başlık, cami/hilal dışı ikon, ilk 3 ekran görüntüsünde farklı özellikler, açıklamanın ilk cümlesi "neden farklı".
- Gönderirken App Review'a **Reply**: yeni sürümde neyin değiştiğini madde madde yaz (ekran görüntüsüyle). Ret devam ederse App Review Board'a itiraz formu.
- Önizleme yöntemi: HTML + Playwright ile telefon çerçeveli mock (Inter fontu kurulu), `docs/yeni-tasarim/` altına PNG; kullanıcı onayından sonra SwiftUI'ye geçilir.

## Play afişleri (Aralık 2026, Ezan & Vakit 1.1.0)
- Üretici: `tools/play_posters.py <ham_ekranlar> <çıktı> <ikon512>` → 1080×1920 afiş (tr/en) + 1024×500 öne çıkan görsel. Ham ekranlar Robolectric (`w411dp-h891dp-xxhdpi`) ile çizilir, test sonra silinir.
- Göze çarpan düzen: küçük harf aralıklı üst etiket + 2 satır büyük başlık (2. satır gradyan + ışıma) + kısa alt metin + telefon çerçevesi + telefondan taşan cam rozet (büyük sayı + etiket). Emoji yok; renkler uygulama temasıyla aynı.
- Play Store'a buradan erişilemiyor; rakip afişleri canlı incelenemedi, genel kategori kalıpları uygulandı.
- Play Developer API servis hesabı yok → AAB ve görseller kullanıcıya gönderilir, yüklemeyi kullanıcı yapar.

## Play'e API ile yükleme (Aralık 2026'dan beri çalışıyor)
- Servis hesabı `play-yukleme@ezan-vakit-10190.iam.gserviceaccount.com` (Play Console'da yalnız Ezan & Vakit için sürüm + mağaza izni). JSON anahtarı kullanıcıdan gelir (Drive veya sohbete dosya); scratchpad'e kopyala, iş bitince sil, depoya koyma.
- Araç: `tools/play_api.py` (JWT → token; `requests` + `cryptography`). Akış: `POST /edits` → `POST upload/.../edits/{e}/bundles?uploadType=media` → `PUT /edits/{e}/tracks/production` (`status: completed`, `releaseNotes` tr-TR/en-US) → `:validate` → `:commit` (incelemeye otomatik gider).
- Önce yalnız okuyarak `GET /edits/{e}/tracks` ile mevcut durumu gör, sonra edit'i sil.
- Üretim AAB'si HER ZAMAN `-PprodAds=true` ile; `strings` ile manifestte `ca-app-pub-2835…` olduğunu doğrula (kod 8 test kimliğiyle derlenmişti).
- Konsolda AD_ID hatası saat paketinden gelir → "İzin olmadan yayınla"; API commit'i bu uyarıda takılmadı.
- Servis hesabı JSON'u Drive'da: `play-yukleme-servis-hesabi.json` (id `14Qo0RSj55iKmpY6oJ_bT-Y0_pvA1GmVh`, keystore ile aynı klasör). `download_file_content` → scratchpad → kullan → sil.
- Mağaza girişi: `PUT /edits/{e}/listings/tr-TR` (title'ı mevcut değerden koru) + görseller `DELETE .../listings/tr-TR/{icon|featureGraphic|phoneScreenshots|wearScreenshots}` sonra `POST upload/.../listings/tr-TR/{tür}?uploadType=media`. **Telefon ekran görüntüsü en fazla 8** (fazlası validate'te 403).
- Saat: ayrı AAB (`:wear:bundleRelease`, kod 1.000.000 + APP_VERSION_CODE), parça `wear:production`; saat görselleri 454×454 `wearScreenshots`.

## AdMob 403 dersi ve uzaktan reklam anahtarları (Aralık 2026)
- Reklam birimi **"İş ortağı teklifli sistemi" (Partner bidding)** türünde oluşturulursa doğrudan SDK isteği `code 3 … HTTP 403` alır (test kimlikleri çalışır). Tür sonradan değişmez → AdMob'da Reklam birimleri sayfasının sağ üstündeki "Reklam birimi yayınlama türü" menüsünü standarda çevirip YENİ birim oluştur. Oluşturma sonrası sayfada "üçüncü taraf uyumlulaştırma platformu" yazıyorsa yanlış tür.
- Teşhis için uygulamada gizli "Reklam durumu" penceresi (Ayarlar → sürüm yazısına 5 dokunuş; `AdsConsent.diagText()`): onay durumu, istek/yüklenen, son hata kodu.
- `util/AdFlags.kt`: Firebase Remote Config anahtarları (`ads_banner_enabled`=true, `ads_interstitial_enabled`/`ads_native_enabled`/`ads_app_open_enabled`=false, aralıklar, `ads_*_unit` ile birimi sürümsüz değiştirme). `util/FullScreenAds.kt` (geçiş: alt ekrandan dönüşte, ilk 2 dk yok, aralıklı; açılış: ≥30 sn arka plandan dönüşte), `ui/components/NativeAdCard.kt`.

## Play abonelik ürünü API ile (monetization)
- `POST /applications/{pkg}/pricing:convertRegionPrices` (USD fiyat → tüm bölgeler), sonra `POST /applications/{pkg}/subscriptions?productId=…&regionsVersion.version=2026/01` (eski sürümler ARS gibi yeni para birimlerini reddeder), sonra her temel plan için `…/basePlans/{id}:activate`.
- Ezan & Vakit: `premium` (aylik P1M: TR 9,99 TL / 0,99 $; yillik P1Y: TR 99,99 TL / 9,99 $), uygulama kodu bu kimlikleri bekliyor.

## Reklam tarzı Play afişleri ve ASO (Aralık 2026, 1.2.0)
- Ham ekranlar: geçici Robolectric testi (`@Config(qualifiers="w411dp-h891dp-xxhdpi")`, uzun ekran için metotta `h1700dp`) → `app/build/play-raw/<dil>/<ad>.png` + `widgets/*.png` (WidgetArt). Test depoya girmez, işten sonra silinir.
- `python3 -I tools/play_ads.py app/build/play-raw <çıktı>`: her afişte farklı vakit görseli (`home_hero_*`) bulanık arka plan + üstte ortalı 2 satır başlık (beyaz + mavi gradyan) + alt başlık + rozet → ortada telefon (alttan taşar) → gerçek ekrandan kırpılmış "fırlayan" cam kartlar (`CROP` kutuları, ham px; 3 px = 1 dp). Kırpma kutularını önce ızgaralı küçük önizlemeyle bul.
- Kullanıcı tercihleri: aynı özelliği iki afişte gösterme; emoji yok (mağaza metinleri profesyonel, madde işareti "•"); başlıklar reklam gibi büyük ve ortalı; tema Midnight Blue.
- ASO: başlıkta ana kelime ("Ezan & Vakit: Namaz Vakitleri"), kısa açıklamada 4-6 kelime doğal cümleyle, uzun açıklamada destek kelimeleri; rakip adı / "1 numara" / kelime doldurma yok. Plan ve metinler: `docs/store/aso-plan.md`, `docs/store/listing/{tr-TR,en-US}.txt`.
- Yükleme betiği deseni: edits → 2 AAB (telefon + saat) → `production` ve `wear:production` (releaseNotes tr/en) → listings PUT (title/short/full) → phoneScreenshots DELETE+8 POST → featureGraphic → validate → commit. Commit sonrası Play incelemesine otomatik girer.
- Drive `download_file_content` ikili dosyaları `tool-results/*.bin`'e yazar; keystore'u oradan kopyala, şifreyi `grep -oP` ile değişkene al, ekrana basma, sonra jks ve sa.json'u sil.

## Play mağaza sayfasını yenileme (Aralık 2026, Ezan & Vakit 1.3.0)
- Bir özellik kaldırılınca aynı gün uzun + KISA açıklama, afişler ve öne çıkan görsel taranır; olmayan özellik gösterilmez.
- Ham ekranlar testten: `SHOTS=1 ./gradlew :app:testDebugUnitTest --tests '*StoreShotsTest'` → `python3 tools/play_ads.py` afişleri üretir.
  Afişte telefonun altı kesiliyorsa ekranı daha kısa `qualifiers` yüksekliğiyle çiz.
- Yüklemeden önce API'de taslak aç, görselleri + metni koy, `:validate`, taslağı sil: canlı sayfa değişmeden hata görülür.
- İzin denetimini manifest metninde değil `<uses-permission` satırında ara (açıklama satırı yanlış alarm verir).
- Drive'da gizli dosya ararken `excludeContentSnippets: true` ver; içeriği `download_file_content` ile diske al, ekrana basma.

## Android açılış çökmeleri ve cihaz turu dersleri (Aralık 2026, Ezan & Vakit 1.3.0)
- **Reklam/izin SDK'sı açılışta WebView'i çökertebilir** (Android 8 eski WebView, Android 14 ilk açılış; Chromium içinde, yakalanamaz). Kural: ilk kurulum oturumunda reklam başlatma; sonra 5 sn bekle, ekran öndeyken önce izin, sonra AdMob; WebView sürümü 70'ten eskiyse hiç başlatma (`WebViewSafety.kt`, `AdsConsent.kt`).
- **Konum:** yalnız ağ sağlayıcısına sorma, boş dönebilir; bütün sağlayıcılara aynı anda sor, ilk geleni al. İzin sonucu **boş harita** ise pencere hiç açılmamıştır: ret sayma, bir kez daha iste.
- **Android 12–13 sistem hatası:** kaydırmalı ekran görüntüsü ararken pencere kapanırsa NPE (`dispatchScrollCaptureSearchResponse`) → `ScrollCaptureGuard.kt`.
- Aynı denemeyi 3 kez tekrarla: bu çökmeler 3 turda 1 görünüyor, tek temiz tur yetmez.
- Deneme aracı yanılmaları: Android 7 emülatörü ekran kapanınca donar; "Pixel Launcher isn't responding" penceresi düğmeleri kapatır; Android 10'da `monkey` yavaşlar; saat ertesi güne alınınca dünden kalan alarm sonradan düşebilir (25 sn bekle, bildirim metnini de yaz).
- Kısmi tur: `android-acilis-denemesi.yml` → `inputs[yalniz]=24-acilis,33-acilis`.
- Yükleme: `python3 -I tools/play_yukle.py sa.json 0.2 [--gonder]` ve `tools/play_ilan.py sa.json [--gonder]`; `--gonder` yoksa yalnız doğrular. Çökme geçmişi olan uygulamada önce %20, 24 saat sonra vitals temizse %100.
- Play "SDK sorunları: androidx.fragment 1.1.0" uyarısı: play-services-wearable eski sürümü getirir; `wear` modülüne de `libs.androidx.fragment` ekle. Uyarıdır, incelemeyi durdurmaz. `play_vitals.py` için `google-auth` gerekir (venv).
- Kademeli yayın oranı: `python3 tools/play_oran.py sa.json 1.3.0 0.5 [--gonder]` (1 = herkes; telefon + saat birlikte). Öncesinde `play_vitals.py … 16` TEMİZ olmalı. Az kullanıcılı uygulamada Play oran vermez: 20 → 50 → 100, her adımda 24 saat ve kullanıcı onayı.
