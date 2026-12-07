---
name: android-compose-app
description: Kotlin + Jetpack Compose Android uygulaması oluşturma/iskeletini kurma. Tek dosyalık "codebase context" dökümünden proje çıkarma, eksik kaynakları tamamlama, Gradle wrapper ve CI kurma. Yeni bir Android uygulaması başlatırken veya bir kod dökümünden proje üretirken kullan.
---

# Android Compose Uygulaması — Öğrenilenler

## 0a. Kullanıcının kalıcı kuralları
- **APK YALNIZCA İSTENİNCE (kullanıcı kuralı, tüm projeler):** Kullanıcı açıkça "APK derle" demeden APK/derleme çıktısı
  üretme ve gönderme (release derlemesi, SendUserFile ile .apk, CI artifact linki dahil). Değişiklikleri yap, kodu derlenebilir tut,
  gerekirse birim testleri çalıştır, commit et; sonunda "APK hazır değil, isterseniz derleyeyim" diye belirt ve komutu bekle.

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
Önce `curl -s -o /dev/null -w '%{http_code}' https://dl.google.com/android/repository/repository2-3.xml` ile dene: erişilebiliyorsa
yerelde derle (cmdline-tools zip → `/opt/android-sdk`, `sdkmanager "platforms;android-36.1"`, `local.properties` sdk.dir).
Maven Central 429 (Too Many Requests) verirse: `--no-configuration-cache --max-workers=2` ile yeniden dene; büyük jar'ı
(ör. Robolectric `android-all-instrumented`) `https://maven-central.storage-download.googleapis.com/maven2/...` aynasından
`~/.m2/repository` altına indir. `/dev/kvm` yoksa emülatör çalışmaz → Robolectric + Compose UI test ile duman testi yap
(`createEmptyComposeRule` + `ActivityScenario.launch(intent)`, testTag ile sekmelere tıkla).
GitHub hesabı yoksa APK'yı SendUserFile ile doğrudan kullanıcıya gönder, kaynak kodu da zip olarak ver.

Eski not: bazı konteynerlerde `dl.google.com` engelli → Android SDK/Google Maven indirilemez, yerel derleme yapılamaz.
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
- Emülatörde test: uygulamadaki "widget ekle" düğmesi → sistem diyaloğunda "Add to home screen"'e dokun → ana ekran ekran görüntüsü.

## Paylaşılabilir görsel kart (Canvas → PNG → FileProvider)
- 1080x1920 Bitmap'e Canvas ile çiz; önizleme için aynı fonksiyonu `scale` (ör. 0.45) ile `Dispatchers.Default`'ta üret, `produceState` ile göster.
- Fotoğrafı `inSampleSize` ile küçültüp kemer yoluna `clipPath` ederek centerCrop çiz; metinleri `StaticLayout` ile ortala, sığmazsa yazı boyutunu küçülterek tekrar ölç.
- Paylaşım: cache/shared_images → `FileProvider` Uri → `ACTION_SEND` chooser; Instagram için `com.instagram.share.ADD_TO_STORY` (facebook_app_id gerekir), yoksa genel paylaşıma düş.
- Tasarım onayı için önce HTML/SVG ile örnek kart çiz, Playwright ile PNG al ve kullanıcıya göster. Onaydan sonra aynı sahneleri **metinsiz** 1080x1920 render edip `drawable-nodpi/*.webp` (quality ~86, kart başı 25–100 KB) olarak göm; metni uygulamada Canvas ile çiz (çok dilli ve çok mesajlı kalır). Yazı tiplerini `res/font` içine göm (Google Fonts TTF, OFL; `ResourcesCompat.getFont`). `StaticLayout` için `BREAK_STRATEGY_BALANCED` başlıkları dengeli böler.
- CI emülatöründe "Pixel Launcher isn't responding" uyarısı çıkabilir: betikte `tap_text "Wait"` ile kapat.

