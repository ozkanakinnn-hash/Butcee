package akinai.minikgurme.util

/**
 * Gizlilik politikası, kullanım koşulları ve açık kaynak lisansları (TR + EN).
 * YAYIN ÖNCESİ: [CONTACT_EMAIL] doldurulmalı ve aynı metin bir web adresinde yayımlanmalı (Play Console için).
 * Bu metinler genel bir taslaktır; hukuki görüş değildir.
 */
object LegalTexts {
    /** Kullanıcıların ulaşacağı iletişim adresi — yayından önce doldurun. */
    const val CONTACT_EMAIL = "ozkan.akinnn@gmail.com"
    const val UPDATED = "04.12.2026"

    private val contact get() = CONTACT_EMAIL.ifBlank { "[iletişim e-postası]" }
    private val contactEn get() = CONTACT_EMAIL.ifBlank { "[contact e-mail]" }

    /** Plus satılmayan platformda (iOS ilk sürüm) satın alma bölümleri gösterilmez (metinler Google Play'e atıf yapıyor). */
    private val purchaseSections = setOf("Purchases", "Satın almalar", "Minik Gurme Plus", "Ads", "Reklamlar")
    private val adSections = setOf("Ads", "Reklamlar")
    private fun List<Pair<String, String>>.forPlatform(): List<Pair<String, String>> = when {
        !akinai.minikgurme.billing.PlusManager.purchasesEnabled -> filter { it.first !in purchaseSections }
        akinai.minikgurme.platform.RewardedAds.available -> this
        // Ödüllü reklamı olmayan platform (iOS): Reklamlar bölümü ve reklamla yorum hakkı cümlesi gösterilmez
        else -> filter { it.first !in adSections }.map { (h, b) ->
            h to b.replace(" (3 more for each optional rewarded ad watched)", "")
                .replace(" (isteğe bağlı her ödüllü reklamla 3 yorum daha)", "")
        }
    }

    fun privacy(lang: String): List<Pair<String, String>> = privacyAll(lang).forPlatform()
    fun terms(lang: String): List<Pair<String, String>> = termsAll(lang).forPlatform()

