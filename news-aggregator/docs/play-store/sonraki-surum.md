# Sonraki sürüm (Android 1.0.5 / kod 201 · iOS 1.0.5) — birikmiş değişiklikler

Bu dosya, son yayınlanan sürümden (Android 1.0.4 kod 200, iOS 1.0.4 yapı 12 — 27 Kasım 2026) sonra yapılan ve
**bir sonraki derlemeye girecek** değişiklikleri toplar. Yeni sürüm derlenip mağazaya gönderilince bu liste
"Yayınlananlar" bölümüne taşınır ve boşaltılır.

## Sonraki sürüme girecekler
- **Uçtan uca ekran (Play uyarısı, SDK 35+):** `MainActivity` → `WindowCompat.setDecorFitsSystemWindows(false)`,
  `main.dart` → `SystemChrome.setEnabledSystemUIMode(SystemUiMode.edgeToEdge)`. Kullanımdan kaldırılmış çubuk rengi
  API'leri kullanılmıyor. Gündem ve maç ayrıntısı listelerine alt sistem çubuğu boşluğu eklendi.
  → Play Console'daki "Uçtan uca ekran tüm kullanıcılara gösterilmeyebilir" uyarısı bu sürümle kapanmalı.

- **Gündem'de editör seçimi (Aşama 8):** Gündem sekmesinin ilk sayfasında, sunucunun önem puanı 75 ve üstü
  verdiği en fazla 10 haber (`app_config/gundem`, her 20 dk güncellenir) en üstte; ardından normal akış (tekrarsız).
  Belge yoksa sekme eskisi gibi çalışır. Kod: `news_repository.dart` `_editorPicks()`.

- **Apple 4.2.2 düzeltmesi (2 Ara 2026):** uygulama içi haber detay ekranı (`article_detail_page.dart`: özet, saat,
  editör puanları, "Bu haberi kimler verdi?", benzer haberler, yazı boyutu; "Haberin tamamını yayıncıda oku" → WebView),
  bildirimden açılan haber de detayda (sunucudan özet tamamlanır).
- **Ana ekran öne çıkanlar** (`home_highlights.dart`): 5 dakikada gündem kartı, kısayollar (deprem, piyasa, kitaplık),
  **Editörün seçimi** (`app_config/gundem`, önem/doğruluk puanı, ilgi alanına uyanlar önce "SENİN İÇİN · EKONOMİ").
  Canlı skor öne çıkarılmıyor (yalnız Tümü ve Futbol sekmesinde).
- **Sekme sırası:** Son Dakika, Gündem, ilgi alanları (seçilen sırayla), **Tümü en sonda** (`orderTabs`).
- **iPad:** NavigationRail (genişlik ≥ 840), içerik okunabilir genişlikte (`responsive.dart`).

## Mağaza sürüm notu taslağı (tr-TR)
```
• Yeni haber detay ekranı: özet, "Bu haberi kimler verdi?", benzer haberler
• Yapay zekâ editörünün seçimi: ilgi alanlarınıza göre günün öne çıkanları
• Son Dakika ve Gündem önde, "Tümü" en sonda
• Ekran artık telefonun tamamını kullanıyor (Android 15 uyumlu)
• Küçük düzeltmeler ve iyileştirmeler
```

## Derleme hatırlatmaları
- Android sürüm kodu **201**'den devam (125 Play'de reddedildi; 200 yüklendi). pubspec: `version: 1.0.5+201`.
- iOS: `ios/RELEASE_VERSION` → `1.0.5` (yükleme), sonra `ios/SUBMIT_VERSION` → `1.0.5 <yapı>` (incelemeye gönderim).
- iOS "Yenilikler" metni: `docs/ios/yenilikler.txt` (1.0.4 ilk yayındı; 1.0.5'ten itibaren bu alan zorunlu).

## Yayınlananlar
- **1.0.4** (Android 200 · iOS 12, 27 Kas 2026): gazete düzeninde gündem, bülten güvencesi, uzaktan ayar
  (`app_config/main`), bayat canlı skoru gizleme, birikmiş haber bildirimlerini tek bildirimde toplama, Türkçe büyük harf.


## Bekleyen (uygulama güncellemesi gerektirir) — 29 Kasım 2026, hatırlatılacak
- ✅ (Aşama 8 ile yapıldı, yukarıda) **Gündem sekmesini editör (Gemini) doldursun:** Sunucu ilgi çekici ekonomi/bilim/sanat/sosyal medya haberlerini
  "gündem" olarak işaretleyecek (ör. `gundem_ai: true` + `gundem_at`); uygulamadaki Gündem sekmesi sorgusu
  `category_id == gundem` YERİNE/YANINDA bu alanı kullanmalı. Sunucu tarafı bu sürümle birlikte yazılacak.
