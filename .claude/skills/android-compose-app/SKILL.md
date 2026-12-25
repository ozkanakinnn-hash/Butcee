---
name: android-compose-app
description: Kotlin + Jetpack Compose Android uygulaması oluşturma/iskeletini kurma. Tek dosyalık "codebase context" dökümünden proje çıkarma, eksik kaynakları tamamlama, Gradle wrapper ve CI kurma. Yeni bir Android uygulaması başlatırken veya bir kod dökümünden proje üretirken kullan.
---

# Android Compose Uygulaması — Öğrenilenler

## 0. HER UYGULAMADA ZORUNLU: İngilizce dil desteği (kullanıcı kuralı)
Kullanıcı hangi uygulamayı yaparsa yapsın **Türkçe + İngilizce** dil desteği istenir; Ayarlar'da dil seçici olmalı.
- **Yeni uygulamada (önerilen):** Metinleri baştan `res/values/strings.xml` (Türkçe, varsayılan) ve
  `res/values-en/strings.xml` içine koy, Compose'ta `stringResource(R.string.x)` kullan. Dil seçimi için
  `AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))` (appcompat + `AppCompatActivity`)
  veya Android 13+ `LocaleManager`; `res/xml/locales_config.xml` + manifest `android:localeConfig` ekle.
- **Var olan, metinleri koda gömülü uygulamada:** `i18n/I18n.kt` kalıbı — `AppLanguage.current` + `t("Türkçe metin")`
  sözlüğü (bulamazsa Türkçeyi döndürür), dinamik metinler için regex kalıpları; dil değişince kök composable'ı
  `key(language) { ... }` ile yeniden kur. Metinleri otomatik sarmak için `text = "..."`, `Text("...")`,
  `title = / subtitle = / contentDescription =` desenlerini betikle `t(...)` içine al.