## Kodda gömülü binlerce Türkçe metne İngilizce ekleme (Minik Gurme'den)
- `strings.xml`'e taşımak yerine **import gölgeleme**: `com.example.i18n.Text(text: String, ...)` aynı parametrelerle
  `material3.Text(t(text))` çağırır; betikle tüm `import androidx.compose.material3.Text` satırlarını değiştir.
  Böylece veri sınıflarındaki/DB'deki içerik de ekranda otomatik çevrilir. `contentDescription` ve `showSnackbar` için `t(...)`.
- Sözlük `assets/i18n/en.json` (TR→EN, JVM 64KB metot sınırına takılmaz) + `en_patterns.json` (`[regex, "...$1..."]`,
  yakalanan grup da sözlükten çevrilir). Kalıpları yerelde `java T.java` ile `Pattern.compile` ederek doğrula.
- `AppLanguage.current` bir `mutableStateOf` → değişince her `Text` yeniden çizilir; `Locale("tr")` tarih biçimlerini
  `Locale(AppLanguage.current)` yap. Metinleri çıkarıp `idx\tmetin` dosyalarında partiler hâlinde çevir.
- Duman testi için `MainActivity` `--es lang en` ekstrasını okusun; kökte `Modifier.semantics { testTagsAsResourceId = true }`
  ile uiautomator `resource-id` = testTag üzerinden dokunsun.

## AI Studio dışa aktarımı temizliği
- README "debugConfig imzasını kaldır" der; Firebase AI/App Check, Retrofit/Moshi/OkHttp, secrets ve google-services
  eklentileri kodda kullanılmıyorsa kaldır (aksi hâlde `google-services.json` yokken derleme düşer).
- `applicationId`'yi koru (kullanıcının mevcut kurulumu üzerine gelsin), release'i depodaki debug.keystore ile imzala.

## Okunurluk, tema ve logo (Minik Gurme v1.1'den)
- **Koyu modda kaybolan yazılar**: ekranlar `TextPrimary` gibi sabit açık-tema renkleri kullanıyorsa her token'ı
  `val TextPrimary get() = if (ThemeState.dark) koyu else açık` getter'ına çevir (`ThemeState.dark` bir `mutableStateOf`,
  temada `isSystemInDarkTheme()` ile ayarlanır). Yüzlerce kullanım yeri değişmeden açık/koyu uyumlu olur; koda gömülü
  `Color(0xFF...)` yazı/kenarlık renklerini de token'lara eşle. Koyu zemin saf siyah değil #14171C, yazı kırık beyaz.
- **"Yazılar silik" şikâyeti**: `FontFamily` tek bir TTF'yi tüm ağırlıklara bağlıyorsa kalın yazı hiç kalın çizilmez.
  Gerçek ağırlıkları Google Fonts CSS'inden (`User-Agent: Mozilla/4.0` → .ttf linkleri) indir, `pyftsubset` ile
  Latin + Türkçe alt kümesine indir (~32 KB/ağırlık).
- **İlk açılış**: örnek veri (seed) koyma; `onboarding_done` tercihi yoksa ad/ay/kilo/boy (+ püre/BLW) soran ekran göster.
  DB sürümünü artır (`fallbackToDestructiveMigration`) ki eski örnek veriler silinsin. Sıfırlama butonları onay diyaloğuyla.
- **Kullanıcının logo görseli**: PIL+numpy ile HSV ton kaydırarak tema renklerine boya (bölgeye göre: başlık yazısı,
  halka, illüstrasyon), daire maske ile amblem (`drawable-nodpi/logo_emblem.webp`), yazısız orta kırpıntıyla adaptive
  icon ön planı (432px, beyaz arka plan) + mipmap PNG'leri. Fotoğraf gibi görsellerde `<monochrome>` katmanını kaldır.
- **Türkçe iyelik eki**: `trGenitive("Defne")` → "Defne'nin" (son ünlüye göre ın/in/un/ün, ünlüyle bitiyorsa n).
- **Robolectric ekran görüntüsü**: `captureToImage` takılabiliyor; `scenario.onActivity { decorView.draw(Canvas(bmp)) }`
  + `@GraphicsMode(NATIVE)`. Gece modu niteleyicisi sırası: `w411dp-h891dp-night-xxhdpi`.

