# CLAUDE.md

**Teşrif**: online davetiye uygulaması. Kurulum ve yayın adımları `docs/KURULUM.md`.

## Temel bilgiler
- Paket ve bundle kimliği `akin.ai6` (yayından sonra değişmez), Kotlin paketi `akin.tesrif`. Sürüm yalnızca `gradle.properties` (`APP_VERSION_*`).
- Compose Multiplatform: ekranlar ve mantık `shared/src/commonMain`; `app/` Android, `iosApp/` Swift kabuğu (XcodeGen).
- Metinler `i18n/Strings.kt` içinde Türkçe + İngilizce. Yeni metin iki dilde yazılır.
- Çalışmayan özellik gösterilmez: her düğme gerçek bir iş yapar. Gerçek zamanlı bildirim, uygulama içi fotoğraf yükleme, ödeme yoktur; varmış gibi yazma.
- Bu klasör Butcee deposunun içinde bağımsız bir Gradle projesidir; komutlar `tesrif/` içinden çalışır. Depo herkese açıktır: kişisel bilgi, anahtar, ekran görüntüsü koyma. İlk geçmiş ve referans görselleri özel `Davet` deposundadır.

## Sunucu
- Firebase Spark, SDK yok: `data/Backend.kt` REST ile konuşur. Proje bilgisi `files/firebase.json`; `tesrif-firebase.yml` iş akışı doldurur. Boşsa uygulama yayımlamayı açıkça reddeder.
- Veri: `invites/{kod}` + `links/{token}`, `media/cover`, `replies/{rid}`; `users/{uid}/events/{kod}`; `reports`; `blocked` (yalnız konsoldan). Davet JSON'u `Invite` sınıfı ile `web/public/app.js` arasında sözleşmedir: birini değiştirirsen ötekini ve kuralları da güncelle.
- Davetli listesi yalnız hesaba e-posta eklenince eşitlenir; yayımlanınca listedeki adlar kişiye özel bağlantılara yazılır. Bu değişirse `tools/build_pages.py` içindeki gizlilik metni de değişir.
- `DESTEK_EPOSTA` sayfalarda yer tutucudur, yayında değiştirilir; gerçek adres depoya yazılmaz.

## Komutlar (LC_ALL=C.UTF-8 şart)
```bash
firebase emulators:exec --only auth,firestore --project demo-tesrif "node web/test/rules.test.mjs && ./gradlew :app:testDebugUnitTest"
firebase emulators:exec --only auth,firestore,hosting --project demo-tesrif "node web/test/page.test.mjs"
./gradlew :app:lintDebug :app:assembleRelease :shared:compileKotlinIosSimulatorArm64
SHOTS=/tmp/shots SHOT_LANG=tr ./gradlew :app:testDebugUnitTest --rerun --tests '*ShotsTest'   # sonra en; ardından tools/store_shots.py /tmp/shots
python3 tools/build_pages.py      # belgeler (elle düzenleme)
python3 tools/build_designs.py    # tasarımlar
node tools/make_icons.mjs         # simgeler; mağaza simgelerini ardından saydamlıksız RGB'ye çevir
```

## Tasarım
- Nar teması `ui/theme/Theme.kt`: beyaz zemin, nar kırmızısı ana eylem, firuze olumlu durum. Renk sabiti yazma, paleti kullan.
- Tasarım görselleri yalnız CC0 ya da kamu malı; kaynak `catalog/sources.json` içine yazılır.
- 320 dp genişlik + 1,3 yazı ölçeğinde taşma olmamalı. Emoji yok.
- `testTag`'ler testlerin, `tools/emulator_smoke.py` ve `FlowTests.swift`'in ortak adıdır.

## Yayın
- İş akışları kök `.github/workflows/tesrif-*.yml`.
- iPhone: `tesrif-ios-magaza.yml` (durum | kimlik | magaza), `tesrif-ios-release.yml`. Hiçbiri incelemeye göndermez.
- Anahtar deposu, şifre, `.p8`, hizmet hesabı JSON'u depoya girmez.
