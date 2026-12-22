# Haber Akışı — OpenAI bülten editör pilotu / Claude Code devir notu

Tarih: 22 Aralık 2026, TSİ. Kullanıcı üç gerçek, yayımlanmayan bülten örneği ve en fazla 0,10 USD pilot harcamasını onayladı. Genel ücretli otomasyonu, canlı Firebase deploy'u, X/Telegram/FCM gönderimi veya üretim bülteninin değiştirilmesini onaylamadı.

## Depo ve çalışma sınırı
- Kaynak: `Butcee`, `news-aggregator/`; baz dal `claude/haber-1.0.5-gelistirme`. İzole dal `codex/haber-openai-bulten-pilot`. Claude'un çalışma dalına veya varsayılan dala merge/push yapılmadı.
- Bu dalda yalnız `news-aggregator/firebase/functions/pilot/openai-briefing/` altında pilot kod/testleri ve bu belge eklendi. `src/notify.js`, `src/briefing-job.js`, `src/gemini.js`, `firebase/functions/index.js`, mobil uygulama ve Firestore kuralları değişmedi.
- Canlı Firebase projesi `haber-68a3c` (Blaze). Yalnız herkese açık `briefings/{id}` REST GET okuması yapıldı. Firebase'e yazma/deploy yok.
- Mevcut çalışma: `notify.writeExtras` ve `briefing-job.ensureBriefing` var olan bültenleri korur; Gemini `summarizeBriefing` en çok 7 başlıktan kısa özet üretir. RSS/kümeleme, teyit puanı, yayın yasağı, FCM, Make/Buffer, Telegram ve canlı skor/depremin işleyişini değiştirme. `notify.writeExtras(...,{summarize})` bağımlılık enjeksiyonu mevcut; gelecekteki onaylı entegrasyon için doğru temas noktasıdır. Yarışan bülten tetikleyicilerinde API çağrısından önce slot başına atomik claim/idempotency gerekir.

## Uygulanan pilot
- `openai-briefing-pilot.mjs`: Firestore REST decode, sabit 3 kimlikli bülten, kaynak verisi sınırı, GPT-5.4 mini Responses JSON Schema, 1400 output token sınırı, kaynak ID/URL kontrolleri, kullanım maliyeti hesabı. Ham RSS talimat değil veridir. Tam metin teyidi yapılmadı; sonuçlar taslaktır.
- `index.ts` ve `plan.json`: Sociologer Supabase projesinde yalnız bu 3 denemeye açık geçici, JWT + mevcut scheduler secret ile korunan Edge işçisi. Anahtar mevcut sunucu secret'ından okundu, Firebase'e veya koda taşınmadı. Genel provider `enabled=false` korundu. Üç ayrı kayıt her biri 0,03 USD üst rezervasyon (toplam 0,09 USD) ile merkezi bütçe defteri `ai_provider_calls` içinde ayrıldı; yalnız bir defa claim; hata/timeout tekrar çağrı yapmaz. Mevcut makaleleri ya da yayın ayarlarını değiştirme yok.
- Geçici canlı `haber-briefing-pilot-preview` fonksiyonu üç deneme sonrasında sürüm 3'te 410 kapanış yanıtı ile devre dışı bırakıldı. Pilot rezervasyonları kapandı. Bu geçmiş kaynak/dosya ve sabit kimlikleri **TEKRAR DEPLOY ETME/ÇALIŞTIRMA**. Yeni ücretli deneme için açık kullanıcı izni ve benzersiz yeni plan gerekir.
- `editorial-quality.mjs`: V1 çıktısındaki sorunları yakalayan taslak kalite kuralı ve bir sonraki onaylı deneme için V2 sistem talimatı; üretim entegrasyonu değildir. Kalite lint'i tam metin doğrulaması yerine geçmez.
- Test: `cd news-aggregator/firebase/functions/pilot/openai-briefing && node --test *.test.mjs` — 9/9 başarılı. Mevcut Firebase test paketi ve emülatör bu istekte çalıştırılmadı, çünkü üretim dosyası değiştirilmedi.

