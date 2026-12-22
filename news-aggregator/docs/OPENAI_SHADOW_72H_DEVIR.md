# Haber Akışı — onaylı 72 saat gölge pilotu
22 Aralık 2026. Kullanıcı gölge testi aşamasını onayladı. Canlıda ücretli API çağrısı ve deploy henüz yapılmadı; Firebase erişimi/secret bağlaması için Claude Code + kullanıcı Cloud Shell adımı gerekir. Ücretsiz ajanlar ve canlı yayın düzeni korunur. Tanıdık Yabancı (8 USD) ayrıdır, Haber Akışı (2 USD) ayrıdır. Yeni servis satın alma yok.

## Claude Code paketleme notu
İzole dal `codex/haber-shadow-72h` mevcut `claude/haber-akisi-2026-11` dalından oluşturuldu. Üretim dalını değiştirmedik. Dört dosyayı güncel kopyayla uyumlu aktar:
- index.js: OPENAI_API_KEY defineSecret, yalnız fetchRssFeeds, briefingTick, briefingTickLate secrets listesine ekli. Mevcut fonksiyon ve saatler değişmedi.
- src/openai-editor.js: shadow modda geçerli, en fazla 72 saat gelecekte bir `shadow_until_ms` şartı. Süresi dolunca ücretli çağrı yok; aylık shadow tavanı 0.30 USD ve günlük 10 çağrı kodda uygulanır (kullanıcı ayarı yalnız düşürür); pilot model sabit. Ay değişiminde defter yenilenir, 72 saatin iki aya yayılması iki ayrı aylık tavan anlamına gelebilir; 2 USD/ay Haber Akışı sınırı korunur. Süre geçince ücretli çağrılar kesilir; gölge kaydı/ayarı off yapılabilir.
- scripts/sosyal-ayar.js: tek başına `hibrit_test_baslat=true` ile 72 saat, shadow, openai true, 0.30 USD ve 10/gün. Kullanıcı kendi aktivasyonunda komutu bir kez çalıştırır. Önceki harcama/rezerv sıfırlanmaz. Enforce açılmaz.
- test/hibrit-editor.test.js: 20/20 yerel birim testi; iki yeni deadline/limit testi. Syntax check index ve ayar scripti geçti. Tam Firebase emülatörü ve X/Make entegrasyon paketi bu dalda yerelde yeniden çalıştırılmadı; Claude çalıştırmalı. Başarısızsa deploy yok.
- Kod testinin başarılı olması gerçek çağrı/sonuç doğrulaması değildir.

## Güvenli sırayla canlı test
1. Güncel Claude Code dalına uyumlaştır, mevcut full test suite ve emülatörü çalıştır, yeni ayrı ZIP hazırla. Üretim projesi haber-68a3c, mevcut paketi geri dönüş için sakla. Önce off olduğunu doğrula. Firebase key'i yalnız kullanıcı Secret Manager'a ekler; GitHub, sohbet, ZIP, mobil veya shell komut metnine değer konmaz. OpenAI hesabındaki mevcut faturalandırma kullanılır, yeni anahtar ayrı Haber Akışı amaçlı oluşturulabilir.
2. Cloud Shell proje firebase dizininde: `npx -y firebase-tools@15 functions:secrets:set OPENAI_API_KEY --project haber-68a3c` (etkileşimli gizli giriş). Paket gerçekten güncellenmiş olmalı. Yalnız üç değişen işlevi deploy et: `npx -y firebase-tools@15 deploy --only functions:fetchRssFeeds,functions:briefingTick,functions:briefingTickLate --project haber-68a3c` (kurulum bağımlılıkları önceden). Diğer kodlar canlıda güncel değilse Claude tam uyumluluğu doğrulasın. Silme onayı verilmesin.
3. Deploy başarılı ve off doğrulanmışsa, mevcut yetkili Cloud Shell Firebase ADC ile functions dizininde `GCLOUD_PROJECT=haber-68a3c node scripts/sosyal-ayar.js "hibrit_test_baslat=true"` komutunu yalnız bir kez çalıştır. Anahtar erişilebilir olacağından bu adım ücretli çağrıları başlatabilir; kullanıcı gölge modunu onayladı. Test süresini kontrol et. Başarısızlıkta 72 saati yeniden başlatma.
4. Firestore sunucu kayıtları `hibrit_log`, `hibrit_isler`, `hibrit_butce` içinden role göre gerçek ücret, accept/revise/reject, invalid, fallback ve günlük çağrıları raporla; güvenlik/kalite için mevcut ücretsiz içerikle kıyasla. Kaynak metinleri teyit et, gerekçe ve özgünlük kontrolü. X/Make/FCM yayımları OpenAI tarafından değişmez. Ücretli süre bittiğinde `GCLOUD_PROJECT=haber-68a3c node scripts/sosyal-ayar.js "hibrit_mod=off, hibrit_openai=false"`; mevcut ücretsiz ajanlar devam. Kullanıcı ayrı onay olmadan enforce açılmaz. 

## Claude Code uyarlaması (22 Aralık 2026)
PR #19 dalı `claude/haber-akisi-2026-11`'e ileri sarımla (fast-forward) alındı; Codex commit'leri korunuyor. Ek iyileştirmeler:
- **Test başına defter:** gölgede rezerv/harcama hem aylık `hibrit_butce/<YYYY-AA>` (2 USD) hem `hibrit_butce/test-<bitiş_ms>` (toplam 0,30 USD) defterine yazılır. 72 saat iki aya yayılsa da test toplamı 0,30 USD'yi aşamaz (Codex notundaki iki-ay açığı kapandı).
- **Rol kotası:** günlük 10 çağrı rollere paylaştırılır: akış 3, X 3, özet 3, bülten 1 (yoğun özet işi diğer rolleri aç bırakmasın). Ayar yalnız düşürür.
- **Kıyas kaydı:** `hibrit_log` artık ücretsiz metni (`free_value`) ve OpenAI önerisini (`shadow_value`) yan yana tutar.
- **Durum raporu:** `scripts/durum-raporu.js` (iş akışı `only_report=true`) "Hibrit editör" bölümü: mod, kalan süre, iki defter, günlük/rol çağrıları, iş sonuçları (accept/revise/reject/belirsiz/geçersiz), gölge gerekçeleri ve 3 örnek kıyas.
- Gizli anahtar yalnız `fetchRssFeeds` (akış, X, özet), `briefingTick`, `briefingTickLate` (bülten) fonksiyonlarına bağlı. Gölge modda yayın (X/Make/FCM/uygulama) metni değişmez.
- Testler: sunucu 378/378 (19 emülatör testi ayrıca 20/20), X/Make/yayın güvenliği 60/60, pilot 21/21, `index.js` yükleme denetimi geçti.
- Not: gizli anahtar `defineSecret` ile bağlandığından **anahtar Secret Manager'a eklenmeden yapılan tam deploy hata verir**; sıra: anahtar → deploy.