    private fun privacyAll(lang: String): List<Pair<String, String>> = if (lang == "en") listOf(
        "Privacy Policy" to "Last updated: $UPDATED. This policy explains how the Minik Gurme app (“the app”) handles your information.",
        "Baby data stays on your phone" to "Everything you enter about your baby — name, age, sex, weight, height, meals, reactions, allergen trials and notes — is stored only on your device. It is never sent to our servers or to the Parent Community. The app has no analytics and no advertising.",
        "Parent Community" to "Anyone can read the community without an account; posts are public within the app. If you choose to join the optional Parent Community, an anonymous account is created with Google Firebase (no e-mail or phone number). We then process: your nickname, the posts and comments you write, your likes, reports you submit and the time of each post. This content is visible to other community members. It is stored on Google Firebase servers in the EU (Frankfurt, europe-west3) and processed by Google as our data processor. Purpose: providing the community and keeping it safe (moderation). Legal basis: your explicit consent when joining (KVKK art. 5, GDPR art. 6(1)(a)). Content stays until you delete it; you can delete a post or comment at any time, and Settings › Community › Delete my community account removes all your posts, comments and the account. Do not share health details that identify you or your baby.",
        "Health data" to "Weight, height, allergy and reaction records are health-related data. Because they never leave your device, they are not shared with us or any third party by the app. Whatever you write in the community yourself is visible to other members, so please avoid sharing sensitive personal information there.",
        "Backups and files" to "If Android's own backup is enabled on your phone, Google may include the app's data in your device backup under Google's privacy policy. When you use “Export data” or “Doctor report”, a file is created only where you choose and is shared only with whom you choose.",
        "Purchases" to "Minik Gurme Plus subscriptions are processed by Google Play. The app only receives whether a subscription is active; payment details are handled by Google under its own terms.",
        "Ads" to "The app shows an ad only when you choose “Watch ad” in the Parent Community to earn extra comments; there are no ads on other screens. These rewarded ads are served by Google AdMob, which may use your device's advertising ID and IP address to show and measure ads under Google's privacy policy. In the EEA and UK you are asked for consent first and can change it later in Settings › Ad privacy choices. Your baby data, meals and notes are never shared with the ad provider.",
        "Notifications" to "Reminders are scheduled locally on your device; no data is sent anywhere.",
        "Moderation and reports" to "Members can report content. Content reported by several members is hidden automatically and reviewed by our moderators, who may delete it. Reports (who reported, which content, the reason) are visible only to moderators.",
        "Children" to "The app is intended for parents and caregivers (18+), not for use by children.",
        "Your rights" to "You can delete all data on your device at any time from Settings (reset/clear) or by uninstalling the app, and your community data from Settings › Community. Uninstalling the app does not delete community posts; delete your community account first. Under the Turkish Personal Data Protection Law (KVKK) and GDPR you may request access, correction or deletion by contacting us.",
        "Contact" to contactEn,
    ) else listOf(
        "Gizlilik Politikası" to "Son güncelleme: $UPDATED. Bu politika, Minik Gurme uygulamasının (“uygulama”) bilgilerinizi nasıl işlediğini açıklar.",
        "Bebek verileri telefonunuzda kalır" to "Bebeğinizle ilgili girdiğiniz her şey — adı, yaşı, cinsiyeti, kilo ve boyu, öğünleri, tepkileri, alerjen denemeleri ve notlar — yalnızca cihazınızda saklanır. Sunucularımıza veya Ebeveyn Topluluğu'na hiçbir zaman gönderilmez. Uygulamada analiz ve reklam yoktur.",
        "Ebeveyn Topluluğu" to "Topluluğu okumak için hesap gerekmez; paylaşımlar uygulama içinde herkese açıktır. İsteğe bağlı Ebeveyn Topluluğu'na katılırsanız Google Firebase üzerinde anonim bir hesap oluşturulur (e-posta veya telefon istenmez). Bu durumda takma adınız, yazdığınız gönderi ve yorumlar, beğenileriniz, yaptığınız şikâyetler ve paylaşım zamanları işlenir. Bu içerikler diğer topluluk üyelerine görünür. Veriler AB'deki (Frankfurt, europe-west3) Google Firebase sunucularında saklanır; Google veri işleyen olarak hizmet verir. Amaç: topluluk hizmetinin sunulması ve güvenliğinin (moderasyon) sağlanması. Hukuki sebep: katılırken verdiğiniz açık rıza (KVKK m.5, GDPR m.6/1-a). İçerikler siz silene kadar saklanır; gönderi ve yorumlarınızı istediğiniz an silebilir, Ayarlar › Topluluk › Topluluk hesabımı sil ile tüm paylaşımlarınızı ve hesabınızı kaldırabilirsiniz. Sizi veya bebeğinizi tanımlayan sağlık bilgilerini paylaşmayın.",
        "Sağlık verileri" to "Kilo, boy, alerji ve tepki kayıtları sağlıkla ilgili (özel nitelikli) verilerdir. Cihazınızdan çıkmadıkları için uygulama tarafından bize veya üçüncü kişilere aktarılmazlar. Toplulukta kendi yazdıklarınız diğer üyelere görünür; lütfen orada hassas kişisel bilgi paylaşmayın.",
        "Yedekler ve dosyalar" to "Telefonunuzda Android yedeklemesi açıksa Google, uygulama verilerini kendi gizlilik politikası kapsamında cihaz yedeğinize ekleyebilir. “Verileri dışa aktar” veya “Doktor raporu” kullandığınızda dosya yalnızca sizin seçtiğiniz yere kaydedilir ve yalnızca sizin seçtiğiniz kişiyle paylaşılır.",
        "Satın almalar" to "Minik Gurme Plus abonelikleri Google Play tarafından işlenir. Uygulama yalnızca aboneliğin etkin olup olmadığını öğrenir; ödeme bilgileri Google tarafından kendi koşulları altında işlenir.",
        "Reklamlar" to "Uygulama yalnızca Ebeveyn Topluluğu'nda ek yorum hakkı için “Reklam izle”yi seçtiğinizde reklam gösterir; diğer ekranlarda reklam yoktur. Bu ödüllü reklamlar Google AdMob tarafından sunulur; AdMob reklamı göstermek ve ölçmek için cihazınızın reklam kimliğini ve IP adresini Google'ın gizlilik politikası kapsamında kullanabilir. AB ve Birleşik Krallık'ta önce onayınız istenir; onayınızı daha sonra Ayarlar › Reklam gizlilik tercihleri'nden değiştirebilirsiniz. Bebek verileriniz, öğünleriniz ve notlarınız reklam sağlayıcıyla asla paylaşılmaz.",
        "Bildirimler" to "Hatırlatıcılar cihazınızda yerel olarak kurulur; hiçbir veri gönderilmez.",
        "Moderasyon ve şikâyetler" to "Üyeler içerikleri şikâyet edebilir. Birden fazla üyenin şikâyet ettiği içerik otomatik olarak gizlenir ve moderatörlerimiz tarafından incelenerek silinebilir. Şikâyet kayıtlarını (kimin, hangi içeriği, hangi nedenle) yalnızca moderatörler görür.",
        "Çocuklar" to "Uygulama ebeveynler ve bakım verenler (18 yaş üstü) içindir; çocukların kullanımına yönelik değildir.",
        "Haklarınız" to "Cihazınızdaki tüm verileri dilediğiniz zaman Ayarlar'dan (sıfırla/temizle) veya uygulamayı kaldırarak, topluluk verilerinizi Ayarlar › Topluluk bölümünden silebilirsiniz. Uygulamayı kaldırmak topluluk paylaşımlarını silmez; önce topluluk hesabınızı silin. 6698 sayılı KVKK ve GDPR kapsamındaki erişim, düzeltme ve silme talepleriniz için bize ulaşabilirsiniz.",
        "İletişim" to contact,
    )