## Uygulama içi görseller (Minik Gurme'den)
- Kullanıcı "görselleri kendin üret" derse: her öğe için elle SVG çiz (256 viewBox, gradyanlı yarı gerçekçi stil, altta yumuşak
  gölge), Playwright ile şeffaf PNG'ye çevir (`omitBackground: true`), `drawable-nodpi/*.webp` olarak göm. Aynı HTML sayfasında
  önizlerken gradyan `id`'lerini her çizime özgü yap (yoksa renkler karışır). Önizleme sayfasını kullanıcıya göster.
- Emoji yazı tipi cihaza göre değişir; `FoodImage(emoji, size)` gibi tek bir composable ile emoji → görsel eşlemesi yap, eşleşme yoksa emojiye düş.
- Wikimedia Commons otomatik indirmede iletişim adresli User-Agent ister; kullanıcının e-postasını izinsiz kullanma.


## Uygulama içi topluluk / forum (Firebase, Minik Gurme'den)
- Önce seçenekleri sun: (1) dış grup bağlantısı (Telegram önerilir; WhatsApp numaraları gösterir), (2) Firebase forum, (3) birebir mesaj (önerme).
- Firebase konsol adımları: Analytics **kapalı**, paket adı birebir, `google-services.json` → `app/`, Authentication › **Anonim**, Firestore **europe-west3** + üretim modu, kuralları yapıştır. Anonim girişte SHA-1 gerekmez.
- AGP 9.1 + `com.google.gms.google-services` 4.5.0 + Firebase BoM 34.x sorunsuz çalışıyor; `kotlinx-coroutines-play-services` ile `await()`.
- Yapı: `topics/{topic}/posts/{id}/comments/{id}` (başlık başına alt koleksiyon → `orderBy(createdAt)` için bileşik indeks gerekmez), `reports/`, `mods/{uid}` (yalnızca konsoldan).
- Sayaç yerine liste: `likedBy`/`reportedBy` dizileri + kurallarda `toSet().difference(...).hasOnly([uid])` → yalnızca kendi kimliğini ekleyip çıkarabilir. `createdAt == request.time` (serverTimestamp), `keys().hasOnly([...])`, metin uzunluğu sınırları.
- Kuralları **Firestore emülatörüyle test et**: scratchpad'de `npm i firebase-tools@14 @firebase/rules-unit-testing@4 firebase@11` → `npx firebase emulators:exec --only firestore --project demo-x "node rules.test.mjs"` (bu konteynerde çalışıyor).
- Google Play UGC zorunlulukları: kural onayı, şikâyet, engelleme, otomatik gizleme (≥3 şikâyet), moderatör onay/sil, kendi içeriğini + hesabını silme. Veri güvenliği formu ve IARC "kullanıcı etkileşimi" güncellenmeli; gizlilik metnine topluluk bölümü + açık rıza (KVKK m.5).
- İstemci filtresi: bağlantı, telefon/e-posta, küfür (kısa kelimeler tam eşleşme — "eksik", "götürmek" yanlış pozitif vermesin), 20 sn bekleme.
- Test: `CommunityBackend` arayüzü + `Community.backend` değiştirilebilir; Robolectric'te sahte arka uç. Firebase'e uygulama açılışında dokunma (tembel başlat).
- Kullanıcı içeriğini çeviri sözlüğünden geçirme (`Text(..., translate = false)`).

## Android uygulamasını iPhone'a taşıma (Kotlin Multiplatform + Compose Multiplatform)
- AGP 9'da `com.android.application` ile `kotlin.multiplatform` aynı modülde olmaz → ayrı `shared` modülü:
  `org.jetbrains.kotlin.multiplatform` + `com.android.kotlin.multiplatform.library` (`kotlin { androidLibrary { namespace; compileSdk; minSdk } }`) + `org.jetbrains.compose` 1.9.x + `kotlin.plugin.compose`.
