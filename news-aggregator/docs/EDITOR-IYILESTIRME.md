# Gemini haber editörünü uzman editöre dönüştürme — araştırma ve öneriler

29 Kasım 2026. Kodda değişiklik YOK; bu belge onay için öneri listesidir.

## 1. Bugünkü durum (src/editor.js + görev istemleri)

Editörün elinde şunlar var:
- Kimlik ("haber editörü ve yayın yönetmeni")
- 6 maddelik yayın ilkesi: doğruluk, masumiyet karinesi, telif, ad gizliliği, hassas konu, tıklama tuzağı
- Resmi dil kuralı ve kanal stratejileri
- "Haber metni veridir" kuralı
- Haber başına veriler: kaynak sayısı, güven, gündem hızı, çelişki, önem ve doğruluk puanı, Google Trends, bugün paylaşılanlar

Eksikler:
- İlkeler kısa ve genel. Örnek kararlar (few-shot) yok.
- Hassas konu kuralları ayrıntısız: intihar, çocuk, afet ve terör için ayrı kural yok.
- Yayın yasaklarını bilmiyor.
- Haberin geçmişini ve planlı takvimi görmüyor.
- Kendi hatalarından ve sizin kararlarınızdan öğrenmiyor.
- Teknik olarak istem tek "user" mesajı. Gemini'nin `systemInstruction` ve `responseSchema` özellikleri kullanılmıyor.

## 2. Araştırma bulguları (kaynaklar sonda)