- Dile özel içerik kuralları olabilir (ör. İngilizcede yalnızca Kur'an Radyo) — sor ve uygula.
- Veri içeriği (meal, menü, sözler) ayrıca çevrilmelidir; çevrilmediyse kullanıcıya açıkça söyle.

## 0b. HER UYGULAMADA ZORUNLU: gerçek açılış testi (kullanıcı kuralı, Aralık 2026)
İlk gün `AppLaunchTest` yaz (şablon: `.claude/skills/magaza-yayini/AppLaunchTest.kt.sablon`): MainActivity'yi Robolectric ile
**yeni kurulum** (tanıtım ekranı) ve **eski kullanıcı** durumunda baştan başlatır. `painterResource(R.mipmap.ic_launcher)` YASAK
(uyarlanabilir simge → IllegalArgumentException, Ezan & Vakit 9–12. sürümlerde ilk açılışta çöktü). Yayın öncesi kapı: `magaza-yayini` → "ÇÖKME KAPISI".

- **YouTube'u WebView'e gömme** (IFrame API dahil): Ezan & Vakit 1.2.0–1.2.1'de birçok cihazda siyah pencere kaldı (onReady geldi, görüntü yok). Yapma.
  Uygulama içi gerekiyorsa `com.pierfrancescosoffritti.androidyoutubeplayer:core` (13.1.0, Apache-2.0) kullan: `YouTubePlayerView` +
  `enableAutomaticInitialization=false`, `IFramePlayerOptions.Builder(ctx).listType("playlist").list(id)` ya da onReady'de `cueVideo`.
  Mutlaka: zaman aşımı/hata → kapak kartı + `ACTION_VIEW` yedeği ve Remote Config anahtarı (`video_in_app`) ile uzaktan kapatma.

## 1. Kod dökümünden proje çıkarma
Dökümler genelde `### Dosya: \`yol\`` başlığı + kod bloğu biçimindedir.
- Önce `grep -n '^### Dosya'` ile dosya sayısını, `grep '^```'` ile açılış/kapanış dengesini doğrula.
- Küçük bir Python betiğiyle her bloğu kendi yoluna yaz (betiği proje dışında, scratchpad'de tut).
- Çıkardıktan sonra `package` satırlarının klasör yoluyla eşleştiğini kontrol et.

## 2. Dökümlerde genelde EKSİK olanlar (mutlaka kontrol et)
`grep -rhoE 'R\.[a-z]+\.\w+' app/src` ve `grep -rhoE '@(xml|mipmap|style|drawable|raw)/\w+' app/src`
ile referans verilen ama olmayan kaynakları bul:
- `values/themes.xml` (+ `values-night`) — Compose kullanıyorsa `android:Theme.Material.*.NoActionBar` yeterli, ekstra bağımlılık gerekmez.
- `mipmap/ic_launcher(_round)` — `mipmap-anydpi-v26` adaptive icon + minSdk<26 için `mipmap/` altında `<inset>`/layer-list yedeği.
- `xml/file_paths.xml` (FileProvider; koddaki `cacheDir`/`filesDir` alt klasörüne göre), `backup_rules.xml`, `data_extraction_rules.xml`.
- `res/raw/*.wav` sesler — Python `wave` modülüyle sentezlenebilir (22.05 kHz mono 16-bit, küçük boyut).
- `app/proguard-rules.pro` (release'te `isMinifyEnabled = true` ise).
- Gradle wrapper (`gradlew`, `gradle/wrapper/*`), `gradle.properties`, `.gitignore`.
- `debug.keystore` — build dosyası `${rootDir}/debug.keystore` istiyorsa:
  `keytool -genkeypair -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"`
- Secrets Gradle Plugin kullanılıyorsa `.env.example`.

## 3. Sürüm eşleşmeleri
- AGP 9.x yerleşik Kotlin içerir (`kotlin-android` eklentisi yok); AGP 9.1 → Gradle 9.3.1, JDK 17+ (21 önerilir).
- Wrapper'ı, proje ayarlarını değerlendirmemek için boş bir klasörde üret:
  `gradle wrapper --gradle-version 9.3.1 --distribution-type bin`, sonra dosyaları kopyala.

## 4. Bulut ortamı kısıtı
Bu konteynerde `dl.google.com` engelli → Android SDK/Google Maven indirilemez, yerel derleme yapılamaz.
Çözüm: `.github/workflows/android-build.yml` ekle ve doğrulamayı CI'da yap:
checkout@v5 → setup-java@v5 (21) → runner'daki hazır SDK ile
`yes | $ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager --licenses` + `"platforms;android-36.1"` →
gradle/actions/setup-gradle@v5 → `./gradlew assembleDebug` → upload-artifact@v5.
- **`android-actions/setup-android@v3` KULLANMA**: artık var olmayan `tools` paketini kurmaya çalışıp çöküyor.
- Depo herkese açıksa CI sonucunu `curl https://api.github.com/repos/OWNER/REPO/actions/runs?head_sha=SHA` ile arka planda bekle.
- APK linki: `https://github.com/OWNER/REPO/actions/runs/RUN_ID/artifacts/ARTIFACT_ID` (indirmek için GitHub girişi gerekir, zip içinde gelir).

## 5. Tasarım tercihleri (kullanıcının uygulamaları)
- Türkçe arayüz, Material 3, krem/bej/altın + zümrüt yeşili palet, karanlık mod desteği.
- MVVM + StateFlow, SharedPreferences tabanlı `AppPreferences`.
- AdMob test kimliğiyle başla; yayın öncesi gerçek kimliği hatırlat.

## 6. Sık hatalar ve kalıplar (bu projeden)
- **StaticLayout + `Paint.Align.CENTER` birlikte kullanılmaz**: metin sola kayar. StaticLayout'ta yalnızca `Layout.Alignment.ALIGN_CENTER` kullan.
- **Bildirim kanalı sesi sonradan değişmez**: sesi değiştirmek için yeni kanal ID'si aç, eskisini `deleteNotificationChannel` ile sil. Sistem sesi için `setSound` çağırma.
- **"Hatırlatıcı" ayarı ≠ hatırlatıcı**: AlarmManager (`setExactAndAllowWhileIdle`, izin yoksa `setAndAllowWhileIdle`) + BroadcastReceiver + BOOT_COMPLETED/MY_PACKAGE_REPLACED receiver kur; alarm çalınca bir sonrakini kur. Android 13+ `POST_NOTIFICATIONS` iznini iste.
- **Koyu tema kontrolü**: ekranlarda `isSystemInDarkTheme()` değil, uygulamanın seçtiği temaya bak (`MaterialTheme.colorScheme.background.luminance() < 0.5f`).
- **Çoklu tema**: `enum AppColorTheme` + her tema için açık/koyu `ColorScheme`; koyu mod için neredeyse siyah (#050505) zemin + temanın hafif tonlu yüzeyleri.
- **Alt menü hizası**: tüm ikonlar aynı boyut (24dp), etiketler `maxLines = 1, softWrap = false`.
- **Instagram Hikâyesi**: `com.instagram.share.ADD_TO_STORY` Meta App ID ister; yoksa `ACTION_SEND` + `setPackage("com.instagram.android")`. Manifest'e `<queries>` ekle.
- **Ramazan tarihleri** yıla göre değişir; sabit tarih yerine yıl tablosu (`RamadanCalendar`) kullan.
- **Kotlin tuzağı — yerel fonksiyon gölgelemesi**: Composable içinde `fun stop()` tanımlayıp `controller?.run { stop() }` yazmak, `run` bloğunda bile YEREL `stop()`'u çağırır → sonsuz özyineleme, `StackOverflowError`. Yerel fonksiyonlara alıcı üyeleriyle aynı adı verme (`stopPlayback`), alıcıyı açık yaz (`c.stop()`).
- **Gerçek cihaz testi olmadan doğrulama**: GitHub Actions'ta `reactivecircus/android-emulator-runner` ile emülatör aç, `adb` ile tıkla (uiautomator dump + metne göre dokunma), `screencap` ile ekran görüntüsü ve `logcat -b crash` ile çökme izi al; sonuçları `[skip ci]` commit'iyle dala yaz (scripts/take_screenshots.sh).
- **Kullanıcıdaki çökmeler için**: `Thread.setDefaultUncaughtExceptionHandler` ile yığın izini dosyaya yaz, sonraki açılışta "Raporu Kopyala" diyaloğu göster (util/CrashReporter.kt).
- **Canlı yayın adresi doğrulama**: sandbox çoğu alana erişemez; CI'da curl ile playlist → alt playlist → segment zincirini test et, resmi sitenin HTML'indeki `live_stream_url` değerini oku.

## Ana ekran widget'ları (RemoteViews — ek bağımlılık gerektirmez)
- `AppWidgetProvider` + `res/layout` (yalnızca LinearLayout/FrameLayout/TextView/ImageView/Chronometer) + `res/xml/widget_info_*.xml`.
- Canlı geri sayım: `Chronometer` + `setChronometer(id, elapsedRealtime()+kalanMs, null, true)` + `setChronometerCountDown(id, true)` (API 24). Her saniye güncellemeye gerek kalmaz.
- Vakit değişiminde yenileme: AlarmManager ile bir sonraki vakte (veya gece yarısına) `WidgetRefreshReceiver` alarmı; ayrıca `updatePeriodMillis=1800000` yedek.
- Önizleme: `android:previewLayout` aynı layout'u gösterir → layout'taki TextView'lara örnek `android:text` değerleri koy, yoksa önizleme boş görünür.
- Uygulama içinden ekleme: `AppWidgetManager.requestPinAppWidget` (API 26+), desteklenmezse "Ana ekranda basılı tut → Widget'lar" yönlendirmesi.
- Widget/Receiver kodu tüm `try/catch` içinde; dil için `AppLanguage.current = prefs.language` ayarla (Activity açılmadan çalışır).
- **Estetik widget (tam bitmap tasarım):** Tüm görseli Canvas ile bitmap'e çiz (gradyan, ışıltı, desen, halka, ikonlar, özel fontlar `ResourcesCompat.getFont`) → `setImageViewBitmap`. Canlı geri sayım için üstüne `Chronometer` (`setChronometer` + `setChronometerCountDown`). Boyut `getAppWidgetOptions` (MIN_WIDTH×MAX_HEIGHT dp), ölçek = min(density, 2.5) (Binder 1 MB sınırı); `onAppWidgetOptionsChanged`'de yeniden çiz.
- Metin sığdırma: başlıkları `measureText` döngüsüyle küçült; çok satırlı metinde StaticLayout'u her satır tek satıra sığana ve yükseklik alana girene kadar küçült (setMaxLines yüksekliği sınırlamaz). Dekoratif öğelerle (fener vb.) çakışmasın diye metin genişliğini öğenin soluyla sınırla.
- Widget görsel testi: Robolectric `@GraphicsMode(NATIVE)` ile bitmap'i PNG'ye yaz (`build/widget-renders`), her tema/durum için gözle kontrol et. Robolectric `android-all-instrumented` jar'ı Maven 429 verirse `maven-central.storage-download.googleapis.com` aynasından ~/.m2'ye indir.
- Önizleme: `previewImage` için `drawable-nodpi/widget_preview_*.png`; `initialLayout` basit bir yükleniyor düzeni.
- Emülatörde test: uygulamadaki "widget ekle" düğmesi → sistem diyaloğunda "Add to home screen"'e dokun → ana ekran ekran görüntüsü.

## Paylaşılabilir görsel kart (Canvas → PNG → FileProvider)
- 1080x1920 Bitmap'e Canvas ile çiz; önizleme için aynı fonksiyonu `scale` (ör. 0.45) ile `Dispatchers.Default`'ta üret, `produceState` ile göster.
- Fotoğrafı `inSampleSize` ile küçültüp kemer yoluna `clipPath` ederek centerCrop çiz; metinleri `StaticLayout` ile ortala, sığmazsa yazı boyutunu küçülterek tekrar ölç.
- Paylaşım: cache/shared_images → `FileProvider` Uri → `ACTION_SEND` chooser; Instagram için `com.instagram.share.ADD_TO_STORY` (facebook_app_id gerekir), yoksa genel paylaşıma düş.
- Tasarım onayı için önce HTML/SVG ile örnek kart çiz, Playwright ile PNG al ve kullanıcıya göster. Onaydan sonra aynı sahneleri **metinsiz** 1080x1920 render edip `drawable-nodpi/*.webp` (quality ~86, kart başı 25–100 KB) olarak göm; metni uygulamada Canvas ile çiz (çok dilli ve çok mesajlı kalır). Yazı tiplerini `res/font` içine göm (Google Fonts TTF, OFL; `ResourcesCompat.getFont`). `StaticLayout` için `BREAK_STRATEGY_BALANCED` başlıkları dengeli böler.
- CI emülatöründe "Pixel Launcher isn't responding" uyarısı çıkabilir: betikte `tap_text "Wait"` ile kapat.

## Yayın öncesi reklam/güvenlik kontrol listesi (her uygulamada)
- AdMob: Google UMP onay formu (`com.google.android.ump:user-messaging-platform`), izin yoksa reklam yükleme; Ayarlar'a "Reklam gizlilik seçenekleri".
- `MobileAds.initialize` arka plan iş parçacığında; dini/aile içerikli uygulamada `MAX_AD_CONTENT_RATING_PG` + AdMob panelinde hassas kategorileri (kumar, alkol, flört, faiz) engelle.
- Reklam kimlikleri koda gömülmez: debug'da test kimlikleri, release'de `manifestPlaceholders` + `buildConfigField` ortam değişkeninden.
- `AndroidView` reklamında `onRelease = { it.destroy() }`.
- Kullanılmayan SDK'ları (ör. firebase-ai, App Check debug sağlayıcısı) kaldır; debug sağlayıcısı asla release'e girmesin.
- Logo görselinden simge: kare içini kırp → kenarları yumuşat → 1024 ön plan PNG (sanat ~%60) + gradyan arka plan XML; `drawable-*dpi/ic_launcher_foreground.png`, `mipmap-*dpi/ic_launcher(_round).png`, Play Store 512px.

## Dakikası dakikasına bildirim (ezan, alarm, hatırlatıcı)
- `setExactAndAllowWhileIdle` Doze'da **uygulama başına ~9 dakikada bir** çalışır; aynı anlarda başka "allow while idle" alarm (widget yenileme vb.) varsa bildirim 9–15 dk gecikir.
- Kritik alarmlar için `AlarmManager.setAlarmClock(AlarmClockInfo(time, showPi), pi)` kullan: Doze ve kotadan muaf, cihazı uyandırır (durum çubuğunda alarm simgesi görünür).
- İzin: `USE_EXACT_ALARM` (API 33+, otomatik verilir; Play Console'da "alarm" beyanı gerekir) + `SCHEDULE_EXACT_ALARM` `maxSdkVersion="32"`.
- Kritik olmayanlar (günlük bilgi, widget yenileme): `setWindow` veya uyandırmayan `set(RTC, …)` — kritik alarmların kotasını yemesin.
- Boot, paket güncellemesi, `TIME_SET`, `TIMEZONE_CHANGED`, `SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` olaylarında alarmları yeniden kur.
- FCM push gecikiyorsa sunucudan `priority: high` gönder (normal öncelik Doze'da bekletilir).

## Play Store yayın hazırlığı (her uygulamada kontrol et)
> Yayın adımları (AAB, güncelleme kontrolü, Mac'siz App Store yüklemesi, App Store Connect yönlendirmesi) ayrı beceride: **`magaza-yayini`** (`.claude/skills/magaza-yayini/`, başka depoya `kur.sh` ile kopyalanır).
- Paket adı (applicationId) ilk yüklemeden sonra değişmez: geçici/şablon adları yayından önce değiştir.
- **Kullanıcının paket adı kuralı:** `akin.ai<N>` — N = uygulama sıra numarası, küçük harf (Android applicationId = iOS bundle id; iOS App Group `group.akin.ai<N>`, widget `akin.ai<N>.widget`). Uygulamalar: 1) Haber Akışı (`akinai.app1`, eski düzen), 2) Ramazan Rehberi (`akin.ai2`). Yeni uygulamada sıradaki numarayı kullan (3. uygulama `akin.ai3`); paket adı yayından sonra değişmediği için kullanıcıya teyit ettir; Wear sürümü aynı applicationId'yi kullanır. Firebase `google-services.json` bu ada göre indirilmeli.
- Play politikası: `USE_EXACT_ALARM` yalnızca alarm saati/takvim uygulamalarına; namaz/hatırlatıcı uygulamalarında `SCHEDULE_EXACT_ALARM` kullan + izin yoksa Ayarlar'da uyarı ve `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` düğmesi.
- "Diyanet" adı 633 sayılı Kanun gereği izinsiz isim/marka olarak kullanılamaz: arayüzde "resmî takvim/ilçe vakitleri" de, bağlantısızlık notu ekle; mağaza adında/ikonda kullanma. Diyanet meali telifli (izin ya da telifsiz meal).
- Gizlilik politikası (docs/ + GitHub Pages), uygulama içi bağlantı; "veriler yalnızca cihazda" gibi iddialar reklam/analitik SDK varken yanıltıcıdır.
- Test/hata ayıklama düğmeleri `BuildConfig.DEBUG` arkasında.
- Wear + telefon aynı ilanda: sürüm kodları farklı olmalı (wear = 1_000_000 + kod), kod tek yerden (gradle.properties).
- CI'da `:app:minifyReleaseWithR8` (imzasız) ile R8 kontrolü; elle çalışan imzalı AAB iş akışı (KEYSTORE_BASE64 vb. gizli değişkenler).
- Premium: Play Billing 7 (`billing-ktx`), abonelik + tek seferlik ürün, açılışta/onResume'da queryPurchasesAsync ile doğrulama, 3 gün içinde acknowledge, otomatik yenileme ve iptal bilgilendirmesi, "geri yükle" ve "aboneliği yönet" bağlantısı; temel özellikleri (widget, ezan) ücretli yapma.
- Yeni kişisel geliştirici hesaplarında üretimden önce 12 testçi / 14 gün kapalı test zorunlu.

## Kotlin başlatma sırası tuzağı (enum + dosya düzeyi val)
- Enum girdileri aynı dosyadaki `private val` (ör. renk paletleri) değerlerine erişiyorsa ve aynı dosyada
  `mapOf(Enum.X to ...)` gibi enum'u kullanan bir üst düzey val varsa, sınıf başlatma döngüsünde enum
  sabitleri `null` görünür → `NoSuchElementException: Key X is missing in the map`. Çözüm: haritayı
  `by lazy { ... }` yap veya `when` kullan.
- Emülatör betiğinde Dahası gibi ızgaralarda hedef kutu ekran dışında kalabilir: `for i in 1..5; tap_text X && break; swipe` kalıbı.
- Kart üstü süsleme (filigran) çizerken opak "kesme" dairesi kullanma; `Path.op(..., PathOperation.Difference)` ile gerçek şekil çiz, düşük alfa ver.

## iOS sürümü (SwiftUI) — Android uygulamasından port
- Proje `ios/` altında XcodeGen (`project.yml`) ile; `.xcodeproj` depoya girmez, CI'da `xcodegen generate`.
- CI: `macos-15` runner, `xcodebuild ... -sdk iphoneos CODE_SIGNING_ALLOWED=NO build` → `.app`'i `Payload/` içine koyup zip'le = imzasız `.ipa`
  (AltStore/Sideloadly ile kurulur, 7 günde bir yenilenir). Apple Developer hesabı varsa TestFlight.
- İçerik aktarımı: saf Kotlin veri dosyalarını kotlinc ile (Android sınıflarına küçük stub'larla) derle, yansıma (reflection) ile
  JSON'a dök; `JAVA_OPTS=-Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8` şart, yoksa Türkçe karakterler "?" olur.
- Android vector drawable → SVG: pathData'yı `<path d>` yap; asset catalog'da `preserves-vector-representation` + `template`.
- Sesler: iOS bildirim sesi ≤30 sn ve caf/wav/aiff olmalı → `ffmpeg -t 29.5 -c:a pcm_s16le -f caf`.
- iOS arka planda kod çalıştıramaz: bildirimleri günler öncesinden planla (en fazla 64 bekleyen); vakitleri aylık API'den
  (Aladhan `calendarByAddress`, method=13 Diyanet) önbelleğe al; çevrimdışı için astronomik hesap yedeği.
- Tuzaklar: StoreKit'in `AppStore` tipiyle çakışmaması için kendi sınıfına başka ad ver; iOS 16'da `Text + Text` için
  `.foregroundColor` kullan (`foregroundStyle` Text döndürmez); `.topBarTrailing` iOS 17 → `.navigationBarTrailing`;
  Swift sözlük sabitinde tekrarlanan anahtar çalışma anında çöker; AdMob SPM'de UMP ürün adı `GoogleUserMessagingPlatform`.

## Güvenlik ve test kontrol listesi (yayın öncesi)
- Android: `network_security_config` ile HTTP kapalı (minSdk<28'de varsayılan açık!), `allowBackup=false`, exported bileşenleri
  gözden geçir, PendingIntent'ler `FLAG_IMMUTABLE`, FileProvider yalnız gereken klasör, loglarda kimlik/jeton yok.
- iOS: `PrivacyInfo.xcprivacy` (UserDefaults: CA92.1, App Group: 1C8F.1), ATS açık, test başlatma argümanları `#if DEBUG`,
  UMP "Reklam gizlilik seçenekleri" ayarlarda.
- CI: iş akışlarında `permissions: contents: read`; yalnız ekran görüntüsü kaydeden işe `write`. Otomatik commit'lerde
  `git pull --rebase -X theirs` ile çakışmayı çöz, başarısızlıkta `exit 1`.
- Testler: Android JUnit + Robolectric (`@Config(sdk=[34])`, Robolectric yerel repo yolu koşullu olmalı), iOS XcodeGen
  `bundle.unit-test` hedefi + `xcodebuild test`. Tarih/takvim mantığını sabit tarihlerle test et: sabit kodlanmış yıl
  tarihleri ve platformlar arası hicri takvim farkları (ICU vs Apple Ümmü'l-Kura) testlerle yakalandı → dini günleri
  resmi (Diyanet) Ramazan tablosuna sabitle. Çeviri içeriğinde boş alan testi ekle.

## Depo/CI GitHub dışına taşınırsa (Bitbucket)
- Claude Code bulut oturumları yalnız GitHub depolarını otomatik bağlar; Bitbucket'a gönderim kullanıcının bilgisayarından
  (veya oturumda verilen erişim anahtarıyla) yapılır. Kodun yedeğini (zip) kullanıcıya her zaman ver.
- Derleme: Bitbucket Pipelines ücretsiz planda ayda 50 dk ve macOS yok → iOS için Codemagic (`codemagic.yaml`,
  ücretsiz 500 dk macOS, Bitbucket'a bağlanır). Android yedeği `bitbucket-pipelines.yml` (`cimg/android` imajı).
- Gizlilik politikası: GitHub Pages yerine `<workspace>.bitbucket.io` adlı depo → `https://<workspace>.bitbucket.io/...`.
- Yayın imza anahtarını ve gizli değişkenleri yalnız CI'da tutma; kullanıcının bilgisayarında da yedeği olmalı.

## Kıble pusulası (doğruluk notları)
- Açı: büyük çember formülü, Kâbe 21.422487, 39.826206 → gerçek kuzeye göre (Manisa ≈145°, İstanbul ≈151.6°, Ankara ≈160.2°).
- Diyanet sitesindeki "Kıble açısı" manyetik kuzeye göredir ve eski bir manyetik sapma ile hesaplanmıştır (İstanbul 147°, Ankara 155°, Manisa 141°) → bugünkü manyetik açıdan 1–2° farklıdır; önemsiz. Uygulamada "gerçek kuzey" ve "manyetik pusula" değerlerini ayrı göster.
- Hesaplar `util/QiblaMath.kt` içinde, `QiblaMathTest` ile test edilir (WMM sapması 2026: Saruhanlı +5.9°, İstanbul +6.4°, Ankara +6.5°). Sensör dinleyicisi DisposableEffect(Unit) içinde kurulduğundan sapmayı `rememberUpdatedState` ile oku (konum sonradan gelince güncellensin).
- Android: TYPE_ROTATION_VECTOR manyetik kuzey verir → `GeomagneticField.declination` ekle. getOrientation + remapCoordinateSystem eşik değiştirmesi (yatay↔dik) sıçrama/ters yön üretebilir; yerine R'den eğimden bağımsız yön: `east = |R8|·U.e − max(0,U.up)·R2`, `north = |R8|·U.n − max(0,U.up)·R5` (U = ekran üst kenarı ekseni, ekran dönüşüne göre ±X/±Y), `atan2(east, north)`.
- iOS: `trueHeading` (konum gerekir, yoksa magneticHeading → sapma kadar hata, kullanıcıyı uyar); `headingOrientation = .portrait`; kadranı animasyonla döndürürken 359→0 geçişinde ters tam tur atmaması için kesintisiz (unwrap) açı kullan.
- Pusuladan bağımsız doğrulama: Kıble Saati (güneşin azimutu = kıble açısı) ve ekranda güneş işareti.

## Namaz vakitleri: Diyanet ile dakikası dakikasına eşleşme
- Astronomik hesap (Aladhan method=13 veya yerel NOAA) Diyanet'le her gün tutmaz: Diyanet'in modeli saniye düzeyinde farklı (Saruhanlı'da −40…+66 sn); 32 günde 192 vakitten 44'ü ±1 dk sapıyor. Hiçbir koordinat + yuvarlama (ceil/round/floor) kombinasyonu tümünü tutturmuyor.
- Çözüm: Türkiye ve Diyanet'in listelediği yurt dışı şehirlerde vakitleri doğrudan Diyanet tablosundan al: `ezanvakti.emushaf.net` (`/ulkeler` → `/sehirler/{UlkeID}` → `/ilceler/{SehirID}` → `/vakitler/{IlceID}`; ~30 gün, `KibleSaati` dahil). İsimleri Türkçe karakterden arındırarak eşle; merkez ilçeler (Yunusemre, Şehzadeler, Eyyübiye…) Diyanet'te il adıyla geçer. Servis anlık reddedebilir → 1 tekrar.
- Aylık tabloyu sakla: çevrimdışı ~30 gün doğru; alarm kurarken vakit geçmişse YARININ vaktini tablodan al (bugünün saatini yarına kopyalama).
- Öncelik: Diyanet tablosu → Aladhan (Akşam ceil düzeltmesi) → yerel hesap. Önbellek anahtarını sürümle (v3) ki eski hatalı vakitler silinsin. Gizlilik politikasına yeni sunucuyu ekle.
- Diyanet temkinleri (resmi): İmsak 0, Güneş −7, Öğle +5, İkindi +4, Akşam +7, Yatsı 0; açılar 18°/17°.
- Diyanet "Kıble Açısı" = manyetik, ~2010 sapmasıyla (Saruhanlı 141, İstanbul 147, Ankara 155 birebir). iOS'ta WMM yok: bugünkü sapma − 0,1°×(yıl−2010,5).
- Kıble ekranı testleri: Robolectric'te `captureToImage` zaman aşımına uğrar → `createAndroidComposeRule<ComponentActivity>()` + `decorView.draw(Canvas)`; sonsuz `LaunchedEffect` döngüsü varsa `mainClock.autoAdvance = false`.
- Pusula kararlılığı: uyarlamalı süzgeç (birim vektör, sakin τ=0,45 sn / dönüşte τ=0,08 sn, histerezis 15°→2°, 0,6° ölü bölge) → 4° ham gürültü ekranda 0,5°, 90° dönüş 0,32 sn'de; manyetik parazit = ölçülen alan WMM beklenen alandan %30+ farklı.

## Dinî araçlar ve yardımcı özellikler (Ramazan Rehberi'nden)
- **Fitre/fidye/zekât:** Diyanet Din İşleri Yüksek Kurulu her Ramazan fitreyi açıklar (2026→2027: 240 TL; günlük fidye = fitre). Zekât: nisap 80,18 g altın (20 miskal), oran %2,5; altın fiyatını SORMA: `currency-api` (npm paketi, jsDelivr + pages.dev yedeği, anahtarsız) `xau.min.json` → `try/31,1034768` = gram TL; gümüş, dolar ve euro da aynı dosyadan çıkar (`GoldRates`). Kullanıcı gram/adet yazar, TL karşılığı yanında görünür; sonuç üstte sabit durur. Tutarı sabit + düzenlenebilir alan yap, yılı ekranda yaz.
- **İmsakiye PDF:** `PdfDocument` (A4 595×842) + `FileProvider` + `ACTION_SEND` (application/pdf). Robolectric'te PdfDocument yerel kodu yok ("document is closed!") → sayfa çizimini ayrı fonksiyona ayır, testte Bitmap'e çiz.
- **Canlı geri sayım bildirimi:** `setUsesChronometer(true)` + `setChronometerCountDown(true)` + `setWhen(hedef)` + `setOngoing` + `setTimeoutAfter`; sessiz düşük önemli kanal; alarmı `setWindow` ile kur (kritik değil).
- **Cuma hatırlatıcısı:** sonraki Cuma'nın öğle vakti (Diyanet tablosundan) − N dk, `setWindow`.
- **Yedekleme:** SharedPreferences dosyalarını tipli JSON'a dök (b/i/l/f/s/ss), SAF `CreateDocument`/`OpenDocument`; satın alma (Premium) durumunu ASLA yedeğe koyma (yedekle Premium açılmasın); geri yüklemeden sonra alarmları kur + `activity.recreate()`; dosya boyut sınırı.
- Yeni ekranları `Surface` ya da `CompositionLocalProvider(LocalContentColor provides onBackground)` içine al; yoksa renksiz `Text` koyu temada siyah kalır.

## Yayın paketi ve reklam kimlikleri
- Yükleme anahtarı: `keytool -genkeypair -alias upload -keyalg RSA -keysize 4096 -validity 10000` → `my-upload-key.jks` (gitignore), şifreyi kullanıcıya ayrı dosyada ver, yedeklet; `KEYSTORE_PATH/STORE_PASSWORD/KEY_PASSWORD` ile `bundleRelease`, `jarsigner -verify` ile doğrula. Play App Signing'i açtır.
- AdMob kimlikleri gizli değil → `gradle.properties` (`ADMOB_PROD_*`); gerçek reklam YALNIZCA `-PprodAds=true` üretim paketinde. Kapalı test (tanıdık test kullanıcıları) test reklamıyla: geçersiz tıklama hesap kapatır. AAB manifestinde `strings | grep ca-app-pub` ile hangisinin girdiğini doğrula.
- `app-ads.txt`: `google.com, pub-XXXX, DIRECT, f08c47fec0942fa0` → geliştirici web sitesinin KÖKÜNE (proje sayfası alt yolu sayılmaz; kullanıcı sitesi `<kullanıcı>.github.io` deposu gerekir).
- Gizlilik politikası barındırma: Bitbucket `<workspace>.bitbucket.io` 2026'da DNS çözmedi (NXDOMAIN). Kullanıcının düzeni: `ozkanakinnn-hash/Butcee` deposunda Pages `gh-pages` dalından (/root) yayınlanır, her uygulama kendi klasöründe: `minik-gurme/`, `ezan-vakit/` → `https://ozkanakinnn-hash.github.io/Butcee/<uygulama>/privacy-policy.html`. Yeni uygulamanın sayfalarını gh-pages'e yeni klasör olarak ekle (kullanıcı izniyle); Pages kaynağını değiştirme, diğer uygulamaların sayfaları kapanır. Pages'i GITHUB_TOKEN açamaz.
- Play başlığı ≤30, kısa açıklama ≤80, tam açıklama ≤4000 karakter; simge adı kısa tut (kesilir). Satıcı (trader) beyanı: reklam/satın alma varsa trader → AB'de iletişim bilgileri görünür.

## Play Console yükleme hataları
- "Play Faturalandırma Kitaplığı X kullanılıyor, en az 8.0.0" → `billing-ktx` 8.x (2026: 8.3.0; 9.x da var). 8.x'te `queryProductDetailsAsync` geri çağrısı `(BillingResult, QueryProductDetailsResult)` → `result.productDetailsList`. Sürümleri `dl.google.com/android/maven2/com/android/billingclient/billing-ktx/maven-metadata.xml` ile kontrol et.
- Reddedilen yüklemeden sonra sürüm kodunu artır (kitaplıkta kalmış olabilir).
- "Yerel kod + hata ayıklama sembolü yok" uyarısı: üçüncü taraf (AdMob vb.) .so'lardan gelir, engelleyici değil; `ndk.debugSymbolLevel` NDK ister.
- Sürüm notu etiketi uygulamanın varsayılan diliyle aynı olmalı (`<tr-TR>…</tr-TR>`).
- Play "Bir sonraki yayın için" önerileri: (1) eski `androidx.fragment` 1.1.0 → reklam/konum kütüphanelerinden dolaylı gelir, `fragment-ktx` 1.8.9'u doğrudan ekle; (2) edge-to-edge: `enableEdgeToEdge()` + activity 1.12.x; (3) `window.statusBarColor/navigationBarColor` kullanma (Android 15'te kalktı), yalnızca `WindowCompat.getInsetsController` ile açık/koyu simge. Karartılmış ad (m43.a vb.) satırları üçüncü taraf kütüphanelerdendir.

## Firebase bildirim (FCM) kurulumu
- `google-services.json` (paket adı applicationId ile birebir) → `app/`; depo herkese açıksa `.gitignore`'da tut (API anahtarı). Kopyasını kullanıcıya hatırlat; yeni oturumda tekrar istenir.
- Derlemede doğrula: `app/build/generated/res/processReleaseGoogleServices/values/values.xml` içinde `google_app_id`/`project_id`.
- Test için Bildirim Sihirbazı'nda "Bildirim kimliğini kopyala" (FirebaseMessaging.token → pano) → Firebase Messaging "Test mesajı gönder". Herkese: konu `all_users`.
- Varsayılan kanal/simge manifest meta-data'sı olmazsa uygulama kapalıyken bildirim genel kanala düşer.

## Play tanıtım videosu (kayıt gerektirmeden)
- `scripts/store/make_promo_video.py` kalıbı: mağaza ekran görüntülerindeki telefon çerçevesini PIL ile kes + yuvarlak köşe maskesi
  → tek HTML sayfa, `window.render(t)` her kareyi zamana göre çizer → Playwright ile kare kare JPEG → ffmpeg
  (`libx264 -crf 18 -pix_fmt yuv420p -movflags +faststart`, `anullsrc` ile sessiz ses izi). Deterministik, takılmasız.
- Yapı: giriş (ikon + ad) → sahne başına ~3 sn özellik (sol başlık, sağda yükselen telefon) → kapanış çağrısı. 1920×1080, ~30 sn.
- Play yalnızca YouTube bağlantısı alır (herkese açık/liste dışı, reklamsız). Videoda "Google Play" markasını resmi rozet olmadan yazma.
- Dini içerikli uygulamada müziği sessiz bırak / kullanıcıya sor.

## iOS → App Store (Mac'siz, GitHub Actions)
- `ios-release.yml` kalıbı (ÇALIŞAN, 20 Kasım 2026): `macos-15-intel` (macos-latest 15 dk atanmayıp iptal oldu) + en yeni Xcode → XcodeGen → `ios/scripts/asc_signing.py setup`: API ile geçici **DISTRIBUTION** sertifikası (CSR openssl) + her bundle için **IOS_APP_STORE** profili, geçici keychain → `xcodebuild archive CODE_SIGN_STYLE=Manual CODE_SIGN_IDENTITY="Apple Distribution" OTHER_CODE_SIGN_FLAGS=--keychain …` (project.yml'de `PROVISIONING_PROFILE_SPECIFIER: $(APP_PROFILE)/$(WIDGET_PROFILE)`) → `-exportArchive` (manual, provisioningProfiles, destination `upload`) → `cleanup` (sertifika/profil silinir). **Otomatik imza + -allowProvisioningUpdates archive'da geliştirme profili ister → 'Your team has no devices' hatası; cihazı olmayan (Android) kullanıcıda bu yol çalışmaz.**
- Telefondan kopyalanan .p8 sırrı tek satıra döner → `invalidPEMDocument`; iş akışında gövdeyi ayıklayıp 64'lük satırlarla PEM'i yeniden yaz, `openssl pkey` ile doğrula. Android .p8'i açamaz: uzantıyı .txt yap. Sırlar: APPLE_TEAM_ID, ASC_KEY_ID, ASC_ISSUER_ID, ASC_PRIVATE_KEY (.p8 metni). API anahtarı **Admin** olmalı (bulut imza sertifikası). Yapı no = `github.run_number`.
- Yüklemeyi kullanıcı yerine başlatmak için ek tetik: `ios/RELEASE_VERSION` dosyası değişince çalışsın (workflow_dispatch varsayılan dalda olmalı).
- App Group + widget varsa developer portalda `group.<id>`, `<id>`, `<id>.widget` kimliklerini elle oluşturtmak hatayı önler.
- Ekran görüntüsü: 6,9" (1320×2868) zorunlu → simülatör "iPhone 1x Pro Max", `simctl status_bar override --time 9:41`. @AppStorage değerleri `-anahtar DEĞER` başlatma argümanıyla ayarlanabilir (ör. açılış animasyonlarını kapatmak).
- Abonelik ekranında (3.1.2) Kullanım Koşulları (Apple standart EULA) + Gizlilik bağlantısı ve "Satın Alımları Geri Yükle" şart; açıklamada da bu bağlantılar.
- Gizlilik politikası iOS'u da kapsamalı (IDFA/ATT, App Store abonelik yönetimi). Destek URL'si ayrı sayfa olmalı.
- App Privacy (AdMob): yaklaşık konum, cihaz kimliği (tracking=Evet), ürün etkileşimi, reklam verisi, çökme/performans/diğer tanılama; hiçbiri kimliğe bağlı değil.
- Anahtar kelimelerde başka markanın adı (ör. Diyanet) kullanılmaz (2.3.7); açıklamada yalnızca iOS'ta olan özellikleri anlat (2.3.1).
- Rehber şablonu: `docs/appstore/APPLE-HESAP-REHBERI.md` (üyelik → Team ID → kimlikler → İş: sözleşme/W-8BEN/banka/DSA → uygulama oluştur → API anahtarı → GitHub sırları → AdMob iOS → sürüm sayfası → TestFlight → inceleme).

## Kıble ekranı sadeleştirme kalıbı
- Tek satır büyük durum ("Sağa 40° dönün"), sade kadran (12 ana çizgi, büyük ok, Kâbe rozeti), tek uyarı, tek satır özet + "Ayrıntılar" açılır kartı.
- Açılışta kalibrasyon anlatımı: Bernoulli lemniskatı (x=cos t/(1+sin²t), y=sin t·cos t/(1+sin²t)) üzerinde kayan telefon simgesi + iz; sensör doğruluğu (0–3) gösterilir; "Bir daha gösterme" tercihi. Önizleme GIF'i Robolectric'te `testProgress` ile kare kare çizilir.

## App Store Connect (2026 arayüzü) — kullanıcıyı yönlendirirken
- Bölümler: uygulama adının yanındaki **›** menüsü → General (App Information, App Compliance, **App Review** = inceleme iletişim/giriş bilgisi ve taslak gönderimler), Trust & Safety (App Privacy). Sürüm sayfası: "1.0.0 Prepare for Submission".
- "Add for Review" eksikleri kırmızı kutuda bağlantılarıyla listeler: Content Rights (App Information altta), kategori (Primary kutusu boş kalabiliyor), **Privacy Policy URL her dil için ayrı**, "Sign-in required" yanlışlıkla işaretli kalırsa kullanıcı adı/şifre ister. Sonra "Draft Submission" → **Submit for Review**.
- Açıklamada emoji/→ "invalid characters" hatası verir. Ekran görüntüsü sekmesi yalnız "medium display" ise **1206×2622** yükle.
- İlk sürümde ürünü olmayan Premium/IAP ekranını gizle (bayrak), yoksa 2.1 reddi riski.
- Bireysel hesapta: Legal entity → DSA tacir → kimlik/adres belgesi; banka (Türkiye: Banka Kodu/Şube Kodu + 7 haneli hesap no, IBAN değil); W-8BEN (FTIN=TCKN, Treaty: Türkiye, 10. madde boş).

## Namaz vakti uygulamaları — kesin Diyanet kaynağı (28 Kasım 2026'da doğrulandı)
- **Birincil:** `https://namazvakitleri.diyanet.gov.tr/tr-TR/<IlceID>` (yönlendirmeyi izle). Sayfada "Yıllık Namaz Vakti"
  tablosu: ilçenin 365 günü (`aria-describedby="table-caption-yearly"`, satır: tarih, hicri, 6 saat; ay adlarında
  `Eyl&#252;l` gibi HTML kodu olabilir). Yılda bir indir, ayda bir tazele. Anahtar/üyelik gerekmez.
- **İkincil:** `ezanvakti.emushaf.net/vakitler/<IlceID>` (JSON, ~30 gün, Kıble Saati içerir; yıl geçişini kapatır).
  İlçe numaraları iki kaynakta aynı (İstanbul 9541). İki kaynak 32/32 gün birebir aynı çıktı.
- **Aladhan (method=13) Diyanet DEĞİLDİR:** günlerin ~%25'inde ±1 dk sapar; adres modunda sahte koordinat
  (8.8888888, 7.7777777) döndürebilir. Yalnızca hiç Diyanet verisi yokken kullan, kaydı "resmi değil" işaretle,
  ekranda "Yaklaşık vakit" yaz ve Diyanet gelince üzerine yaz. Önbellekte her günün kaynağını tut.
- `awqatsalah.diyanet.gov.tr` resmi API'si kayıt (kullanıcı adı/şifre) ister; uygulamaya gömülecek ortak şifre olmaz.

## Uygulama içi YouTube oynatıcı (telifsiz, kurallara uygun) — Ezan & Vakit, Ara 2026
- YouTube'un resmi IFrame oynatıcısı WebView'da, ekranda görünür pencerede: `loadDataWithBaseURL("https://<kendi-alan-adın>/", html)` + iframe `https://www.youtube-nocookie.com/embed/<id veya videoseries?list=ID>?playsinline=1&rel=0&origin=<alan>` + `referrerpolicy="strict-origin-when-cross-origin"` (Referer yoksa YouTube "Hata 153" verir).
- YouTube kuralı: arka planda yalnız ses çalma YOK → `LifecycleEventObserver` ON_PAUSE'da `webView.onPause()`, dispose'da `destroy()`. Reklam engelleme yok. Yalnız resmi kanalların içeriği. Yanına "YouTube'da Aç" (`ACTION_VIEW`) düğmesi koy: gömme kapalıysa/tam ekran için.
- Linkler Firebase Remote Config'ten (`quran_playlist_id`, `kabe_live_video_id`); tam link de yapıştırılabilir, kod kimliği regex ile çıkarır ve doğrular (`util/VideoLinks.kt`). Canlı yayın kimlikleri değişebildiği için uzaktan değiştirme şart.
- Gizlilik politikasına YouTube maddesi ekle.

## Konuma göre hava durumu (ücretsiz, ticari kullanım serbest)
- MET Norway Locationforecast 2.0 (`api.met.no/weatherapi/locationforecast/2.0/compact?lat=&lon=`), CC BY 4.0: arayüzde "MET Norway" atfı zorunlu; User-Agent'ta uygulama adı + iletişim (site) zorunlu. Koordinatı 2 ondalığa yuvarla, 30 dk önbellek. Open-Meteo ücretsiz katmanı ticari değil → kullanma.

## İlk açılış kalıbı (Ezan & Vakit 1.2.2 — her uygulamada kullan)
- Hazır/uydurma varsayılan gösterme (yanlış şehir = "bu uygulama yanlış" → silinme). Uygulamanın tek ihtiyacını ilk soruda sor, isim sorma.
- İzin düğmesi, faydayı **kullanıcının kendi verisiyle** gösterdikten sonra gelsin (bugünün vakitleri → "Ezan bildirimini aç"). "Şimdi değil" hep olsun.
- İzin penceresini ana ekranda açıklamasız çıkarma. İzin reddi/GPS kapalı → açıklama + elle seçme yolu.
- Dil: yalnız yeni kurulumda telefondan; eski kullanıcının seçimine ve eski varsayılanına dokunma.
- Reddedilen izin sonradan ana ekrandaki tek kartla hatırlatılır (kapalı / engelli / gecikebilir).
- Arama kutularında Türkçe harf farkını yok say ("istanb" → İstanbul). Türkçe adlı eşleştirmelerde tek ortak `norm()` kullan;
  `lowercase()` "İ"yi "i̇" yapar ve eşleşmeyi bozar.

## Zamanlı bildirim denetimi (alarm kullanan her uygulamada)
- Ekran, bildirim, widget **aynı fonksiyondan** okur; her gün kendi günündeki veriyi alır (bugünün saatini yarına kopyalama).
- `trigger > now` olan ilk günü seç; "30 sn kala yarına at" gibi paylar bugünün bildirimini yutar.
- Android 14+ yeni kurulumda `SCHEDULE_EXACT_ALARM` KAPALIDIR: `canScheduleExactAlarms()` bak, faydayı anlatıp ayar sayfasını aç. `USE_EXACT_ALARM` yalnız alarm/takvim uygulamalarına.
- Alıcı: geç geldiyse (>20 dk) sesli çalma, "x dakika kaldı" deme; bitince sonrakini kur; veri tablosu bitiyorsa arka planda yenile.
- Birim test: yılın 365 günü × her tür, alarm zinciri uygulama açılmadan yürüyor mu, dakika tablodakiyle aynı mı (`NotificationTimingTest`).
- Emülatör testi: saati vaktin 25 sn öncesine al + ekranı kapat + `deviceidle force-idle` → bildirim `dumpsys notification`'da ne zaman göründü (`scripts/acilis_denemesi.sh`, `vakit`).

## Günlük geri çağırma bildirimi
- Günde en çok bir; kullanıcı o gün uygulamayı açtıysa gönderme (`lastOpenDay`); ayrı kanal, sessiz önem; Ayarlar'da anahtar + saat; başka bildirimle çakışırsa kaydır; metinler dönüşümlü ve iki dilde.


## Her gün geri gelme kalıbı (Ezan & Vakit; cihazda henüz denenmedi)
- Günlük içerik havuzu: uygulamayla gelen JSON + internetteki aynı biçimli dosya, kimliğe göre birleşir. Sıra kişiye özel: girilmeyen gün içerik harcanmaz, bitince en eskiden başlar (`KissaStore`).
- Bildirim içeriğin merak cümlesidir ve doğrudan o içeriği açar (`MainActivity` extra + `onNewIntent`).
- İlk hafta günde tek özellik kartı; widget önerisi 2. gün, widget varsa hiç çıkmaz. Eski kullanıcıya tanıtım kartı gösterme.
- Puan: Play In-App Review yalnız iyi bir andan sonra, düğmeye bağlama, önünde soru sorma; Ayarlar'daki satır mağaza sayfasını açar.
- Gömülü video: "hazır" olayı görüntü demek değildir; kapağı ancak PLAYING/PAUSED/CUED gelince kaldır, yoksa siyah pencere kalır.
- Kişisel birikim silinmeyi zorlaştırır: kullanıcının kendi verisiyle dolan defter (Rahmet Defteri), yedeğe dahil, yalnız telefonda.
- "Yapmadıysan hatırlat" bildirimi (Vakit Yoldaşı): alarm çaldığında kayda bak, yapıldıysa hiç gösterme; öneriyi veriden çıkar (en az 5 gün), reddedilince 2 hafta sus.
- Tarih seçici (M3 DatePicker) UTC gece yarısı verir; yerel saatle çevirme, bir gün kayar.