- `gradle.properties` → `kotlin.native.enableKlibsCrossCompilation=true`: iOS klib'leri **Linux'ta derlenir** (`:shared:compileKotlinIosArm64`) → Mac olmadan derleme kontrolü. Kotlin/Native Maven Central'dan iner (download.jetbrains.com engelli olsa da çalışır). Framework bağlama/uygulama paketleme yine Mac (veya Codemagic) ister.
- Compose Multiplatform 1.9.3 → androidx Compose 1.9.4 getirir; uygulamanın Compose BOM'unu eşitle (2025.10.01), yoksa testlerde `NoSuchMethodError` (FlowRow, ExposedDropdownMenuBox).
- Paket adlarını koruyarak `git mv` ile taşı → uygulama kodundaki importlar değişmez. Room `@Entity` modelleri ortakta: `api(androidx.room:room-runtime)` (2.7 KMP); KSP uygulamada kalabilir.
- iOS'ta olmayanlar: `System.currentTimeMillis()` → `expect fun currentTimeMillis()` (iOS: `NSDate().timeIntervalSince1970`, `import platform.Foundation.timeIntervalSince1970` gerekir), `java.util`, `String.format`, `android.*`.
- Sıra: iskelet → saf veri → ayarlar/DB → arayüz (compose resources) → platform servisleri (expect/actual) → iosApp + bulut derleme. Her adımda Android testleri yeşil kalmalı.
- Room KMP: `@Database` sınıfının **companion'ında kod olursa** KSP "MissingType: Element AppDatabase references a type that is not present" verir → companion boş kalsın (`companion object`), `getDatabase/closeAll` ortak kodda `AppDatabase.Companion` uzantı fonksiyonu olsun. `@ConstructedBy` + `expect object ...Constructor`; KSP: `add("kspAndroid"|"kspIosArm64"|"kspIosSimulatorArm64", room.compiler)`.
- Android'de sürücü verme (framework SQLite) → aynı dosya, `openHelper` (yedekleme) çalışır; iOS: `BundledSQLiteDriver` + `NSDocumentDirectory`. Migration expect/actual (Android `SupportSQLiteDatabase`, iOS `SQLiteConnection.execSQL`).
- Ayarlar: `expect class KeyValueStore(name)` → Android aynı SharedPreferences dosyası (ayarlar korunur), iOS `NSUserDefaults(suiteName)`.
- Compose Resources (KMP): görseller `composeResources/drawable`, yazı tipleri `font`, JSON `files`. `androidLibrary { experimentalProperties["android.experimental.kmp.enableAndroidResources"] = true }`; `compose.resources { publicResClass = true; packageOfResClass = "...resources" }`. Uygulama modülünde `Res.drawable.x` bir **uzantı özelliği** → `import ...resources.x` gerekir.
- `Font(Res.font.x)` Composable → Typography'yi `@Composable fun appTypography()` yap.
- Android'de Compose kaynakları bağlamı `AndroidContextProvider` (ContentProvider) ile alır; **Robolectric bunu başlatmaz** → testlerde `Robolectric.setupContentProvider(Class.forName("org.jetbrains.compose.resources.AndroidContextProvider"))`. Compose dışından (Activity.onCreate, BroadcastReceiver) dosya okumak için asset yolu: `composeResources/<paket>/files/...`.
- Tarih: `java.text.SimpleDateFormat/Calendar` yerine ortak `DateKit` (kotlinx-datetime **0.7.x**: `kotlin.time.Clock/Instant` + `@OptIn(ExperimentalTime)`, `toEpochDays()` Long, `month.ordinal`, `day`). TR ay/gün adları elle; Java ile birebir aynı olduğunu JVM testinde `SimpleDateFormat` ile karşılaştır. `String.format("%.2f")` → `Double.fmt(2)` (yarım yukarı yuvarlama, negatifte "-0" Java gibi).
- ViewModel: `org.jetbrains.androidx.lifecycle:lifecycle-viewmodel(-compose)/runtime-compose` 2.9.6 (androidx 2.9.4'e eşle). `ViewModelProvider.Factory` (Class<T>) Android'e özel → uygulama modülünde kalsın.
- Maven Central 429 verirse birkaç kez yeniden dene (iOS klib'leri ilk derlemede çok dosya indirir).
- Ekranları taşırken platform işleri ortak arayüz arkasına: `PlatformServices` (Composable "başlatıcı" döndüren `rememberNotificationPermission/rememberBackupExport/rememberBackupPicker` + suspend işler), `PlusManager` (ortak Compose durumu + `Store`), `Reminders` (ortak ayar + `Scheduler`). Android gerçeklemesi uygulama modülünde, MainActivity kurar. Ekranlardaki isimler aynı kalınca taşımada değişiklik az olur.
- Ortak kök `@Composable fun App(onRestart)`: bebek/oturum değişiminde `key(...)` ile ağaç yeniden kurulur (iOS), Android `recreate()` geçer. ViewModel: `viewModel(key = ...) { ... }` (lifecycle-viewmodel-compose KMP).
- iOS giriş: `fun MainViewController() = ComposeUIViewController { ... }` — `LaunchedEffect` içinde servisleri kur + sözlüğü yükle, sonra kökü göster.
- `testTagsAsResourceId`, `BackHandler`, `LocalContext`, `android.graphics.Paint` (→ `TextMeasurer` + `drawText`) ortak kodda yok; expect/actual sarmalayıcı yaz.
- iOS'ta Firebase: SDK bağlamak yerine **Firebase REST** ortak kodda (Ktor 3.2.x; android: okhttp, ios: darwin). Auth: `accounts:signUp` (anonim) + `securetoken token` yenileme; Firestore: `:runQuery`, `:commit` (`updateTransforms setToServerValue REQUEST_TIME`, `appendMissingElements/removeAllFromArray`, `increment`, `currentDocument.exists`). Kurallar aynen geçerli. iOS anahtarı için `X-Ios-Bundle-Identifier` başlığı.
- Emülatörle uçtan uca test: `firebase emulators:exec --only auth,firestore --project demo-x "./gradlew :app:testDebugUnitTest --tests '*Emulator*'"`; test `FIRESTORE_EMULATOR_HOST`/`FIREBASE_AUTH_EMULATOR_HOST` yoksa `assumeTrue` ile atlanır. Kurulum yazmaları için emülatörde `Authorization: Bearer owner` kuralları atlar.
- Toplu yazmalarda kurallardaki `get()` yazma ÖNCESİ durumu görür → gönderi + yorumları tek commit'te sil (yetkisizse hiçbir şey silinmez).
- iOS kabuğu Mac'siz: **XcodeGen** `iosApp/project.yml` (pbxproj elle yazma) + SwiftUI `UIViewControllerRepresentable` → `MainViewControllerKt.MainViewController()`; derleme adımı `./gradlew :shared:embedAndSignAppleFrameworkForXcode`, `FRAMEWORK_SEARCH_PATHS=$(SRCROOT)/../shared/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)`, `OTHER_LDFLAGS=-framework Shared`, `ENABLE_USER_SCRIPT_SANDBOXING=NO`, Info.plist `CADisableMinimumFrameDurationOnPhone=true`, `ITSAppUsesNonExemptEncryption=false` (yalnızca HTTPS).
- iOS simgesi: tek 1024 PNG, opak (Android ön plan katmanını marka renginde zemine ~1.25× büyütüp koy).
- Codemagic: (1) imzasız simülatör derlemesi — Apple hesabı gerekmez, erken doğrulama; (2) TestFlight — `integrations.app_store_connect`, `ios_signing.distribution_type: app_store`, `xcode-project use-profiles`, `agvtool` + `VERSIONING_SYSTEM: apple-generic`, `xcode-project build-ipa`, `publishing.app_store_connect.submit_to_testflight`. Mac'te Gradle için `local.properties` → `sdk.dir=$ANDROID_SDK_ROOT`.
- Robolectric `android.graphics.pdf.PdfDocument` desteklemez ("document is closed") → PDF içeriğini ortak satır listesi olarak test et, çizimi cihazda dene.
- **Codemagic/Xcode derlemesi: `syncComposeResourcesForIos` "Cannot query the value of this provider because it has no value available"**: eklenti `ARCHS`'tan her mimari için hedef arar (`targetResources.getting("ios_x64").get()`); `generic/platform=iOS Simulator` hem arm64 hem x86_64 ister, projede `iosX64()` yoksa çöker → `xcodebuild ... ARCHS=arm64` (veya `iosX64()` ekle).
- **CI'da `a | xcpretty || exit ${PIPESTATUS[0]}` hatayı YUTAR** (boru hattı durumu son komuta ait) → `set -o pipefail` + `tee build.log`; derleme sonrası `Info.plist` var mı kontrol et. Yeşil derleme kanıt değildir, uygulamayı simülatörde açıp ekran görüntüsü al.
- **iOS simülatöründe dokunmadan çok ekranlı test**: `simctl` dokunamaz → ortak kodda `TestHooks` nesnesi (örnek profil, açılış sekmesi);
  iOS girişinde `NSUserDefaults.standardUserDefaults.stringForKey("mgTab")` oku (başlatma argümanları `-mgTab x` argüman alanına düşer,
  kalıcı değil). Betik: `simctl terminate` → `simctl launch <udid> <paket> -mgDemo 1 -mgTab <sekme>` → `simctl io screenshot`, her seferinde çökme kontrolü.
- **iPhone alt boş şerit**: tam ekran kaydırmalı formda `systemBarsPadding()` altta ana ekran çubuğu kadar sabit boşluk bırakır →
  dış kutuya yalnızca `windowInsetsPadding(systemBars.only(Top + Horizontal))` + `imePadding()`, kaydırılan içeriğin sonuna
  `Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))` (tüketilmiş ime boşluğunu düşer).
- **Robolectric'te ModalBottomSheet/diyalog ekran görüntüsü**: ayrı pencerede olduğu için `decorView.draw` görmez, `captureToImage` takılır →
  `WindowManagerGlobal.getInstance()` → yansıma ile `mViews` listesi → `views.last().draw(Canvas(bmp))` (onActivity içinde).
- **Sağlık içerikli uygulamada hukuki risk azaltma** (Minik Gurme): ilk açılışta zorunlu "tıbbi tavsiye değildir" onayı, her tarif/öneri
  altında kısa uyarı, malzemelerden otomatik alerjen etiketi ("İçerir: Yumurta, Süt…" + "etiketi kontrol edin"), "pediatrik/uzman onaylı"
  gibi yetki ima eden ifadeleri kaldırma, Ayarlar › Kaynaklar sayfası (DSÖ, ESPGHAN, Sağlık Bakanlığı TÜBER, AAP; "onaylamamıştır" notu).
  Kullanıcıya: TBK m.115 ağır kusur sorumluluğu sözleşmeyle kaldırılamaz → içerik doğruluğu + uzman kontrolü asıl korumadır; avukat önerilir.
- **Besin/servis çizimleri için görsel dosyası yerine Compose Canvas**: tema renklerine uyar, APK büyümez; şekli serbest metinden
  anahtar kelimeyle çıkar (`ServeShape.detect`, Türkçe çekim eklerine dikkat: "yoğurdu", "kaşığı" → kök "yoğurd", "kaşığ").
- **Sadeleştirme dersleri** (Minik Gurme): iç içe sekme 2 seviyeyi geçmesin; takip özellikleri (3 gün kuralı) bilgi sekmesinde değil takip sekmesinde;
  çok sıralı filtre çipleri yerine 2 hızlı çip + "Filtrele" penceresi; yönetici araçları (moderatör kimliği) gizli açılışla (sürüm yazısına 5 dokunuş).

## Bulut oturumunda AAB + anahtar dersleri (27 Kasım 2026, Minik Gurme 2.2.1)
- SDK yoksa: `commandlinetools-linux-*_latest.zip` → `/opt/android-sdk/cmdline-tools/latest` → `sdkmanager "platforms;android-36.1" "build-tools;36.1.0"`.
- Maven 429: `~/.gradle/init.d/central-mirror.gradle` ile `maven-central.storage-download.googleapis.com/maven2/` önce; Robolectric için aynı dosyada
  `tasks.withType(Test){ systemProperty 'robolectric.dependency.repo.url', mirror }` (yoksa Robolectric testleri `MavenArtifactFetcher` hatasıyla düşer). KSP ilk denemede düşerse tekrar çalıştır.
- Yükleme anahtarı kayıpsa: yeni PKCS12 (RSA 4096, alias upload, şifre `secrets` ile üret, ekrana basma) + `keytool -export -rfc` → `upload_certificate.pem`
  (Play'e önceden yükleme yapıldıysa "Yükleme anahtarı sıfırlama" için). Hepsi Drive'da `<Uygulama> (<paket>)` klasörüne + BENIOKU (parmak izleri).
- Drive bağlayıcısı: `.jks`/`.pem` dosya referansıyla (sha256:…) gönderilemiyor → küçük dosyayı `base64Content` ile satır içi gönder. Çağrı başına ~3 MB sınırı:
  AAB ve görsel zip'i Drive'a gitmez → SendUserFile ile kullanıcıya ver.
- Play görselleri: `:app:testDebugUnitTest` (StoreScreenshotsTest → app/build/store-shots) → `python3 tool/store_graphics.py` + `tool/promo_graphics.py`.
- iOS için yapılan inceleme düzeltmeleri ortak modülde olduğundan Android'e ayrıca taşımaya gerek yok; yalnız `iosMain`/`iosApp` değişikliklerine bak.
- Play "Faturalandırma Kitaplığı en az 8.0.0" hatası: `billing = "8.3.0"`; `queryProductDetailsAsync` geri çağrısı artık `(BillingResult, QueryProductDetailsResult)` →
  `result.productDetailsList`; isteğe bağlı `.enableAutoServiceReconnection()`. Reddedilen/yarım kalan yüklemeden sonra kod "daha önce kullanıldı" diyebilir → birkaç numara atla (Minik Gurme: 15→16 reddedildi, 20 kullanıldı). "Yerel kod sembolleri" uyarısı engelleyici değil.

## `recreate()` ViewModel'leri korur — DB kapatınca ekran donar (Minik Gurme 2.2.4)
- Belirti: kayıt "eklendi" mesajı çıkıyor ama liste/tik güncellenmiyor; uygulamayı kapatıp açınca düzeliyor.
- Neden: profil değişimi/silme `RoomDatabase.close()` + `Activity.recreate()`. `recreate()` yapılandırma değişikliği gibi davranır,
  `ViewModelStore` korunur; aynı `viewModel(key=…)` eski ViewModel'i döndürür, onun Room Flow'ları kapatılmış DB'ye bağlıdır.
- Çözüm: `onRestart = { viewModelStore.clear(); recreate() }` ve yalnızca gerçekten silinen DB'yi kapat (hepsini değil).
- Test: Robolectric'te akışı UI üzerinden yürüt (ekle → vazgeç → tik) ve `assertIsOn()`; düzeltmeyi geri alıp testin kırıldığını doğrula.

## Bulut oturumunda Gradle + Maven Central 429
- `~/.gradle/init.d/central-mirror.gradle`: `settingsEvaluated` içinde `pluginManagement` / `dependencyResolutionManagement`
  depolarındaki `repo.maven.apache.org` adresini `https://maven-central.storage-download.googleapis.com/maven2/` ile DEĞİŞTİR
  (yeni depo EKLEME: `FAIL_ON_PROJECT_REPOS` ayarında "repository was added by initialization script" hatası verir; sona eklenen ayna da
  Central 429 verince depo devre dışı kalır). Robolectric: `systemProperty 'robolectric.dependency.repo.url', mirror`.
- SDK yoksa: `commandlinetools-linux-*_latest.zip` → `sdkmanager "platforms;android-36.1" "build-tools;36.1.0"`, `local.properties` sdk.dir.

## Ödüllü reklam + kota ile topluluk yazma hakkı (Minik Gurme 2.2.4)
- KMP'de ortak `RewardedAds.Provider` arayüzü (show/preload/privacyOptions), platform kurar; kurulmamışsa düğme gizlenir.
- Android: UMP `requestConsentInfoUpdate` → `loadAndShowConsentFormIfRequired` → `canRequestAds()` ise `MobileAds.initialize`;
  `setMaxAdContentRating(G)`. Robolectric'te `Build.FINGERPRINT == "robolectric"` iken SDK'yı başlatma. AB için Ayarlar'da
  `showPrivacyOptionsForm` girişi zorunlu. Test kimlikleri varsayılan; gerçekler yalnız `-PprodAds=true` ile, eksikse `error()`.
- Kota sayaçları KeyValueStore'da gün (yerel tarih) / hafta (Pazartesi) anahtarlı; `var today` test saati; Compose için `version` sayacı.
- UI testinde 20 sn yazma bekleme süresini `Community.markWrote(0L)` ile sıfırla; AlertDialog decorView çiziminde görünmez (ayrı pencere).
- Yeni reklam = gizlilik politikası + Play Veri güvenliği ("Reklam kimliği") + "Reklam içerir" güncellemesi.

## iOS abonelik (StoreKit 2) açma ve App Store'a ilk abonelikle gönderme (Minik Gurme iOS 1.0.1, Aralık 2026)
- Sıra (kullanıcı App Store Connect'te): Ücretli Uygulamalar sözleşmesi + banka + vergi (W-8BEN ve "Certificate of Foreign Status")
  → abonelik grubu → ürünler (kimlikler koddakiyle birebir) → süre, fiyat (Türkiye taban; **yurt dışı otomatik çok ucuz çıkar**
  — ₺149,99 → $1,99; ABD/AB'yi elle $4,99/$29,99 yap) → TR/EN ad+açıklama → **Review Information** ekran görüntüsü
  (**Image (Optional)** değil; boyut iPhone ölçüsünde olmalı, ör. 1290×2796) → grup görünen adı (Display Name, "Use App Name").
- İnceleme görseli: Robolectric'te `PaywallScreen`'i sahte `Plan` listesiyle çiz (w402dp-h874dp-xxhdpi), "Google Play" yazan altlığı kırp,
  1290×2796'ya beyazla doldur. EN görselde fiyat $ olmalı.
- Ücretsiz deneme (Introductory Offer) yalnızca yıllıkta; ekranda göster: Swift'te `subscription.introductoryOffer` (.freeTrial) +
  `isEligibleForIntroOffer` → `trialDays`; ödeme düğmesi "7 gün ücretsiz dene" + "sonra ₺X/yıl, deneme bitmeden iptal ederseniz ücret alınmaz".
- `forStore()` iOS'ta Google Play → App Store çevirir; "payment handled by Google" gibi cümleleri de eklemeyi unutma. Web sitesi iki platformu anlatır.
- App Store açıklamasının sonuna Kullanım Koşulları + Gizlilik linkleri (Apple 3.1.2).
- **İlk abonelik + yeni grup gönderimi** (telefondan UI zor): ASC API ile `reviewSubmissions` taslağına abonelikler + `appStoreVersion`
  + **`subscriptionGroupVersion`** (`GET /v1/subscriptionGroups/{id}/versions`, PREPARE_FOR_SUBMISSION) eklenir, sonra
  `PATCH reviewSubmissions {submitted:true}` → WAITING_FOR_REVIEW. `subscriptionGroupSubmissions` yeni grupta 409 verir.
  Göndermeyi yalnızca kullanıcı açıkça isteyince yap (tetik dosyasında `SUBMIT=1`), sonra satırı kaldır.
