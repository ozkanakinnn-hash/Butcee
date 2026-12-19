# Haber Akışı — Sürüm kontrol listesi (7 kapı)

Her Android sürümü yayına çıkmadan önce bu kapıların hepsinden geçer. Bir kapı geçilmezse sürüm durur.

## 1. Otomatik testler
- [ ] `flutter analyze` → 0 sorun
- [ ] `flutter test` → hepsi geçti (sayı yazılır)
- [ ] Sunucu: `npm test` (firebase/functions) → hepsi geçti
- [ ] Firestore sorgu sınırı testi (`test/query_limits_test.dart`) geçti

## 2. Ekran kontrolü (çekim aracı: `tool/promo/capture.dart`, canlı veriyle)
Her ekran şu ayarlarda gözle kontrol edilir: küçük telefon (360×640) ve büyük telefon (393×852) · açık ve koyu tema · normal ve büyük yazı (×1,3).
- [ ] Bugün (karşılama + günün bülteni), Gündem/Tüm haberler, Son Dakika, Deprem, Piyasalar, Kitaplık
- [ ] Haber detayı (üst ve alt), arama (sık kelime: "altın", "deprem"), bildirimler, ayarlar, ilk açılış
- [ ] Kesilen yazı, taşma şeridi (sarı-siyah), boş ekran, yanlış etiket yok

## 3. Gerçek cihaz
- [ ] Firebase Test Lab otomatik gezinme (robo) en az 5 cihazda → 0 çökme, 0 donma (ANR)
- [ ] Bir gerçek telefonda: bildirim izni, deprem/son dakika bildirimi açılışı, paylaşım bağlantısı uygulamada açılıyor

## 4. Uzaktan kapatma düğmeleri (Firestore `app_config/main`)
Yeni özelliğin düğmesi yoksa sürüm çıkmaz.
| Düğme | Ne kapatır |
| --- | --- |
| `full_feed: false` | Android "Tüm haberler" akışı → yalnız doğrulanmış olaylar |
| `bulletin_paper: false` | Gazete düzeninde bülten → kartlı seçki |
| `share_links: false` | Paylaşımda Haber Akışı sayfası → yayıncı bağlantısı |
| `ads_enabled: false` | Tüm reklamlar |
| `home_hidden_sections: [...]` | Bugün'deki sorunlu bölüm |
| `min_build: N` | N'den eski sürümlere "güncelle" uyarısı |
| `announcement` | Herkese duyuru şeridi |
Sunucu tarafı (`sosyal_ayar` ya da Telegram paneli): `x_enabled`, `x_deprem`, `x_piyasa`, `x_haftalik`, `x_kaynak_yanit`, `flood_otomatik`, `saglik_alarm`.

## 5. İç kullanım (en az 3 gün)
- [ ] Siz + kapalı test kullanıcıları; Crashlytics çökmesiz kullanıcı oranı ≥ %99,5
- [ ] Telegram sağlık alarmı (`saglikTick`) bu sürede sorun bildirmedi ya da bildirilenler kapandı

## 6. Kademeli yayın
- [ ] %10 → 24 saat → %50 → 24 saat → %100
- [ ] Her basamakta Play Vitals: kullanıcının gördüğü çökme oranı < %1,09 ve ANR < %0,47 (Google'ın uyarı sınırları; hedef bunların çok altı)
- [ ] Sorun varsa: yayını durdur, ilgili düğmeyi kapat, düzeltmeyi çıkar

## 7. Yayından sonra
- [ ] Sağlık alarmları açık; Crashlytics e-posta uyarıları açık (Firebase Console → Crashlytics → Uyarılar)
- [ ] İlk 48 saat yorumlar okunur ve yanıtlanır
- [ ] Bu dosyaya öğrenilen yeni hata/çözüm eklenir

## Sağlık alarmı neleri izler (sunucu, 30 dakikada bir)
Haber çekimi (90 dk), bülten (dilimden 45 dk sonra), yapay zekâ editörü (gündüz 6 saat), deprem denetimi (15 dk), piyasa (3 saat), X gönderimi hatası, yapay zekâ hata oranı (>%50). Aynı sorun 6 saatte bir hatırlatılır, düzelince "✅ Düzeldi" gelir.
