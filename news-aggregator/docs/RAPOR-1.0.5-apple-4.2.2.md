# Haber Akışı 1.0.5 — Apple 4.2.2 geliştirme ve risk analizi raporu

2 Aralık 2026 · çalışma dalı `claude/haber-1.0.5-gelistirme` (yedek; ana dal `claude/haber-akisi-2026-11` dokunulmadı)

## 0. Şu ana kadar yapılanlar (kod yazıldı, mağazaya GÖNDERİLMEDİ)
Bu rapordan önce, Seçenek 2 onayıyla başlayan ilk paket yedek dalda (commit `1.0.5 ara iş`) duruyor:
- **Haber detay ekranı** `lib/pages/article_detail_page.dart`: görsel, kategori, başlık, kaynak + saat, özet, editör puanları
  (editör seçiminden açılınca), "Bu haberi kimler verdi?", benzer haberler, yazı boyutu, Kaydet/Paylaş/Kaynağı gizle,
  "Haberin tamamını yayıncıda oku" → mevcut WebView. Bildirimden açılan haber de bu ekrana gelir.
- **Ana ekran öne çıkanlar** `lib/widgets/home_highlights.dart`: 5 dakikada gündem kartı, kısayollar (deprem, piyasa, kitaplık),
  **Editörün seçimi** (sunucunun zaten yazdığı `app_config/gundem`; ilgi alanına uyanlar önce, "SENİN İÇİN · EKONOMİ").
- **Sekme sırası** (senin isteğin): Son Dakika → Gündem → ilgi alanların (seçtiğin sırayla) → **Tümü en sonda**.
  Canlı skor artık ön planda değil (yalnızca Tümü ve Futbol sekmesinde).
- **iPad**: genişlik ≥ 840'ta yan menü (NavigationRail), içerikler okunabilir genişlikte ortalanmış.
- Sürüm `1.0.5+201`; Apple notu (`notes.txt`, artık yanlış olan "No AI services" düzeltildi), cevap taslağı `cevap-4.2.2.txt`.
- Testler: eski 48 + yeni 8 = **56 geçti**, `flutter analyze` temiz (bu kapta Flutter 3.50.1).

## 1. Mevcut mimari (incelendi)
| Katman | Durum |
|---|---|
| Uygulama | Flutter (tek kod tabanı iOS + Android), `lib/pages` 13 ekran, `lib/widgets`, `lib/services` |
| Veri | Firestore okuma: `articles`, `categories`, `briefings`, `notifications`, `matches`, `market`, `quakes`, `app_config/*` |
| Cihaz verisi | `SharedPreferences`: ilgi alanları, ayarlar, arama geçmişi, kitaplık (`library_*`) — hesap yok |
| Bildirim | FCM konu aboneliği (`news_<kategori>`, seviye konuları); jeton/abonelik `notification_service.dart` |
| Sunucu | Cloud Functions: RSS çekme, hikâye kümeleme (`importance.js`, `notify_state/news.stories`), önem/doğruluk puanı (`puan.js`), Gemini editörü, bülten |
| Güvenlik | `firestore.rules`: haber koleksiyonları herkese yalnız okuma, `list` sınırı 50; yazma yalnız sunucu |

## 2. İstenen özellikler — mevcut durum
| İstek | Durum | Eksik olan |
|---|---|---|
| **A. Kişisel kütüphane** | ✅ Büyük ölçüde VAR (1.0.1): kaydet (≤300), okuma geçmişi (≤200), kaydedileni sil (kaydır + geri al), gizlenen kaynaklar — cihazda | "Favori" ayrı liste değil; **elle "okundu/okunmadı işaretle"** yok; kaydedilen haberin **çevrimdışı açılması** yalnızca başlık/özet (tam metin yayıncıda) |
| **B. Kişiselleştirme** | ✅ VAR: ilk açılışta ilgi alanı seçimi, takip et/çıkar, sürükleyerek sıralama, sonradan değiştirme | Ana sayfa **bölümlerini** (bülten, editör seçimi, deprem…) açıp kapatma/sıralama yok |
| **C. Gelişmiş arama** | 🟡 KISMEN: başlık+kaynakta arama, arama geçmişi (8), "sonuç yok" metni | **Kategori / kaynak / tarih süzgeci** yok; boş ekran sade bir metin |
| **D. Olay ilişkilendirme ve kaynak karşılaştırma** | 🟡 KISMEN: sunucu olayları zaten kümeliyor; haberde yalnızca yayıncı **adları** (`also_by`) var | Diğer yayıncıların **başlıkları ve bağlantıları** uygulamaya ulaşmıyor → başlık/rakam farkı gösterilemiyor |
| **E. Günlük kişisel pano** | 🟡 KISMEN: ilk sekmenin üstünde öne çıkanlar (bu paket) | Ayrı "Bugün" ekranı: takip edilen alanlardaki gelişmeler, olay dosyaları, kaydedilenler, son okunanlar |
| **Yapay zekâ hazırlığı** | Sunucuda Gemini zaten çalışıyor (bülten özeti, editör, bildirim seçimi; ücretsiz kota, anahtar sunucuda) | Uygulama tarafında modüler arayüz yok |

