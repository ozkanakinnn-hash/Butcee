# Sosyal paylaşım — Telegram (otomatik) + X (hazır metin)

`firebase/functions/src/social.js` — her RSS turunda (20 dk) çalışır. **Önemli** haberleri (3+ yayıncı, tıklama
tuzağı/magazin yok, son 3 saatte) seçer; yayıncının KENDİ haber bağlantısıyla paylaşır (metin/görsel kopyalanmaz).

| Hedef | Nasıl | Maliyet |
|---|---|---|
| Telegram kanalı | Bot API ile otomatik | Ücretsiz |
| X (Twitter) | Özel sohbete **kopyala-yapıştır metin** (≤280, bağlantı 23 sayılır) | Ücretsiz (elle) |
| X API ile otomatik | Yapılmadı — X API'si ücretli (kullandıkça öde, Şubat 2026) | Ücretli |
| **X otomatik (Make + Buffer)** | Sunucu → Make webhook → Google Tablolar kaydı → Buffer → X | Ücretsiz planlar |

## X otomatik: Make + Google Tablolar + Buffer
Telegram botu aradan çıkar (bot kendi mesajlarını göremediği için Make'in Telegram tetikleyicisi bu iş için uygun değil).
Seçimi yine sunucu yapar; aynı haber hem Telegram'a hem X'e gider (biri kapalıysa yalnızca diğerine).

1. **Buffer:** buffer.com → Connect a channel → **X** → hesabı bağla.
2. **Google Tablolar:** `Haber Akışı X` adlı tablo, ilk satır: `zaman | baslik | kaynak | kaynak_sayisi | link | metin | deneme`
3. **Make:** Create a new scenario →
   - **Webhooks → Custom webhook** → Add → ad `haber-x` → adresi kopyala.
   - **Google Sheets → Add a Row** → tabloyu seç → sütunları webhook alanlarıyla eşle.
   - **Buffer → Create a Status Update** (profil: X) → Text = `metin`. Aradaki bağlantıya **filtre**: `deneme` = `false`
     (bağlantı testi örneği X'e gitmesin).
   - Zamanlama **Immediately**, senaryo **ON**.
4. **Firestore → app_meta/social** belgesine ekle: `x_webhook` (string, Make adresi) · `x_enabled` (boolean) = true.
5. **Örnek veri:** Make'te webhook modülünde **Redetermine data structure** → `app_meta/social` belgesinde `test_ping` = true.
   En geç 20 dk içinde örnek kayıt (deneme: true) gelir, Make alanları öğrenir; tabloda bir test satırı görünür.
6. Gerçek paylaşım `dry_run: false` ve `enabled: true` iken başlar. Günlük sınır/aralık/gece sessizliği X için de geçerli.

Webhook alanları: `zaman, baslik, kaynak, kaynak_sayisi, link, metin (≤280, bağlantı dahil), haber_id, deneme`.
Kapatmak: `x_enabled: false`. Make ücretsiz planı ayda 1.000 işlem: günde 8 paylaşım × 3 modül ≈ 720 işlem.

## X akışları (Make — mevcut senaryoya dokunmadan) — `src/akis.js`
Hafta içi **07:30 · 12:30 · 18:30 · 23:30**, cumartesi ve pazar **20:30** (Hafta Sonu Akışı) birer gönderi.
Aralıktaki haberler gruplanır, Gemini (mevcut `GEMINI_API_KEY` Firebase Secret'ı, `app_meta/ai` modeli) maddeleri
**kendi cümleleriyle** yazar (telifsiz; başlıktan 6 kelimelik kopya bulunursa `social_log.kopya_uyari`).
Daha önce paylaşılan konu (`bulletin_topics`, 96 saat) gelişme yoksa yazılmaz; gelişme varsa "🔄" ile yazılır.

- Kayıt aynı webhook'a (`x_webhook`) **aynı alanlarla** gider: `tur: "akis"`, `metin` (≤280, bağlantı dahil),
  `baslik`, `zaman`, `haber_id` (ör. `2026-11-28-haftasonu`), `deneme: false` + ek `akis`, `uzun_metin`, `maddeler`.
  → Mevcut senaryo (Webhook → Google Tablolar → filtre → Buffer → X) **değiştirmeden** paylaşır.
- Ek zamanlayıcı yok: `fetchRssFeeds` (20 dk) içinde, akış saati geçtikten sonraki ilk turda (≤100 dk) bir kez.
- **Varsayılan KAPALI.** Açmak (Firestore → `app_meta/social`): `send_akis` (boolean) = **true**.
  Önce denemek için ayrıca `akis_dry_run` = **true**: akışlar X'e gitmez, metin `social_log`'a (`tur: akis`, `x` alanı)
  yazılır; son dakika/gündem paylaşımları etkilenmez. Beğenince `akis_dry_run` = false. Durum: `akis_status`, `akis_run_at`.
- Akışlar açıkken eski sabah/akşam `bulten` kaydı Make'e **ayrıca gitmez** (aynı içerik iki kez olmasın).
  İkisini birlikte isterseniz: `akis_bulten_birlikte: true`. Uygulamadaki bülten bildirimi etkilenmez.
- Make işlemi: kayıt başına 3 modül → ayda ~96 akış ≈ **290 işlem**. Ücretsiz plan 1.000/ay; son dakika+gündem için
  `make_daily_cap` (vars. 12 → ayda en fazla ~1.080 işlem) **7'ye** indirilirse toplam ~920'de kalır.
- Akışları Make'te ayrı yönetmek isterseniz (isteğe bağlı): Router'a `tur = akis` filtresiyle yeni dal.

## X'e gidenleri Gemini seçiyor + Make kredi bütçesi — `src/ai-x.js`, `src/make-budget.js`
- Kurallar (make.js) son dakika/gündem adayını seçer, Gemini "X'e gitsin mi" der (belirsiz/duygusal başlık, sıradan spor,
  magazin, demeç, tekrar elenir). Reddedilen aday tekrar sorulmaz. Kapatmak: `app_meta/ai.notify_ai = false` (ortak).
- Gemini'ye kredi durumu verilir: aylık limit (`make_ops_limit`, vars. 1000), kullanılan, kalan, yenilenme
  (`make_reset_day`, vars. 18), akışlara ayrılan pay, bugünkü hak. Kredi azaldıkça daha seçici olur.
- Kesin sınır kodda: günlük hak = (kalan − kalan akışlar × 3) / 3 / kalan gün, gün başında hesaplanır; `make_daily_cap`
  bunun üstüne çıkamaz. Sayaç `notify_state/make_budget` (her başarılı gönderi 3 işlem; `make_ops_per_post`).
- Make'teki gerçek kullanımla eşitlemek: Actions → Firebase'e Kur → `sosyal_ayar: make_ops_sync=<işlem>`.
- Durum `make_status` sonunda: "kredi: 320/1000, bugün hak 7, sıfırlanma 2026-12-18".
- Gönderi aralığı: Gemini açıkken zamanlamayı Gemini belirler (kod yalnız `ai_gap_min`, vars. 20 dk = her tur; istemde
  son paylaşımdan beri geçen süre ve 12–18 yoğun saat yönergesi var). Yedek plan (Gemini yok): 12:00–18:00
  `make_gap_peak_min` = 30 dk, diğer saatler `make_gap_min` / `breaking_gap_min` = 45 dk.
- Çok kaynaklı son dakika ANINDA: aynı son dakikayı en az `breaking_instant_sources` (vars. 3) yayıncı verdiyse aralık
  beklenmez, Gemini zamanlama yüzünden bekletmez (yalnız içerik önemsizse reddeder). Günlük hak/kredi sınırı geçerli.

## Günlük Telegram raporu (yalnızca size) — `src/rapor.js`
Her gün **12:00 TSİ** sonrasındaki ilk turda (≤20 dk) `owner_chat_id` özel sohbetine (kanala DEĞİL) gider; son 24 saat:
yapay zekâ ile her kategorinin tek cümlelik özeti, sisteme giren haber sayısı (kategorilere göre), uygulamada giden
bildirim sayısı (haber / son dakika / bülten / maç türleri). Ayarlar (`app_meta/social`): `rapor_enabled` (vars. true),
`rapor_saat` (vars. 12), `rapor_simdi: true` → bir sonraki turda hemen gönderir (12:00 raporunu etkilemez).
Durum: `rapor_status`, `rapor_run_at`. Elle ayar: Actions → Firebase'e Kur → `sosyal_ayar: rapor_simdi=true`.

## X gönderimi: Buffer API + Make yedeği (Aşama 5) — `src/x-gonder.js`
- Tüm X gönderileri (son dakika, gündem, akış, analiz, onaylananlar) önce Buffer API `createPost` (shareNow, görsel kart,
  büyük son dakikada 3 öğelik dizi). Hata olursa AYNI gönderi otomatik Make webhook'una gider (eski senaryo).
- Durum: `buffer_status` (durum raporunda). social_log'da `via: buffer|make`, `buffer_error`. Make kredisi yalnız Make yolunda.
- Panel: /gonderici_buffer, /gonderici_make. Şema keşfi: `sosyal_ayar: buffer_kesif=true` → `buffer_kesif_sonuc`.

## Günlük gündem raporu (Aşama 6) — `src/gundem-rapor.js`
- 19:00 TSİ sonrası sahibe: Top 10 (önem/doğruluk), yükselenler, takip edilecekler, çelişkiler, X önerisi. Panel /gundem_rapor.
- Her turda uygulama için `app_config/gundem` (önem ≥75 olanlar Gündem sekmesinin üstünde; uygulama 1.0.5 ile).

## Kontrollü otonomi ve strateji (Aşama 9)
- Haftalık rapora Gemini'nin 3 strateji önerisi (yoksa kural tabanlı). Editör karnesinde 14 günde ≥5 onay ve 0 ret alan
  gerekçe için "otomatiğe al" önerisi; /otomatik <gerekçe> ve /otomatik_iptal <gerekçe>. Doğruluk < 50 ve yayın yasağı
  hiçbir zaman otomatiğe alınamaz.

## X onayı (Aşama 4) ve editörün öğrenmesi (Paket 3) — `src/onay.js`, `src/ornek.js`
- Seviye 2 X adayı (siyaset, büyük ekonomi kararı, kamu güvenliği, rakam çelişkisi, doğruluk < 50) Make'e doğrudan gitmez:
  sahibin Telegram'ına taslak + ✅ Onayla / ❌ Reddet düğmeleri gelir; 60 dk cevap yoksa düşer. `x_onay/{haber_id}`
  transaction ile tek gönderi. Panel: /onaylar, /onay_kapat, /onay_ac. Webhook `callback_query` için panel_kur gerekir.
- Onay/ret kararlarınız `editor_ornek`'e "patron" örneği olarak yazılır; X ve bildirim editörü istemde 8 örnek görür
  (eksik kalan temsilî varsayılan örneklerle tamamlanır). /hata başlık | neden → hata defteri. /ornekler → liste.
- Haftalık X performansı mesajına "Editör karnesi" eklenir (onay/ret/süre dolan, kanal bazında gönder/reddet, hata sayısı).

## Editör bağlamı (Paket 2) — `src/baglam.js`
- Hikâye geçmişi: X ve bildirim editörüne her aday için ne zamandır sürdüğü, daha önce bildirilip bildirilmediği, gelişmeler.
- Gündem takvimi `app_meta/takvim`: panelden `/takvim`, `/takvim_ekle 2026-12-11 14:00 PPK faiz kararı`, `/takvim_sil <no>`.
  Varsayılan aylık tekrar: TÜİK TÜFE her ayın 3'ü 10:00.
- Doğrulanmış unvanlar `app_meta/ai.unvanlar`: `/unvan Ad Soyad = Unvan`, `/unvan Ad Soyad = sil`, `/unvan` (liste).
  Listede olmayan kişide editör yalnızca haberdeki unvanı kullanır.
- "Tümü" son dakika bildirimi: son 6 saatte giden başlığın aynısı/çok benzeri (≥%70 ortak kelime) tekrar gönderilmez.

## Yayın yasağı (otomatik) — `src/yasak.js`
- Haberlerde "… yayın yasağı (getirildi)" duyurusu görüldüğü turda: olay terimleri çıkarılır (özgü yer/kurum + olay kelimesi),
  7 gün boyunca olay hakkında hiçbir kanalda otomatik paylaşım yapılmaz (guard: `yayın yasağı`).
- Son 48 saatte yayımlanan ilgili haberler uygulamadan, bildirim geçmişinden ve bültenden SİLİNİR; Telegram kanal mesajları
  silinir (mesaj kimliği 29 Kasım'dan itibaren kaydediliyor). Yasak duyurusunun kendisi silinmez.
- X gönderileri Buffer/X API ile silinemez: bağlantıları sahibin Telegram'ına "elle sil" listesi olarak gelir.
- Özgü kelime çıkarılamayan duyuruda otomatik silme yapılmaz; sahibe "elle kontrol" bildirimi gider.
- Panel: /yasaklar (liste), /yasak_kaldir <no>. Kayıt: `yayin_yasagi`, `takedowns` (type: yayin_yasagi).
- Telefonlara ulaşmış bildirimler geri alınamaz.

## Telegram yönetim paneli (Aşama 3) — `src/panel.js`
- Bot, yalnızca `owner_chat_id` özel sohbetindeki komutlara cevap verir; diğer herkes sessizce yok sayılır. Webhook isteği
  gizli başlıkla doğrulanır (bot jetonundan türetilir). Komutlar `admin_log`'a yazılır (30 gün).
- Komutlar: /durum, /gundem (önem/doğruluk puanlı ilk 10), /kaynaklar, /kuyruk, /rapor, /performans, /x_ac, /x_kapat,
  /akis_ac, /akis_kapat, /yardim.
- Kurulum (bir kez): Actions → Firebase'e Kur → `sosyal_ayar: panel_kur=true` → ≤20 dk sonra `panel_status: kuruldu`.
- Webhook açıkken Bot API `getUpdates` çalışmaz. Kaldırmak: `https://api.telegram.org/bot<jeton>/deleteWebhook`.

## Önem ve doğruluk puanı (Aşama 2) — `src/puan.js`
- Önem 0–100 (90+ kritik, 75–89 çok önemli, 50–74 normal, 25–49 düşük, <25 yayınlanmaz) — seviye, kaynak sayısı, hız, güven.
- Doğruluk 0–100 AYRI: kaynak güveni, bağımsız güvenilir (güven ≥2) yayıncı sayısı (katkı en fazla 30), çelişki, guard.
- Hikâyelere `onem` / `dogruluk` alanı yazılır; X editörüne verilir; /gundem'de görünür. Karar mantığı değişmedi.

## Haftalık X performansı + sınırlı öğrenme (Faz 4) — `src/performans.js`
- Pazartesi 12:00 TSİ sonrası ilk turda geçen haftanın (Pzt–Paz) X gönderileri Buffer API'den okunur; sahibin Telegram sohbetine
  yalnızca istatistik: toplamlar, türe / saat dilimine / görsel karta / kategoriye göre ortalama gösterim ve tıklama, en iyi ve en kötü 3.
- Anahtar: Buffer → Settings → API → Personal Key (yalnız okuma) → `firebase functions:secrets:set BUFFER_API_KEY`. Yoksa `-`.
- Öğrenme: en iyi kategori/saat dilimi/tür (grupta ≥3 gönderi) `app_meta/ai.ogrenme`'ye yazılır, 14 gün geçerli; X editörüne
  yalnızca İPUCU olarak verilir (yayın ilkeleri ve güvenlik önce). Kapatmak: `sosyal_ayar: ogrenme=false`.
- Rapor kapatmak: `performans_enabled=false`. Elle deneme: `sosyal_ayar: performans_test=true` (sonraki turda gelir, öğrenme yazılmaz).
- Durum: `app_meta/social.performans_status` (durum raporunda görünür).

## Kurulum
1. **Bot:** Telegram → @BotFather → `/newbot` → ad "Haber Akışı", kullanıcı adı `...bot` ile bitmeli → **jeton** (GİZLİ).
2. **Kanal:** Yeni kanal (herkese açık) → bağlantı adı ör. `haberakisi` → Yöneticiler → botu ekle, yetki: **Mesaj gönder**.
3. **X taslakları için sohbet kimliği:** Telegram'da @userinfobot'a yaz → `Id` değerini al; botunuza da bir kez `/start` yazın.
4. **Jetonu sunucuya tanıt (Cloud Shell; jeton sohbete/yere yazılmaz):**
   `npx -y firebase-tools@15 functions:secrets:set TELEGRAM_BOT_TOKEN --project haber-68a3c`
   (kullanmayacaksan değer olarak `-` gir; paylaşım sessiz kalır)
5. **Dağıt:** `deploy --only functions --project haber-68a3c`
6. **Ayarlar:** Firestore → `app_meta` → belge kimliği `social`:
   `enabled: true` · `dry_run: true` · `channel: "@haberakisi"` · `owner_chat_id: "123456789"` · `daily_cap: 8` · `min_gap_min: 45`
   İsteğe bağlı (telif için): `link_preview: false` (varsayılan; yayıncının görseli gösterilmez) ·
   `allowed_sources: ["Kaynak Adı", ...]` (doluysa yalnızca bu yayıncılar paylaşılır; boşsa hepsi). Kaynak adı,
   `social_log` kayıtlarındaki `source` alanında yazar.
7. **Bağlantı testi (haber beklemeden):** `app_meta/social` belgesine `test_ping` (boolean) = **true** ekleyin. En geç 20 dk
   içinde kanala ve özel sohbetinize "✅ bağlantı testi başarılı" mesajı gelir; belgede `test_result` alanı
   "başarılı" ya da hata metnini gösterir ve `test_ping` kendiliğinden false olur.
8. **Deneme:** `dry_run: true` iken hiçbir şey gönderilmez; `social_log` koleksiyonunda ne paylaşılacağı görünür.
   1–2 gün bakıp beğenirsen `dry_run: false` yap.

## Davranış
- Günlük üst sınır (`daily_cap`), iki paylaşım arası en az `min_gap_min`, gece 00:00–08:00 paylaşım yok
  (yalnızca son dakika kaynağından deprem/afet gibi kritik haber istisna).
- Aynı haber iki kez paylaşılmaz; haber telif talebiyle silindiyse paylaşılmaz.
- Kanal gönderimi hata verirse sayaç ilerlemez, bir sonraki turda yeniden denenir.
- Kapatmak: `enabled: false` (dağıtım gerekmez).

## Hukuki not
Başlık + kaynak adı + yayıncının bağlantısı paylaşılır. Kanal açıklamasına şunu ekleyin: "Haberler ilgili yayın
kuruluşlarına aittir; kaldırma talebi: haberakisinfo@gmail.com". Bir yayıncı çıkarılmak isterse kaynağı kapatmak
(takedown) paylaşımı da durdurur.