    private fun termsAll(lang: String): List<Pair<String, String>> = if (lang == "en") listOf(
        "Terms of Use" to "Last updated: $UPDATED. By using the app you accept these terms.",
        "Not medical advice" to "The app is for feeding tracking and general information on starting solid foods only. It is not medical advice and does not diagnose, treat or prevent any condition. Always consult your paediatrician; in an emergency (difficulty breathing, swelling of the face or throat) call emergency services immediately.",
        "Your responsibility" to "You are responsible for the accuracy of the data you enter and for decisions about your baby's feeding. Food textures, portions and allergen introduction must be adapted to your baby with your doctor.",
        "Minik Gurme Plus" to "Reading the Parent Community is free. Free members can write 3 comments a day (3 more for each optional rewarded ad watched) and 1 post a week; Plus members can comment without limits and open up to 3 posts a day. Plus is an auto-renewing subscription billed through Google Play. It renews at the end of each period unless cancelled at least 24 hours before. You can cancel anytime in Google Play › Subscriptions; access continues until the end of the paid period. Refunds follow Google Play's policies. Prices are shown in the app before purchase.",
        "Parent Community" to "Be respectful; insults, hate speech, advertising, links and sharing other people's personal data are not allowed. Community posts are the personal experiences of parents, not medical advice, and are not reviewed by doctors. You are responsible for what you post and grant us the right to display it in the app. We may hide or delete content and suspend access that breaks these rules. Report anything inappropriate with the ⋮ menu.",
        "Content" to "Recipes and guides are prepared from the general recommendations of public sources (WHO, ESPGHAN, the Turkish Ministry of Health, AAP; see Settings › Sources) and may be updated. They do not contain an individual assessment of your baby, and the app does not claim endorsement by any organisation. Allergen labels on recipes are derived automatically from ingredient names; always check the labels of the products you use.",
        "Liability" to "To the extent permitted by law, the developer is not liable for damages arising from the use of the app. These terms are governed by the laws of the Republic of Türkiye.",
        "Contact" to contactEn,
    ) else listOf(
        "Kullanım Koşulları" to "Son güncelleme: $UPDATED. Uygulamayı kullanarak bu koşulları kabul etmiş olursunuz.",
        "Tıbbi tavsiye değildir" to "Uygulama yalnızca beslenme takibi ve ek gıdaya geçiş hakkında genel bilgilendirme amaçlıdır. Tıbbi tavsiye değildir; hiçbir durumu teşhis, tedavi veya önleme amacı taşımaz. Her zaman çocuk doktorunuza danışın; acil durumda (nefes darlığı, yüzde veya boğazda şişlik) hemen 112'yi arayın.",
        "Sorumluluğunuz" to "Girdiğiniz verilerin doğruluğundan ve bebeğinizin beslenmesine ilişkin kararlardan siz sorumlusunuz. Kıvam, porsiyon ve alerjen tanıtımı doktorunuzla birlikte bebeğinize göre uyarlanmalıdır.",
        "Minik Gurme Plus" to "Ebeveyn Topluluğu'nu okumak ücretsizdir. Ücretsiz üyeler günde 3 yorum (isteğe bağlı her ödüllü reklamla 3 yorum daha) ve haftada 1 gönderi yazabilir; Plus üyeler sınırsız yorum yazabilir ve günde en fazla 3 gönderi açabilir. Plus, Google Play üzerinden faturalanan, otomatik yenilenen bir aboneliktir. Dönem bitiminden en az 24 saat önce iptal edilmezse yenilenir. Google Play › Abonelikler'den istediğiniz zaman iptal edebilirsiniz; erişim ödenen dönemin sonuna kadar sürer. İadeler Google Play politikalarına tabidir. Fiyatlar satın almadan önce uygulamada gösterilir.",
        "Ebeveyn Topluluğu" to "Saygılı olun; hakaret, nefret söylemi, reklam, bağlantı ve başkalarının kişisel verilerini paylaşmak yasaktır. Topluluk paylaşımları ebeveynlerin kişisel deneyimleridir; tıbbi tavsiye değildir ve doktorlar tarafından denetlenmez. Paylaştıklarınızdan siz sorumlusunuz ve bunların uygulamada gösterilmesine izin vermiş olursunuz. Kurallara aykırı içerikleri gizleyebilir, silebilir ve erişimi kısıtlayabiliriz. Uygunsuz içerikleri ⋮ menüsünden şikâyet edin.",
        "İçerik" to "Tarif ve rehberler kamuya açık kaynakların (DSÖ, ESPGHAN, T.C. Sağlık Bakanlığı, AAP; bkz. Ayarlar › Kaynaklar) genel önerilerinden yararlanılarak hazırlanmıştır ve güncellenebilir. Bebeğinize özel bir değerlendirme içermez; uygulama herhangi bir kuruluş tarafından onaylandığını iddia etmez. Tariflerdeki alerjen bilgisi malzeme adlarından otomatik çıkarılır; kullandığınız ürünlerin etiketini mutlaka kontrol edin.",
        "Sorumluluk" to "Yasaların izin verdiği ölçüde geliştirici, uygulamanın kullanımından doğan zararlardan sorumlu tutulamaz. Bu koşullar Türkiye Cumhuriyeti hukukuna tabidir.",
        "İletişim" to contact,
    )

