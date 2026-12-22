# Waffle Ustası — mağaza metinleri (1.1.0)

## Türkçe (tr-TR)
**Ad:** Waffle Ustası

**Kısa açıklama:** Waffle hazırla, müşterileri mutlu et, kendi dükkânını büyüt!

**Uzun açıklama:**

Sıcacık bir waffle dükkânının ustası sensin! Hamuru karıştır, makinede pişir, çikolata ve taze meyvelerle süsle, müşterinin sabrı bitmeden servis et.

DÜKKÂNINI BÜYÜT
Kazandığın altınla ikinci waffle makinesi, hızlı pişirme, meyve robotu ve yeni malzemeler aç. Menüne içecek, milkshake ve dondurma ekle.

SANA UYAN TEMPO
İlk gün oyun sana her adımı gösterir. Müşteri sayısı senin hızına göre ayarlanır: yeni başlayan rahat eder, hızlı oyuncu dolu bir tezgâh bulur.

HER GÜN YENİ BİR HEDEF
Günlük ve haftalık görevler, giriş ödülleri, başarımlar, festival günleri ve tur grupları.

KENDİ TARZIN
Duvarı, tezgâhı, ışıkları ve tabelayı değiştir. Atölyede kendi imza waffle'ını tasarla ve kartını paylaş.

ACELESİZ MOD
Rahat Mutfak'ta zaman baskısı olmadan tarif dene.

• Temel oyun internetsiz oynanır
• Reklamlar isteğe bağlıdır; sipariş sırasında reklam çıkmaz
• Hesap açmak gerekmez
• Türkçe, İngilizce, İspanyolca, Almanca, Portekizce, Fransızca ve Arapça

**Sürüm notu:**
```
<tr-TR>
İlk sürüm: waffle dükkânını aç, siparişleri yetiştir ve tezgâhını büyüt!
</tr-TR>
<en-US>
First release: open your waffle shop, serve your guests and grow your counter!
</en-US>
```

## English (en-US)
**Name:** Waffle Ustası: Waffle Master

**Short description:** Make waffles, delight your customers and grow your own shop!

**Full description:**

Run your own cozy waffle shop! Mix the batter, bake it, top it with chocolate and fresh fruit, and serve before your customer runs out of patience.

GROW YOUR SHOP
Spend your gold on a second waffle iron, faster cooking, a fruit machine and new ingredients. Add drinks, milkshakes and ice cream to your menu.

A PACE THAT SUITS YOU
Day one walks you through every step. The number of customers follows your speed: beginners get room to learn, fast players get a busy counter.

SOMETHING NEW EVERY DAY
Daily and weekly tasks, login rewards, achievements, festival days and tour groups.

YOUR STYLE
Change the wall, counter, lights and sign. Design a signature waffle in the studio and share its card.

NO RUSH
Try recipes without time pressure in Relaxed Kitchen.

• Core game works offline
• Ads are optional and never appear during an order
• No account needed
• Turkish, English, Spanish, German, Portuguese, French and Arabic

## Play Console yanıtları
| Bölüm | Yanıt |
|---|---|
| Uygulama türü / kategori | Oyun / Simülasyon, ücretsiz |
| Reklam içeriyor mu | Evet |
| Uygulama erişimi | Tüm işlevler özel erişim olmadan kullanılabilir |
| Hedef kitle | 13–15, 16–17, 18+ (13 yaş altını seçme) |
| İçerik derecelendirmesi | Oyun; şiddet, cinsellik, kumar, uyuşturucu, küfür: Hayır. Not: dükkânda çizgi film tarzı hırsızlık olayı var (şiddetsiz) |
| Kullanıcı etkileşimi / dijital satın alma | Hayır / Hayır |
| Reklam kimliği (AD_ID) | Evet; amaç: Reklamcılık veya pazarlama |
| Gizlilik politikası | https://ozkanakinnn-hash.github.io/Butcee/waffle-ustasi/gizlilik.html |

### Veri güvenliği formu (AdMob'lu sürüm)
Veri toplanıyor/paylaşılıyor: **Evet**. Aktarımda şifreli: **Evet**. Hesap oluşturma: **Yok**.

| Veri türü | Toplanır | Paylaşılır | Amaç |
|---|---|---|---|
| Yaklaşık konum | Evet | Evet | Reklam, analiz, dolandırıcılığı önleme |
| Uygulama etkileşimleri | Evet | Evet | Reklam, analiz, dolandırıcılığı önleme |
| Kilitlenme günlükleri ve tanılama | Evet | Evet | Reklam, analiz, dolandırıcılığı önleme |
| Cihaz veya diğer kimlikler | Evet | Evet | Reklam, analiz, dolandırıcılığı önleme |

Göndermeden önce Google'ın güncel AdMob veri açıklaması sayfasıyla karşılaştır.

## Yayın adımları
1. AdMob'da Android uygulaması ve **Ödüllü** reklam birimi aç; iki kimliği `data/ads.json` içine yaz.
2. AdMob → Gizlilik ve mesajlaşma: Avrupa izin mesajını yayınla.
3. `tools/yayin/derle.sh yayin <cikti.aab>` ile imzalı paketi üret (anahtar ortam değişkenlerinden okunur).
4. Play Console → Kapalı test. Yeni kişisel hesapta üretimden önce 12 testçi / 14 gün gerekir.
5. Her yeni yüklemede `export_presets.cfg` içindeki "Waffle Yayin" sürüm kodunu artır.

Görseller: `tools/yayin/magaza_gorselleri.gd` gerçek oyun ekranlarını üretir. İleri gün ekranları hazırlanmış oyun durumlarıdır; ödül, sıralama veya indirme iddiası ekleme.