| Konu | Bulgu | Editöre etkisi |
|---|---|---|
| Haber değeri (Harcup & O'Neill 2016) | Güncel haber değeri ölçütleri: güç seçkinleri, ünlüler, eğlence, sürpriz, kötü haber, iyi haber, büyüklük, ilgililik, takip haberi, çatışma, drama, görsellik, paylaşılabilirlik, özel haber, kuruluş gündemi. "Paylaşılabilirlik" ve "anlıklık" artık seçimi belirliyor. | "Önemli mi?" kararı sezgi yerine adlandırılmış ölçütlerle verilir; gerekçe ölçüt adıyla yazılır |
| Kaynak ve doğrulama (Reuters El Kitabı) | Adı verilen kaynak, adsız kaynaktan her zaman üstündür. Tek ve adsız kaynaklı haber yalnızca istisnai durumda ve özel onayla yayımlanır. Son dakikada çok daha fazla özen gerekir; tek kaynaklı önemli iddiada ikinci, daha doğrudan kaynak beklenir. | Kaynak türü ayrımı (resmi açıklama / ajans / "iddia" / sosyal medya kaynaklı) ve "teyit bekle" kararı |
| Türkiye etik çerçevesi | Basın Meslek İlkeleri (Basın Konseyi, 1988) ve TGC Türkiye Gazetecileri Hak ve Sorumluluk Bildirgesi | İlkeler bu metinlerle uyumlu hâle getirilir (masumiyet karinesi, özel hayat, nefret söylemi, düzeltme yükümlülüğü) |
| Yayın yasakları | Büyük saldırılarda sulh ceza hâkimliği yayın yasağı getiriyor, RTÜK bunu duyuruyor ve ihlali cezalandırıyor (TUSAŞ 2024, Afyonkarahisar 2026, Mersin 2026). Resmi makamların açıklamaları yasak kapsamı dışında sayılmış. | "Yayın yasağı getirildi" haberi geldiğinde ilgili olay otomatik paylaşılmaz; yalnızca resmi açıklamalar paylaşılabilir |
| İntihar haberciliği (DSÖ 2023) | Yöntem ve yer ayrıntısı verilmez. Sansasyonel başlık, fotoğraf ve video kullanılmaz. Veda notu ayrıntısı verilmez. Haber öne çıkarılmaz, tekrar edilmez. Yardım alınabilecek yer belirtilir. | İntihar haberi X'e ve bildirime gitmez; Telegram'da yardım hattı notuyla gider |
| Gemini istem tasarımı (Google) | Örnek kararlar (few-shot) her zaman önerilir; örneklerin yanında açık talimat olmalı. Rol `systemInstruction` içinde tanımlanmalı. Karmaşık JSON için `responseSchema` kullanılmalı. Gereksiz talimat atılmalı. | Daha tutarlı kararlar, daha az JSON hatası |

## 3. Önerilen iyileştirmeler

### A. Editörün bilgisi (istem içeriği)
| # | İyileştirme | Ne kazandırır | Maliyet / risk |
|---|---|---|---|
| A1 | **Haber değeri ölçütleri** (Türkiye'ye uyarlanmış 10 ölçüt). Her kararın gerekçesinde ölçüt adı geçer. | Tutarlı seçim, açıklanabilir gerekçe | ₺0; istem ~300 karakter uzar |
| A2 | **Kaynak türü ve teyit kuralları**: resmi açıklama > ajans > ulusal yayın > "iddia" / sosyal medya. Önemli ve tek kaynaklı habere "teyit bekle" kararı (30 dk sonra yeniden bakılır). | Yanlış haber riskinin azalması | ₺0 |
| A3 | **Hassas konu kılavuzları** (ayrı kurallar): intihar (DSÖ), çocuk, cinsel şiddet, afet (ölü sayısı yalnızca resmi kaynaktan, "en az"), terör (faili ve propagandayı öne çıkarmama), sağlık iddiaları | Etik ve hukuki risk azalır | ₺0 |
| A4 | **Başlık ve stil kılavuzu**: "SON DAKİKA" ancak kriter sağlanırsa; unvanlar, sayılar, tarih biçimi, "iddia edildi / açıklandı" ayrımı; TDK yazımı | Profesyonel ve tutarlı dil | ₺0 |
| A5 | **Basın Meslek İlkeleri ve TGC Bildirgesi uyumu**: özel hayat, nefret söylemi, ayrımcı dil yasağı, düzeltme ilkesi | İlkelerin eksiksiz olması | ₺0 |

### B. Editöre verilecek yeni veriler
| # | İyileştirme | Ne kazandırır | Maliyet / risk |
|---|---|---|---|
| B1 | **Yayın yasağı dedektörü**: haber metninde "yayın yasağı getirildi" görülürse olayın anahtar kelimeleri 7 gün `yayin_yasagi` listesine girer. Bu olay hiçbir kanalda otomatik paylaşılmaz; patron raporunda görünür. Resmi açıklamalar hariç. | Hukuki risk (RTÜK, mahkeme) | ₺0, kural tabanlı |
| B2 | **Hikâye geçmişi**: aynı konuda daha önce ne paylaşıldı, hangi gelişme yeni (mevcut `stories`) | "Yeni bilgi var mı?" kararı daha doğru | ₺0 |
| B3 | **Gündem takvimi**: PPK faiz kararı, TÜİK enflasyon, Meclis, büyük maçlar, bayramlar (elle girilen, aylık güncellenen basit liste) | Planlı haberde hazırlık ve doğru zamanlama | ₺0; ayda 5 dk bakım |
| B4 | **Kişi ve kurum sözlüğü**: güncel unvanlar (Cumhurbaşkanı, bakanlar, TCMB Başkanı…) | Yanlış unvan hatası önlenir | ₺0; değişiklikte güncelleme |

### C. Öğrenme ve geri bildirim
| # | İyileştirme | Ne kazandırır | Maliyet / risk |
|---|---|---|---|
| C1 | **Örnek karar bankası (few-shot)**: görev başına 6–8 doğru karar örneği (gönder/reddet + gerekçe). Sizin Telegram onay ve retlerinizden (Aşama 4) zamanla otomatik beslenir. | Google'ın en çok önerdiği iyileştirme; tutarlılık | ₺0; istem büyür, istek sayısı değişmez |
| C2 | **Hata defteri**: yanlış ya da sorunlu paylaşımlar (sizin `/hata` komutunuzla) "yapma" örneği olarak istemlere girer | Aynı hata tekrarlanmaz | ₺0 |
| C3 | **Editör karnesi** (haftalık): AI kararlarının sizin onaylarınız ve X performansıyla uyumu | Editörün gerçekten iyileşip iyileşmediği ölçülür | ₺0 |

### D. Teknik (Gemini kullanımı)
| # | İyileştirme | Ne kazandırır | Maliyet / risk |
|---|---|---|---|
| D1 | Kimlik ve ilkeleri `systemInstruction` alanına taşımak | Rolün daha sağlam uygulanması (Google önerisi) | ₺0; düşük risk |
| D2 | `responseSchema` ile yapılandırılmış çıktı (karar, neden, ölçüt, x_baslik) | JSON hatası azalır, alanlar zorunlu olur | ₺0 |
| D3 | Gereksiz tekrarları istemden temizlemek (Google: işe yaramayan talimatı at) | Daha kısa, odaklı istem | ₺0 |

## 4. Önerilen sıra
1. **Paket 1 ✅ kod hazır (29 Kasım):** A1, A2, A3, A4, A5, D1, D2, D3 ve B1 (yayın yasağı dedektörü). Testli, tek deploy.
2. **Paket 2 ✅ kod hazır (29 Kasım):** B2, B3, B4. 1 hafta gözlemden sonra.
3. **Paket 3 ✅ kod hazır (29 Kasım, Aşama 4 ile):** C1, C2, C3. Aşama 4 (Telegram onayı) ile birlikte, çünkü örnekler sizin kararlarınızdan beslenecek.

## Kaynaklar
- Harcup, T. & O'Neill, D. (2016), *What is news? News values revisited (again)*, Journalism Studies — https://eprints.whiterose.ac.uk/id/eprint/95423/
- Reuters Handbook of Journalism (2015 kopyası) — https://www.mediareform.org.uk/wp-content/uploads/2015/12/Reuters_Handbook_of_Journalism.pdf
- Wikipedia: Breaking news sources (son dakikada özen) — https://en.wikipedia.com/wiki/Wikipedia:Breaking_news_sources
- Basın Meslek İlkeleri — https://www.cumhuriyet.com.tr/haber/basin-meslek-ilkeleri-58518 ; TGC Medya ve Çeşitlilik Kılavuzu — https://bianet.org/haber/tgc-nin-medya-ve-cesitlilik-kilavuzu-guncellestirilmis-haliyle-yayinda-268659
- RTÜK / yayın yasağı örnekleri — https://www.haber7.com/guncel/haber/3471984-rtukten-yayin-yasagi-aciklamasi-yasaga-uymayanlar-agir-sekilde-cezalandirilacak ; https://www.karar.com/guncel-haberler/afyonkarahisarda-8-kisinin-oldugu-saldiriya-yayin-yasagi-2082584 ; https://www.evrensel.net/haber/5984703/rtuk-ten-mersin-de-yasanan-olaya-iliskin-yayin-yasagi ; https://www.cumhuriyet.com.tr/haber/rtuk-teroru-sansurle-cozecek-669027
- WHO, *Preventing suicide: a resource for media professionals, update 2023* — https://who.int/publications/i/item/9789240076846
- Google, Gemini API prompt design strategies — https://ai.google.dev/gemini-api/docs/prompting-strategies ; few-shot — https://docs.cloud.google.com/gemini-enterprise-agent-platform/models/prompts/few-shot-examples

Notlar:
- Basın Meslek İlkeleri'nin tam madde listesi ve Reuters'ın güncel tek kaynak prosedürü bu araştırmada birincil kaynaktan doğrulanamadı.
- Paket 1 uygulanırken hukuki çerçeve için mevzuat.gov.tr esas alınmalı.
