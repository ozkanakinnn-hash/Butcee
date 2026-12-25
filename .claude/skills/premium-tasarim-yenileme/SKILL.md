---
name: premium-tasarim-yenileme
description: Mevcut bir mobil uygulamanın (SwiftUI veya Jetpack Compose) arayüzünü işlevleri bozmadan tek bir premium tasarım diline (ör. Midnight Blue gece mavisi + cam efekti) taşıma. Referans görselden ana sayfa kurma, ortak renk/kart sistemi, özel alt menü, ekran ekran yenileme, Mac olmadan CI ekran görüntüsüyle doğrulama. "Tasarımı yenile", "tema değiştir", "referans görsele benzet", "premium görünüm" isteklerinde kullan.
---

# Premium tasarım yenileme (işlevleri koruyarak)

Kullanıcı: Özkan (Türkçe konuş). Mac/iPhone yok → iOS derleme ve görsel kontrol GitHub Actions'ta (`ios-build.yml`: derleme + birim test + simülatör ekran görüntüleri `docs/screenshots-ios/`).
İlk uygulama: Ezan & Vakit iOS, Aralık 2026 — "MIDNIGHT BLUE" (commit 967497b, dal `ccr-220041a8-fdjzbw`).

## Sıra (kontrolsüz toplu değişiklik yapma)
1. **Analiz:** renkler nereden geliyor? (iOS: `Core/Theme.swift` → `Palette` + `@Environment(\.palette)`; Android: `ui/theme`). Sabit renkleri bul:
   `grep -rn "Color(hex\|Color\.\(yellow\|orange\|black\|green\)" Screens Components` ve widget/Canlı Etkinlik dosyaları.
2. **Ortak sistem önce:** tek renk kaynağı (`enum Midnight`), `Palette.midnight`, `card()` → cam kart (yarı saydam gradyan + ışıklı ince kenar + yumuşak gölge, gölge yalnız arka plan şekline), ortak zemin (`MidnightBackdrop`), UIKit çubukları (`MidnightChrome.apply()` → UINavigationBar/UISegmentedControl appearance). Palet üzerinden giden ekranlar otomatik dönüşür.
3. **Ana sayfa** referansa göre; sonra Kıble, Zikirmatik, Kaza, Kur'an, Takip, Dahası; en son widget + Canlı Etkinlik + AccentColor + LaunchBackground (açılışta beyaz parlama olmasın).
4. CI'da derle → ekran görüntülerine bak → düzelt.

## Kurallar (kullanıcının açık istekleri)
- Veri, bildirim, vakit kaynağı (Diyanet), kıble sensörü, zikir/kaza kayıtları, testTag/argümanlar **değişmez**. Yalnız görünüm.
- Sistemde olmayan özelliği varmış gibi gösterme: referanstaki "3/5 Gün oruç" halkası → mevcut **Bugün kılınan vakit halkası + seri** (PrayerLog). Sahte bildirim noktası (kırmızı rozet) koyma.
- Her hızlı erişim kartı gerçek ekrana gider (Dua Et → Ayet & Dua ekranı `Route.spiritual`).
- Eski tema seçimi kaldırılırsa kayıtlı `UserDefaults` değerleri silinmez; ayarlarda tek satırlık bilgi kalır.
- Büyük görsel ekleme: referans görseli kırp + küçült + WebP (`PIL`, 900 px, q72 ≈ 77 KB). `python3 -I` ile.
- Mavi vurgu dengeli: metin/ikon vurgusu açık mavi `#55C8FF` (kart zemininde ~7.4:1); `#168BFA` yalnız dolgu (beyaz yazı ~3.4:1, kalın/büyük yazıda). Seçili öğe: `#16B9FF→#168BFA` gradyan + hafif ışıma.

## Midnight Blue paleti
`bg #06152F · bg2 #081C3B · card #102D55 · well (kart içi) #0B2246 · border #1B5792 · accent #168BFA · light #55C8FF · bright #16B9FF · text #F4F8FF · text2 #A9C4E5 · danger #FF8A80`

## SwiftUI ipuçları / tuzaklar
- Özel alt menü: `TabView` köşeleri yuvarlanamaz → `ZStack { switch tab {...} }` + `.safeAreaInset(edge: .bottom)` ile kendi çubuğun. Yalnız seçili sekmeyi çiz (opacity ile hepsini canlı tutma: Kıble pusulası `onDisappear` almaz, sensör açık kalır). Her sekmenin yolunu `@State paths: [[Route]]` ile sakla; seçili sekmeye tekrar dokununca `paths[i] = []`. Klavye açılınca çubuğu gizle (`keyboardWillShow/Hide`).
- Form/List satırları sistem grisi kalır → bölümleri `Group { ... }.listRowBackground(...)` ile sar + `.scrollContentBackground(.hidden)`.
- `.foregroundStyle(.white.opacity(x))` yerine `Color.white.opacity(x)` yaz (genel bağlamda belirsizlik riski).
- Swift sözlük literalinde aynı anahtar iki kez → çalışma anında çökme. L10n `extra`'ya eklemeden önce `grep -c '"anahtar":'`.
- Ana sayfa üst görseli: `ScrollView.background(alignment: .top) { HeroBackdrop() }` + içinde `.ignoresSafeArea(edges: .top)`; soldan ve alttan koyu gradyan (metin okunur, zemine yumuşak geçiş).
- Ekran görüntüsü betiğinde çökme kontrolü `launchctl list | grep` ile **yapılmaz** (simülatörde her ekrana yanlış CRASH yazar); `~/Library/Logs/DiagnosticReports` içindeki rapor sayısını önce/sonra karşılaştır.

## Android'e (Compose) taşırken
Aynı paleti `ui/theme/Color.kt` + `darkColorScheme` olarak tek kaynaktan ver; cam kart = `Brush.linearGradient` + `BorderStroke(1.dp, Brush)` + düşük `shadow`; alt menü `NavigationBar` yerine yuvarlatılmış `Surface` + `Row`. Görsel kontrol: Robolectric `@GraphicsMode(NATIVE)` + `qualifiers = "w360dp-h640dp"` (küçük) ve `w411dp-h891dp` (büyük) ile çiz, testi sonra sil.