## 3. Dosya bazında önerilen değişiklikler
**Uygulama (Flutter)**
- `services/library_store.dart` — `markUnread/markRead(elle)`, `favorites` (yıldız) listesi; mevcut anahtarlar AYNEN kalır (göç yok, yalnız yeni anahtar `library_favorites`).
- `pages/library_page.dart` — sekmeli Kitaplık: Kaydedilenler · Favoriler · Geçmiş · Gizlenen kaynaklar; çok seçimli silme.
- `pages/search_page.dart` + `news_repository.searchArticles` — süzgeç çipleri: kategori, kaynak, tarih (bugün / 3 gün / 7 gün). Kategori ve tarih istemcide süzülür (yeni Firestore dizini GEREKMEZ); boş/hata/yükleniyor ekranları.
- `pages/today_page.dart` (yeni) — **Bugün panosu**: bülten, takip edilen alanlardaki önemli gelişmeler, editörün seçimi, olay dosyaları, kaydedilenler, kaldığın yer.
- `pages/story_page.dart` (yeni) — **Olay dosyası / kaynak karşılaştırma**: yayıncı başına başlık, saat, bağlantı; rakam farkı vurgusu.
- `pages/settings_page.dart` — "Ana sayfa düzeni": pano bölümlerini aç/kapat + sırala (cihazda).
- `services/ai_assistant.dart` (yeni, arayüz) — bkz. §5. İlk sürümde kullanıcıya hiçbir yapay zekâ düğmesi eklenmez.
- `theme.dart` — seçilecek tasarım yönü (A veya B) için yazı tipleri ve renk belirteçleri.

**Sunucu (yalnız EKLEME, zorunlu olan tek değişiklik — D için)**
- `notify.js` `writeExtras` zaten haberlere `also_by` yazıyor; aynı güncellemeye **`story_id`** ve **`story_items`** (yayıncı, başlık, adres, saat; en çok 8) eklenir. Mevcut alanlar değişmez, koleksiyon eklenmez. Deploy'u sen Cloud Shell'den yaparsın.
- Yanlış eşleşme koruması (istediğin gibi yalnız başlık benzerliğine güvenmez): aynı kategori + 36 saat penceresi + ortak özel isim/sayı + başlık benzerlik eşiği; zayıf eşleşme "olası ilgili" olarak ayrı gösterilir, olay dosyasına girmez. Rakam farkı mevcut `trust.conflicts` ile (aynı birimde farklı sayı).

## 4. Riskler ve önlemler
| Risk | Etki | Önlem |
|---|---|---|
| Sunucu alanı eklemek deploy gerektirir | D özelliği deploy'a kadar boş | Uygulama alan yoksa bölümü gizler; eski sürümler alanı yok sayar (geriye uyumlu) |
| Yanlış olay eşleşmesi | Yanıltıcı karşılaştırma | Çok koşullu eşleşme + "olası ilgili" ayrımı; testlerle örnek vakalar |
| Arama süzgeçleri yeni dizin isteyebilir | Sorgu hatası | Süzme istemcide; Firestore sorgusu değişmez |
| Tasarım değişikliği mevcut ekranları bozabilir | Görsel gerilemeler | Ekran görüntüsü aracı (`tool/promo`) ile önce/sonra karşılaştırma; tüm testler |
| Bildirim altyapısı | Bildirim kaybı | `notification_service.dart` ve konu adlarına DOKUNULMAZ |
| Kapsam büyük | Apple'a dönüş gecikir | §7'deki iki seçenek |
| Gizlilik etiketleri | Yanlış beyan | Yeni veri toplanmıyor (her şey cihazda); App Privacy değişmez, notlarda Gemini sunucu kullanımı yazıldı |

## 5. Yapay zekâ asistanı — modüler hazırlık (ayrı aşama)
- Uygulamada `AiAssistant` arayüzü: `summarize(article)`, `dailyDigest()`, `ask(article, question)`, `cluster()`; her biri
  `AiResult.unavailable` döndürebilir. İlk sürümde tek gerçek uygulama: **sunucunun zaten ürettiği** bülten özeti (`briefings.ai_summary`).