    fun sources(lang: String): List<Pair<String, String>> = if (lang == "en") listOf(
        "Sources" to "Last updated: $UPDATED. Recipes, food guides, the allergen plan and growth charts in the app are based on the general recommendations of the sources below. These organisations have not reviewed or endorsed the app, and the content does not replace an individual assessment by your doctor.",
        "World Health Organization (WHO)" to "WHO Guideline for complementary feeding of infants and young children 6–23 months of age (2023). WHO Child Growth Standards (2006) — used for the growth charts. https://www.who.int/publications/i/item/9789240081864 · https://www.who.int/tools/child-growth-standards",
        "ESPGHAN" to "Fewtrell M, et al. Complementary Feeding: A Position Paper by the ESPGHAN Committee on Nutrition. J Pediatr Gastroenterol Nutr. 2017;64(1):119-132. https://doi.org/10.1097/MPG.0000000000001454",
        "Turkish Ministry of Health" to "Türkiye Nutrition Guide (TÜBER) 2022 — infant and young child nutrition sections. https://hsgm.saglik.gov.tr/media/attachments/2025/05/12/turkiye-beslenme-rehberi-2022.pdf",
        "American Academy of Pediatrics (AAP)" to "HealthyChildren.org guidance on starting solid foods, choking hazards and avoiding honey before age 1. Fleischer DM, et al. A Consensus Approach to the Primary Prevention of Food Allergy Through Nutrition. J Allergy Clin Immunol Pract. 2021;9(1):22-43. https://www.healthychildren.org/English/ages-stages/baby/feeding-nutrition/Pages/Starting-Solid-Foods.aspx · https://doi.org/10.1016/j.jaip.2020.11.002",
        "Allergen labels" to "Recipe allergen labels follow the major allergens listed in Annex II of EU Regulation 1169/2011 and are derived automatically from ingredient names. Always check the labels of the products you use. https://eur-lex.europa.eu/eli/reg/2011/1169/oj",
        "Important" to "Every baby is different. If your baby has an allergy history, severe eczema, a chronic illness, was born prematurely or has feeding or swallowing difficulties, consult your paediatrician before following any recipe or plan. In an emergency (difficulty breathing, swelling of the face or lips, persistent vomiting) call 112.",
    ) else listOf(
        "Kaynaklar" to "Son güncelleme: $UPDATED. Uygulamadaki tarifler, gıda rehberleri, alerjen planı ve büyüme grafikleri aşağıdaki kaynakların genel önerilerine dayanır. Bu kuruluşlar uygulamayı incelememiş veya onaylamamıştır; içerik doktorunuzun bireysel değerlendirmesinin yerini tutmaz.",
        "Dünya Sağlık Örgütü (DSÖ)" to "WHO Guideline for complementary feeding of infants and young children 6–23 months of age (2023). DSÖ Çocuk Büyüme Standartları (2006) — büyüme grafiklerinde kullanılır. https://www.who.int/publications/i/item/9789240081864 · https://www.who.int/tools/child-growth-standards",
        "ESPGHAN" to "Fewtrell M, ve ark. Complementary Feeding: A Position Paper by the ESPGHAN Committee on Nutrition. J Pediatr Gastroenterol Nutr. 2017;64(1):119-132. https://doi.org/10.1097/MPG.0000000000001454",
        "T.C. Sağlık Bakanlığı" to "Türkiye Beslenme Rehberi (TÜBER) 2022 — bebek ve çocuk beslenmesi bölümleri. https://hsgm.saglik.gov.tr/media/attachments/2025/05/12/turkiye-beslenme-rehberi-2022.pdf",
        "Amerikan Pediatri Akademisi (AAP)" to "HealthyChildren.org: ek gıdaya başlama, boğulma riski taşıyan gıdalar ve 1 yaşından önce bal verilmemesi önerileri. Fleischer DM, ve ark. A Consensus Approach to the Primary Prevention of Food Allergy Through Nutrition. J Allergy Clin Immunol Pract. 2021;9(1):22-43. https://www.healthychildren.org/English/ages-stages/baby/feeding-nutrition/Pages/Starting-Solid-Foods.aspx · https://doi.org/10.1016/j.jaip.2020.11.002",
        "Alerjen etiketleri" to "Tariflerdeki alerjen bilgisi, AB 1169/2011 sayılı Tüzük Ek II'deki başlıca alerjenler esas alınarak malzeme adlarından otomatik çıkarılır. Kullandığınız ürünlerin etiketini mutlaka kontrol edin. https://eur-lex.europa.eu/eli/reg/2011/1169/oj",
        "Önemli" to "Her bebek farklıdır. Bebeğinizin alerji öyküsü, şiddetli egzaması, kronik hastalığı, erken doğum öyküsü veya yutma/beslenme güçlüğü varsa herhangi bir tarif ya da planı uygulamadan önce çocuk doktorunuza danışın. Acil durumda (nefes darlığı, yüzde/dudaklarda şişlik, durmayan kusma) 112'yi arayın.",
    )

