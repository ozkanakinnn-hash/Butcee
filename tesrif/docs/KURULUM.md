# Teşrif: kurulum ve yayın

Bilgisayara ya da Mac'e gerek yok; hepsi tarayıcıdan yapılır. Şifre ve anahtarları yalnız GitHub sırlarına yaz, başka hiçbir yere yapıştırma.

## 1. Firebase (ücretsiz Spark planı)

1. console.firebase.google.com: **Create a project**. Proje kimliği davet bağlantısının adresi olur (`kimlik.web.app`) ve sonradan değişmez.
2. **Build > Authentication > Get started** düğmesine bir kez dokun.
3. **Project settings > Service accounts > Generate new private key**: inen JSON dosyasının tamamını kopyala.
4. GitHub'da Butcee deposu, **Settings > Secrets and variables > Actions**:
   - **Secrets** bölümüne `TESRIF_FIREBASE_SERVICE_ACCOUNT` (kopyaladığın JSON),
   - **Variables** bölümüne `TESRIF_DESTEK_EPOSTA` (sayfalarda herkese görünecek destek adresi).
5. **Actions > Teşrif - Firebase kurulum ve yayın > Run workflow**.

İş akışı Firestore'u `europe-west1` bölgesinde açar, girişleri etkinleştirir, kuralları ve davetli sayfasını yayınlar, sonra canlı sunucuyu dener. Yetki hatası alırsan Google Cloud Console'da IAM bölümünden aynı hizmet hesabına **Editor** rolü ver ve yeniden çalıştır.

## 2. App Store

1. Sırlar: `APPLE_TEAM_ID`, `ASC_KEY_ID`, `ASC_ISSUER_ID`, `ASC_PRIVATE_KEY` (diğer uygulamalarla aynı değerler).
2. **Actions > Teşrif - iOS mağaza bilgileri**, işlem `kimlik`: `akin.ai6` kaydedilir.
3. App Store Connect: **Apps > + > New App** (iOS, Turkish, `akin.ai6`, SKU `akin.ai6`).
4. **Actions > Teşrif - iOS App Store yükleme**, bitince **Teşrif - iOS mağaza bilgileri**, işlem `magaza`.
5. App Store Connect'te **App Privacy** yanıtlarını gir, sürümü denetle, **Submit for Review**.

**App Privacy yanıtları** (hepsi: App Functionality, kimliğe bağlı, izleme yok): Name, Email Address, Phone Number, Physical Address, Other Financial Info (IBAN), Contacts, Photos or Videos, Other User Content, User ID.

## 3. Google Play

İmzalı paket: `KEYSTORE_PATH=… STORE_PASSWORD=… KEY_PASSWORD=… ./gradlew :app:bundleRelease`. Metinler ve veri güvenliği yanıtları `store/play/magaza-metni.md` içinde.

## 4. Bildirilen davetler

Bildirimler Firestore'da `reports` koleksiyonuna düşer; uygulama bunun için bildirim göndermez, düzenli bakılmalıdır. Kurala aykırı daveti kapatmak için `blocked` koleksiyonuna kimliği davet kodu olan boş bir belge ekle.