- Anahtar uygulamaya ASLA gömülmez; ileride soru-cevap bir **Cloud Function (callable)** üzerinden, App Check zorunlu ve kullanıcı başına günlük sınırla.
- Ücretsiz Gemini kotası mevcut paylaştırmayla (`ai_usage`) korunur; AI çalışmıyorsa ekran "şu an kullanılamıyor" der, sahte sonuç üretmez.
- Bu sürümde kullanıcıya çalışmayan bir AI özelliği gösterilmez.

## 6. Daha önce bekletilen işler (bu güncellemeye eklenebilecekler)
| İş | Not | Öneri |
|---|---|---|
| 🔔 **Yerel haberler** (il tespiti, "İZMİR'DEN" bölümü) | Sunucu `cities.js` + uygulama "Yerel" ilgisi + elle il seçimi | Panoya çok uyuyor; 1.0.5'e ekle (sunucu ekleme + deploy) |
| Uzaktan tasarım/düzen (Seçenek 3) | `app_config/main` genişletmesi | Pano bölümlerinin sırasını uzaktan da yönetmek için küçük bir sürümü eklenebilir |
| iOS AdMob kimlikleri | iOS'ta reklam yok | İncelemeden sonra (inceleme riskini artırmasın) |
| "Crystal Palace 2-3 Hull City" başlık sorunu | Kaynak A Spor | Ayrı küçük düzeltme |
| Tanılamada "Son hata" temizlenmiyor | Küçük | 1.0.5'e eklenir |

## 7. Uygulama sırası (her adımdan sonra analyze + test)
1. ✅ Analiz ve bu rapor · ✅ yedek dal
2. Kütüphane: favoriler, elle okundu/okunmadı, toplu silme
3. Kişiselleştirme: ana sayfa düzeni (bölüm aç/kapat/sırala)
4. Arama: kategori/kaynak/tarih süzgeci, boş/hata ekranları
5. Sunucu ekleme (`story_items`) + olay dosyası ekranı + kaynak karşılaştırma
6. Bugün panosu (+ yerel haberler seçersen)
7. Seçilen tasarım yönü (A/B) tüm ekranlara
8. Doğrulama: RSS ve bildirim testleri (sunucu 229 test), Flutter testleri, ekran görüntüleri (telefon + iPad)
9. TestFlight → senin cihaz onayın → Apple'a cevap + incelemeye gönderim

Tahmini süre: 2–6 arası bu oturumda yapılabilir; sunucu kısmı senin deploy'unu bekler.

## 8. App Store gönderim kontrol listesi (2 Aralık gece durumu)
- [x] Özgün yerel işlevler: Bugün panosu, olay dosyası, haber detayı, Kitaplık, süzgeçli arama, yerel haberler (testli + ekran görüntüsü)
- [x] Kişiselleştirme kalıcı: ilgi alanı, il, pano düzeni SharedPreferences'ta (test: uygulama yeniden yüklenince korunuyor)
- [x] Kaydedilenler, favoriler, geçmiş kalıcı (test)
- [x] Arama süzgeçleri doğru (test: kategori/kaynak/tarih)
- [x] Kaynaklar şeffaf: her başlıkta yayıncı adı + "tamamını yayıncıda oku"; olay dosyasında her yayıncı ayrı
- [x] Çevrimdışı: kaydedilen haberin başlık + özeti cihazda (tam metin yayıncıda — Apple notunda yazıyor)
- [x] Bildirim altyapısına dokunulmadı; sunucu testleri 252/252
- [x] Flutter analyze temiz, 64/64 test; GitHub CI analiz+test ✅ (APK adımı eski AGP sorunu)
- [ ] **Sunucu deploy** (senin Cloud Shell'den) — olmadan olay dosyası ve il haberleri boş görünür
- [ ] iOS derlemesi TestFlight'ta ve senin cihaz denemen
- [x] Gizlilik: yeni veri toplanmıyor (her şey cihazda); notta Gemini'nin yalnız sunucuda kullanıldığı yazıyor
- [x] İnceleme notu adım adım güncel (`notes.txt`), cevap taslağı (`cevap-4.2.2.txt`)
- [ ] Yeni ekran kaydı yok (eski 1.0.0 videosu) — isteğe bağlı

## Tasarım önerileri
`docs/tasarim/yon-A-gazete.png` — serif başlıklar (Newsreader), kâğıt zemin, ince çizgiler: gazete güvenilirliği.
`docs/tasarim/yon-B-modern-pano.png` — Inter, kartlar, "Günaydın" panosu, sekmeli detay (Özet / Kaynaklar / Gelişmeler).
Not: maketlerde "Bugün" panosu ilk sekme ve alt menüde "Kitaplık" var; sekme sırası Bugün → Son Dakika → Gündem → ilgi alanları → Tümü.