## Gerçek 3 test sonucu
| Bülten | Girdi/çıktı token | 7/7 kaynak ID | Editör inceleme işareti | Maliyet USD | Sonuç |
|---|---|---|---|---:|---|
| 2026-12-22-am | 1457/804 | Evet | 5/7 | 0.004711 | Yapı geçti; özet fazla genel, bazı madde sonlarında dolgu var |
| 2026-12-21-pm | 1520/810 | Evet | 7/7 | 0.004785 | Okur özeti yerine süreç/teyit notu; kalite reddi |
| 2026-12-21-am | 1463/820 | Evet | 3/7 | 0.004788 | Okur özeti yerine süreç/teyit notu; kalite reddi |
Toplam gerçek kullanım üzerinden fiyat hesabı: 0.014284 USD; 0.10 sınırı aşılmadı. Merkezi defterde önceki 0.007434 dahil toplam 0.021718 USD. Bu API faturası değil token fiyat hesabı. Hiçbiri yayına alınmadı. Kalite açısından modelin iyi görünmesi veriye sadakat ve gerçek haber doğruluğunu garanti etmez; RSS özetlerine dayanıyor ve bazıları yarım kesilmiş. Mevcut Gemini bültenlerinin daha somut olduğu örnekler var. V1 otomatik canlıya geçiş onayı verilmedi.

## Sonraki öneri (ayrı kullanıcı onayı ile)
1. V2 prompt + kalite lint: süreç uyarıları sadece `needs_review` alanında, okur metninde yok; başlık ve kısa özet somut, kaynakta açık sayı korunur; dolgu satırları reddedilir. Kaynak metninde eksik/çelişkili iddia yayımlanmaz. RSS kısıtını gidermek için izinli birincil kaynağın ilgili pasajları doğrulanır; haber kaynağı içeriği kopyalanmaz.
2. V2'yi yeni, en fazla 3 örnek/ayrı izinli ücret sınırıyla karşılaştır; kalite geçmezse mevcut Gemini devam eder.
3. Sonrasında yalnız `bulten` özelliği için varsayılan kapalı ayrı feature flag, önce shadow (yalnız taslak) ve slot bazlı tek çağrı kilidi. `notify.writeExtras` ve `ensureBriefing` birlikte aynı idempotency anahtarını kullanmalı. Hata/kota/yanlış şema/kalite durumunda güvenli mevcut bülten (Gemini veya mevcut kurallar) üretimi ve mevcut FCM yayın davranışı korunmalı. API anahtarı mobilde/depo dosyasında bulunmaz; merkezi yetkisi dar, maliyeti atomik olarak karşılanan gateway kullanılır. 10 USD ortak aylık üst sınır; süreçte yeni ücretli servis yok.
4. RSS ortak keşif köprüsü ayrı aşama: `haber-68a3c` → salt okunur izinli haber verisi (ör. sınırlı `articles`/ `app_config/gundem` okuma); proje başına erişim izolasyonu, yalnız id, başlık, kısa özet, kaynak adı/URL, yayın zamanı, önem puanı ve olay kimliği; özel koleksiyonlar, kullanıcılar, tokenlar, servis hesabı ve bildirimler okunmaz. İstek/geri çekme/TTL/çakışma kotaları; iki marka ayrı editörlük, farklı X kanalı. Sosyoloji için aday verisi, doğrulanmış makale kaynağı değil. Bu köprü pilot kalite onayını bekliyor.
5. Claude Code: önce bu belgeyi ve pilot kaynaklarını oku. Kullanıcının mevcut dalını ve son commit'lerini kontrol et, cherry-pick/merge yapmadan önce pilot kapsamını koru. Mevcut bülten testlerini, emülatör ve dry-run ile tekrar çalıştır. Kullanıcının ayrı canlı yayın ve ücret onayı olmadan prod deploy/otomasyon açma.