    fun licenses(lang: String): List<Pair<String, String>> = listOf(
        "Plus Jakarta Sans" to "Copyright 2020 The Plus Jakarta Sans Project Authors. SIL Open Font License 1.1 — https://openfontlicense.org",
        "Fluent Emoji (3D)" to "Copyright (c) Microsoft Corporation. MIT License — https://github.com/microsoft/fluentui-emoji",
        "AndroidX, Jetpack Compose, Room" to "Copyright The Android Open Source Project. Apache License 2.0 — https://www.apache.org/licenses/LICENSE-2.0",
        "Kotlin, kotlinx.coroutines" to "Copyright JetBrains s.r.o. and contributors. Apache License 2.0",
        "Firebase Android SDK" to "Copyright Google LLC. Apache License 2.0",
        "Google Play Billing Library" to (if (lang == "en") "Used under the Android Software Development Kit License Agreement." else "Android Yazılım Geliştirme Kiti Lisans Sözleşmesi kapsamında kullanılır."),
        (if (lang == "en") "WHO Child Growth Standards" else "WHO Çocuk Büyüme Standartları") to (if (lang == "en") "Median values (weight-for-age, length-for-age) © World Health Organization; used for reference only, no endorsement implied." else "Medyan değerler (yaşa göre kilo ve boy) © Dünya Sağlık Örgütü; yalnızca karşılaştırma amacıyla kullanılır, onay anlamı taşımaz."),
    )
}
