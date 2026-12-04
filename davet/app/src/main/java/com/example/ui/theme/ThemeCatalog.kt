package com.example.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R

object ThemeFilterTags {
    const val ALL = "Tümü"
    const val POPULAR = "Popüler"
    const val NEW = "Yeni"
    const val PREMIUM = "Premium"
    const val MINIMAL = "Minimal"
    const val LUXURY = "Lüks"
    const val ROMANTIC = "Romantik"
    const val FUN = "Eğlenceli"
    const val MODERN = "Modern"
    const val TRADITIONAL = "Geleneksel"
    const val FLORAL = "Çiçekli"
    const val PHOTO = "Fotoğraflı"

    val chips = listOf(
        ALL,
        POPULAR,
        NEW,
        PREMIUM,
        MINIMAL,
        LUXURY,
        ROMANTIC,
        FUN,
        MODERN,
        TRADITIONAL,
        FLORAL,
        PHOTO
    )
}

enum class ThemeButtonStyle {
    PILL_GOLD,
    CLASSIC_OUTLINE,
    VIBRANT_POP,
    ROYAL_VELVET,
    NEON_GLOW,
    SOFT_PASTEL
}

enum class ThemeOverlayMode {
    DARK_SCRIM,
    FROSTED_LIGHT,
    VELVET_BORDEAUX,
    MIDNIGHT_NAVY,
    SOFT_CREAM_VEIL
}

data class InvitationThemePreset(
    val id: String,
    val name: String,
    val artConceptTitle: String,
    val subtitle: String,
    val eventCategories: List<String>,
    val tags: List<String>,
    val coverUriKey: String,
    @DrawableRes val coverDrawableRes: Int,
    val fallbackGradient: List<Color>,
    val surfaceBgColor: Color,
    val surfaceTextColor: Color,
    val accentHex: String,
    val defaultFontKey: String,
    val defaultPlacement: String,
    val buttonStyle: ThemeButtonStyle,
    val overlayMode: ThemeOverlayMode,
    val badgeEmoji: String
)

data class CategoryShowcaseSpec(
    val eventType: String,
    val conceptTitle: String,
    val tagline: String,
    val sampleCoupleOrTitle: String,
    val badgeEmoji: String,
    val coverUriKey: String,
    @DrawableRes val coverDrawableRes: Int,
    val accentHex: String,
    val presetId: String
)

object DavetimThemeCatalog {
    val categoryShowcaseSpecs: List<CategoryShowcaseSpec> = listOf(
        CategoryShowcaseSpec(
            eventType = "Düğün",
            conceptTitle = "Eternal Romance",
            tagline = "Gün batımı bahçe, beyaz güller ve şampanya altın çerçeve",
            sampleCoupleOrTitle = "Elif & Can • 18 Ağustos",
            badgeEmoji = "🤍",
            coverUriKey = "preset://garden",
            coverDrawableRes = R.drawable.img_cover_garden,
            accentHex = "#C4964C",
            presetId = "eternal_romance_garden"
        ),
        CategoryShowcaseSpec(
            eventType = "Nişan",
            conceptTitle = "The Promise",
            tagline = "Yüzük töreni, şampanya kadehleri ve altın varaklı masa düzeni",
            sampleCoupleOrTitle = "Sude & Emre • Nişan Daveti",
            badgeEmoji = "💍",
            coverUriKey = "preset://gold",
            coverDrawableRes = R.drawable.img_cover_gold,
            accentHex = "#C4964C",
            presetId = "the_promise_champagne"
        ),
        CategoryShowcaseSpec(
            eventType = "Söz",
            conceptTitle = "İnci & Gül",
            tagline = "Pudra çiçek aranjmanı ve editoryal fildişi tipografi",
            sampleCoupleOrTitle = "Defne & Kerem • Söz Merasimi",
            badgeEmoji = "🌸",
            coverUriKey = "preset://floral",
            coverDrawableRes = R.drawable.img_cover_floral,
            accentHex = "#B5716B",
            presetId = "eternal_floral_ivory"
        ),
        CategoryShowcaseSpec(
            eventType = "Kına gecesi",
            conceptTitle = "Ottoman Night",
            tagline = "Kadife bordo, geleneksel fener ışıkları ve altın detaylar",
            sampleCoupleOrTitle = "Melis'in Kına Gecesi",
            badgeEmoji = "🪔",
            coverUriKey = "preset://kina",
            coverDrawableRes = R.drawable.img_theme_kina,
            accentHex = "#E8C67D",
            presetId = "ottoman_night_kina"
        ),
        CategoryShowcaseSpec(
            eventType = "Nikâh",
            conceptTitle = "Minimal İnci",
            tagline = "Zarif beyaz çiçekler, ferah alan ve sade modern hatlar",
            sampleCoupleOrTitle = "Aslı & Burak • Nikâh Töreni",
            badgeEmoji = "🕊️",
            coverUriKey = "preset://floral",
            coverDrawableRes = R.drawable.img_cover_floral,
            accentHex = "#9C712E",
            presetId = "minimal_pearl_nikah"
        ),
        CategoryShowcaseSpec(
            eventType = "Doğum günü",
            conceptTitle = "Color Pop",
            tagline = "Renkli balonlar, mumlar, konfeti ve dinamik parti ışıkları",
            sampleCoupleOrTitle = "Selin'in 25. Yaş Partisi",
            badgeEmoji = "🎈",
            coverUriKey = "preset://birthday",
            coverDrawableRes = R.drawable.img_theme_birthday,
            accentHex = "#FF6B57",
            presetId = "color_pop_birthday"
        ),
        CategoryShowcaseSpec(
            eventType = "Çocuk doğum günü",
            conceptTitle = "Neşeli Kutlama",
            tagline = "Rengârenk pasta, balon kemeri ve eğlenceli çocuk konsepti",
            sampleCoupleOrTitle = "Ege 5 Yaşında!",
            badgeEmoji = "🎂",
            coverUriKey = "preset://birthday",
            coverDrawableRes = R.drawable.img_theme_birthday,
            accentHex = "#FF6B57",
            presetId = "color_pop_birthday"
        ),
        CategoryShowcaseSpec(
            eventType = "Baby shower",
            conceptTitle = "Little Wonder",
            tagline = "Pudra pembe, pastel mavi balonlar ve yumuşak ayıcık dekoru",
            sampleCoupleOrTitle = "Hoş Geldin Bebek",
            badgeEmoji = "🧸",
            coverUriKey = "preset://baby_shower",
            coverDrawableRes = R.drawable.img_theme_baby_shower,
            accentHex = "#6D9BC3",
            presetId = "little_wonder_pastel"
        ),
        CategoryShowcaseSpec(
            eventType = "Cinsiyet partisi",
            conceptTitle = "Pembe mi Mavi mi?",
            tagline = "Pastel bulut dekorları ve tatlı sürpriz kutlama tasarımı",
            sampleCoupleOrTitle = "Büyük Sürpriz Günü",
            badgeEmoji = "🎀",
            coverUriKey = "preset://baby_shower",
            coverDrawableRes = R.drawable.img_theme_baby_shower,
            accentHex = "#6D9BC3",
            presetId = "little_wonder_pastel"
        ),
        CategoryShowcaseSpec(
            eventType = "Mezuniyet",
            conceptTitle = "New Chapter",
            tagline = "Kep, diploma ve gece mavisi ile altın başarı stili",
            sampleCoupleOrTitle = "2026 Mezuniyet Balosu",
            badgeEmoji = "🎓",
            coverUriKey = "preset://graduation",
            coverDrawableRes = R.drawable.img_theme_graduation,
            accentHex = "#E5B95C",
            presetId = "new_chapter_graduation"
        ),
        CategoryShowcaseSpec(
            eventType = "Bekârlığa veda",
            conceptTitle = "Party Mode",
            tagline = "Disko topları, fuşya neon ışıklar ve cesur parti havası",
            sampleCoupleOrTitle = "Bride Squad Night",
            badgeEmoji = "🪩",
            coverUriKey = "preset://bachelorette",
            coverDrawableRes = R.drawable.img_theme_bachelorette,
            accentHex = "#EC4096",
            presetId = "party_mode_bachelorette"
        ),
        CategoryShowcaseSpec(
            eventType = "Yıl dönümü",
            conceptTitle = "Golden Moments",
            tagline = "Mum ışığı, romantik akşam yemeği ve sıcak bronz tonlar",
            sampleCoupleOrTitle = "5. Yıl Kutlama Yemeği",
            badgeEmoji = "🕯️",
            coverUriKey = "preset://gold",
            coverDrawableRes = R.drawable.img_cover_gold,
            accentHex = "#D9B166",
            presetId = "golden_moments_anniversary"
        ),
        CategoryShowcaseSpec(
            eventType = "Evlilik teklifi",
            conceptTitle = "Say Yes",
            tagline = "Gün batımında deniz terası, mum ışığı ve gül yaprakları",
            sampleCoupleOrTitle = "Sonsuzluğa İlk Adım",
            badgeEmoji = "💖",
            coverUriKey = "preset://proposal",
            coverDrawableRes = R.drawable.img_theme_proposal,
            accentHex = "#C4964C",
            presetId = "say_yes_proposal"
        ),
        CategoryShowcaseSpec(
            eventType = "Kurumsal etkinlik",
            conceptTitle = "Modern Business",
            tagline = "Modern mimari, lacivert-gümüş atmosfer ve prestijli gala düzeni",
            sampleCoupleOrTitle = "Yıllık Vizyon & Gala Zirvesi",
            badgeEmoji = "🏢",
            coverUriKey = "preset://corporate",
            coverDrawableRes = R.drawable.img_theme_corporate,
            accentHex = "#3E6B9C",
            presetId = "modern_business_corporate"
        ),
        CategoryShowcaseSpec(
            eventType = "Açılış",
            conceptTitle = "Grand Opening",
            tagline = "Kurdele kesimi, şampanya resepsiyonu ve kurumsal davet çizgisi",
            sampleCoupleOrTitle = "Yeni Şube Açılış Daveti",
            badgeEmoji = "🥂",
            coverUriKey = "preset://corporate",
            coverDrawableRes = R.drawable.img_theme_corporate,
            accentHex = "#9C712E",
            presetId = "modern_business_corporate"
        ),
        CategoryShowcaseSpec(
            eventType = "Diğer özel etkinlikler",
            conceptTitle = "İmza Koleksiyon",
            tagline = "Özel kutlama ve seçkin davetler için zarif altın tasarım",
            sampleCoupleOrTitle = "Özel Davet & Kutlama",
            badgeEmoji = "✨",
            coverUriKey = "preset://gold",
            coverDrawableRes = R.drawable.img_cover_gold,
            accentHex = "#C4964C",
            presetId = "golden_moments_anniversary"
        )
    )

    val allPresets: List<InvitationThemePreset> = listOf(
        // A. DÜĞÜN & NİKÂH – ETERNAL ROMANCE
        InvitationThemePreset(
            id = "eternal_romance_garden",
            name = "Eternal Romance",
            artConceptTitle = "Düğün • Gün Batımı Bahçe",
            subtitle = "Şampanya, fildişi ve beyaz güllerle romantik kır & bahçe daveti",
            eventCategories = listOf("Düğün", "Nikâh", "Evlilik teklifi", "Diğer özel etkinlikler"),
            tags = listOf(ThemeFilterTags.POPULAR, ThemeFilterTags.ROMANTIC, ThemeFilterTags.FLORAL, ThemeFilterTags.PHOTO, ThemeFilterTags.PREMIUM),
            coverUriKey = "preset://garden",
            coverDrawableRes = R.drawable.img_cover_garden,
            fallbackGradient = listOf(Color(0xFF4F3E31), Color(0xFFC4964C)),
            surfaceBgColor = Color(0xFFFFFDF9),
            surfaceTextColor = Color(0xFF2E2019),
            accentHex = "#C4964C",
            defaultFontKey = "romantic",
            defaultPlacement = "bottom",
            buttonStyle = ThemeButtonStyle.PILL_GOLD,
            overlayMode = ThemeOverlayMode.DARK_SCRIM,
            badgeEmoji = "🤍"
        ),
        InvitationThemePreset(
            id = "eternal_floral_ivory",
            name = "İnci & Gül Bahçesi",
            artConceptTitle = "Düğün • Çiçekli Nikâh",
            subtitle = "Fildişi çiçek aranjmanları ve zamansız editoryal serif başlıklar",
            eventCategories = listOf("Düğün", "Nikâh", "Nişan", "Söz"),
            tags = listOf(ThemeFilterTags.POPULAR, ThemeFilterTags.FLORAL, ThemeFilterTags.ROMANTIC, ThemeFilterTags.MINIMAL, ThemeFilterTags.PHOTO),
            coverUriKey = "preset://floral",
            coverDrawableRes = R.drawable.img_cover_floral,
            fallbackGradient = listOf(Color(0xFF7B5B53), Color(0xFFD6A89E)),
            surfaceBgColor = Color(0xFFFCF7F4),
            surfaceTextColor = Color(0xFF33211D),
            accentHex = "#B5716B",
            defaultFontKey = "editorial",
            defaultPlacement = "center",
            buttonStyle = ThemeButtonStyle.CLASSIC_OUTLINE,
            overlayMode = ThemeOverlayMode.SOFT_CREAM_VEIL,
            badgeEmoji = "🌸"
        ),
        // F. SÖZ VE NİŞAN – THE PROMISE
        InvitationThemePreset(
            id = "the_promise_champagne",
            name = "The Promise",
            artConceptTitle = "Söz & Nişan • Şampanya İnci",
            subtitle = "Yüzük, zarif masa dekoru ve gül kurusu & şampanya zarafeti",
            eventCategories = listOf("Nişan", "Söz", "Evlilik teklifi", "Nikâh"),
            tags = listOf(ThemeFilterTags.POPULAR, ThemeFilterTags.NEW, ThemeFilterTags.ROMANTIC, ThemeFilterTags.PREMIUM, ThemeFilterTags.PHOTO),
            coverUriKey = "preset://gold",
            coverDrawableRes = R.drawable.img_cover_gold,
            fallbackGradient = listOf(Color(0xFF5D432C), Color(0xFFC99D5A)),
            surfaceBgColor = Color(0xFFFAF4EC),
            surfaceTextColor = Color(0xFF302218),
            accentHex = "#C4964C",
            defaultFontKey = "romantic",
            defaultPlacement = "bottom",
            buttonStyle = ThemeButtonStyle.PILL_GOLD,
            overlayMode = ThemeOverlayMode.DARK_SCRIM,
            badgeEmoji = "💍"
        ),
        InvitationThemePreset(
            id = "minimal_pearl_nikah",
            name = "Minimal İnci Nikâh",
            artConceptTitle = "Nikâh • Modern Minimal",
            subtitle = "Yalın tipografi, nefes alan beyaz yüzey ve şampanya dokunuşları",
            eventCategories = listOf("Nikâh", "Düğün", "Söz", "Nişan", "Diğer özel etkinlikler"),
            tags = listOf(ThemeFilterTags.MINIMAL, ThemeFilterTags.MODERN, ThemeFilterTags.PHOTO),
            coverUriKey = "preset://floral",
            coverDrawableRes = R.drawable.img_cover_floral,
            fallbackGradient = listOf(Color(0xFF4A423D), Color(0xFF9C8675)),
            surfaceBgColor = Color(0xFFFFFFFF),
            surfaceTextColor = Color(0xFF231D1A),
            accentHex = "#9C712E",
            defaultFontKey = "modern",
            defaultPlacement = "center",
            buttonStyle = ThemeButtonStyle.CLASSIC_OUTLINE,
            overlayMode = ThemeOverlayMode.FROSTED_LIGHT,
            badgeEmoji = "🕊️"
        ),
        // C. KINA – OTTOMAN NIGHT
        InvitationThemePreset(
            id = "ottoman_night_kina",
            name = "Ottoman Night",
            artConceptTitle = "Kına • Kadife Bordo & Altın",
            subtitle = "Geleneksel fenerler, kına tepsisi ve altın varaklı kadife atmosfer",
            eventCategories = listOf("Kına gecesi", "Söz", "Nişan"),
            tags = listOf(ThemeFilterTags.POPULAR, ThemeFilterTags.TRADITIONAL, ThemeFilterTags.LUXURY, ThemeFilterTags.PREMIUM, ThemeFilterTags.PHOTO),
            coverUriKey = "preset://kina",
            coverDrawableRes = R.drawable.img_theme_kina,
            fallbackGradient = listOf(Color(0xFF3D0A16), Color(0xFF8C1D35)),
            surfaceBgColor = Color(0xFF3A0B17),
            surfaceTextColor = Color(0xFFFAEBD6),
            accentHex = "#E8C67D",
            defaultFontKey = "royal",
            defaultPlacement = "bottom",
            buttonStyle = ThemeButtonStyle.ROYAL_VELVET,
            overlayMode = ThemeOverlayMode.VELVET_BORDEAUX,
            badgeEmoji = "🪔"
        ),
        // B. DOĞUM GÜNÜ & ÇOCUK DOĞUM GÜNÜ – COLOR POP
        InvitationThemePreset(
            id = "color_pop_birthday",
            name = "Color Pop",
            artConceptTitle = "Doğum Günü • Renkli Kutlama",
            subtitle = "Renkli balonlar, pasta ışıkları, konfeti ve genç enerjik tipografi",
            eventCategories = listOf("Doğum günü", "Çocuk doğum günü", "Diğer özel etkinlikler"),
            tags = listOf(ThemeFilterTags.POPULAR, ThemeFilterTags.NEW, ThemeFilterTags.FUN, ThemeFilterTags.MODERN, ThemeFilterTags.PHOTO),
            coverUriKey = "preset://birthday",
            coverDrawableRes = R.drawable.img_theme_birthday,
            fallbackGradient = listOf(Color(0xFF8E24AA), Color(0xFFFF6B57)),
            surfaceBgColor = Color(0xFFFFF8F5),
            surfaceTextColor = Color(0xFF2B1B36),
            accentHex = "#FF6B57",
            defaultFontKey = "playful",
            defaultPlacement = "top",
            buttonStyle = ThemeButtonStyle.VIBRANT_POP,
            overlayMode = ThemeOverlayMode.DARK_SCRIM,
            badgeEmoji = "🎈"
        ),
        // E. BABY SHOWER & CİNSİYET PARTİSİ – LITTLE WONDER
        InvitationThemePreset(
            id = "little_wonder_pastel",
            name = "Little Wonder",
            artConceptTitle = "Baby Shower • Pastel Düş",
            subtitle = "Pudra pembe, pastel mavi balonlar, ayıcık detayları ve yumuşak krem",
            eventCategories = listOf("Baby shower", "Cinsiyet partisi", "Çocuk doğum günü"),
            tags = listOf(ThemeFilterTags.POPULAR, ThemeFilterTags.NEW, ThemeFilterTags.FUN, ThemeFilterTags.MINIMAL, ThemeFilterTags.PHOTO),
            coverUriKey = "preset://baby_shower",
            coverDrawableRes = R.drawable.img_theme_baby_shower,
            fallbackGradient = listOf(Color(0xFF79AED9), Color(0xFFF2B6C1)),
            surfaceBgColor = Color(0xFFFAF8FB),
            surfaceTextColor = Color(0xFF283445),
            accentHex = "#6D9BC3",
            defaultFontKey = "playful",
            defaultPlacement = "top",
            buttonStyle = ThemeButtonStyle.SOFT_PASTEL,
            overlayMode = ThemeOverlayMode.FROSTED_LIGHT,
            badgeEmoji = "🧸"
        ),
        // D. MEZUNİYET – NEW CHAPTER
        InvitationThemePreset(
            id = "new_chapter_graduation",
            name = "New Chapter",
            artConceptTitle = "Mezuniyet • Gece Mavisi & Altın",
            subtitle = "Kep, diploma ve gece mavisi & altınla güçlü yeni başlangıç stili",
            eventCategories = listOf("Mezuniyet", "Diğer özel etkinlikler"),
            tags = listOf(ThemeFilterTags.NEW, ThemeFilterTags.MODERN, ThemeFilterTags.LUXURY, ThemeFilterTags.PREMIUM, ThemeFilterTags.PHOTO),
            coverUriKey = "preset://graduation",
            coverDrawableRes = R.drawable.img_theme_graduation,
            fallbackGradient = listOf(Color(0xFF0E1A30), Color(0xFF294375)),
            surfaceBgColor = Color(0xFF14213D),
            surfaceTextColor = Color(0xFFF7EFE2),
            accentHex = "#E5B95C",
            defaultFontKey = "modern",
            defaultPlacement = "bottom",
            buttonStyle = ThemeButtonStyle.PILL_GOLD,
            overlayMode = ThemeOverlayMode.MIDNIGHT_NAVY,
            badgeEmoji = "🎓"
        ),
        // G. BEKÂRLIĞA VEDA – PARTY MODE
        InvitationThemePreset(
            id = "party_mode_bachelorette",
            name = "Party Mode",
            artConceptTitle = "Bekârlığa Veda • Disko & Neon",
            subtitle = "Disko topu, fuşya ışıklar ve metalik gümüş dokularla cesur parti havası",
            eventCategories = listOf("Bekârlığa veda", "Doğum günü"),
            tags = listOf(ThemeFilterTags.POPULAR, ThemeFilterTags.NEW, ThemeFilterTags.FUN, ThemeFilterTags.MODERN, ThemeFilterTags.PHOTO),
            coverUriKey = "preset://bachelorette",
            coverDrawableRes = R.drawable.img_theme_bachelorette,
            fallbackGradient = listOf(Color(0xFF220A29), Color(0xFFD82B7A)),
            surfaceBgColor = Color(0xFF1E0E24),
            surfaceTextColor = Color(0xFFFDF2FA),
            accentHex = "#EC4096",
            defaultFontKey = "modern",
            defaultPlacement = "bottom",
            buttonStyle = ThemeButtonStyle.NEON_GLOW,
            overlayMode = ThemeOverlayMode.DARK_SCRIM,
            badgeEmoji = "🪩"
        ),
        // H. YIL DÖNÜMÜ – GOLDEN MOMENTS
        InvitationThemePreset(
            id = "golden_moments_anniversary",
            name = "Golden Moments",
            artConceptTitle = "Yıl Dönümü • Mum Işığı & Bronz",
            subtitle = "Sıcak mum ışığı, bronz ve şampanya tonlarıyla sofistike akşam yemeği",
            eventCategories = listOf("Yıl dönümü", "Evlilik teklifi", "Düğün", "Diğer özel etkinlikler"),
            tags = listOf(ThemeFilterTags.LUXURY, ThemeFilterTags.PREMIUM, ThemeFilterTags.ROMANTIC, ThemeFilterTags.MINIMAL, ThemeFilterTags.PHOTO),
            coverUriKey = "preset://gold",
            coverDrawableRes = R.drawable.img_cover_gold,
            fallbackGradient = listOf(Color(0xFF3E271A), Color(0xFFA67843)),
            surfaceBgColor = Color(0xFF2B1D15),
            surfaceTextColor = Color(0xFFF7EBD9),
            accentHex = "#D9B166",
            defaultFontKey = "editorial",
            defaultPlacement = "bottom",
            buttonStyle = ThemeButtonStyle.PILL_GOLD,
            overlayMode = ThemeOverlayMode.DARK_SCRIM,
            badgeEmoji = "🕯️"
        ),
        // I. EVLİLİK TEKLİFİ – SAY YES
        InvitationThemePreset(
            id = "say_yes_proposal",
            name = "Say Yes",
            artConceptTitle = "Evlilik Teklifi • Gün Batımı & Mum",
            subtitle = "Romantik teras, gül yaprakları, mum ışığı ve koyu bordo & şampanya zarafeti",
            eventCategories = listOf("Evlilik teklifi", "Yıl dönümü", "Nişan"),
            tags = listOf(ThemeFilterTags.POPULAR, ThemeFilterTags.NEW, ThemeFilterTags.ROMANTIC, ThemeFilterTags.LUXURY, ThemeFilterTags.PHOTO),
            coverUriKey = "preset://proposal",
            coverDrawableRes = R.drawable.img_theme_proposal,
            fallbackGradient = listOf(Color(0xFF42101B), Color(0xFFC4964C)),
            surfaceBgColor = Color(0xFF330C15),
            surfaceTextColor = Color(0xFFFDF4E8),
            accentHex = "#E8C67D",
            defaultFontKey = "romantic",
            defaultPlacement = "bottom",
            buttonStyle = ThemeButtonStyle.PILL_GOLD,
            overlayMode = ThemeOverlayMode.VELVET_BORDEAUX,
            badgeEmoji = "💖"
        ),
        // J. KURUMSAL ETKİNLİK & AÇILIŞ – MODERN BUSINESS
        InvitationThemePreset(
            id = "modern_business_corporate",
            name = "Modern Business",
            artConceptTitle = "Kurumsal & Açılış • Modern Mimari",
            subtitle = "Lacivert, antrasit ve fırçalanmış gümüş dokulu net kurumsal tipografi",
            eventCategories = listOf("Kurumsal etkinlik", "Açılış", "Diğer özel etkinlikler"),
            tags = listOf(ThemeFilterTags.NEW, ThemeFilterTags.MODERN, ThemeFilterTags.MINIMAL, ThemeFilterTags.PREMIUM, ThemeFilterTags.PHOTO),
            coverUriKey = "preset://corporate",
            coverDrawableRes = R.drawable.img_theme_corporate,
            fallbackGradient = listOf(Color(0xFF0E1826), Color(0xFF2D4363)),
            surfaceBgColor = Color(0xFF101928),
            surfaceTextColor = Color(0xFFF3F6FA),
            accentHex = "#6D9BC3",
            defaultFontKey = "modern",
            defaultPlacement = "bottom",
            buttonStyle = ThemeButtonStyle.CLASSIC_OUTLINE,
            overlayMode = ThemeOverlayMode.MIDNIGHT_NAVY,
            badgeEmoji = "🏢"
        )
    )

    val allCoverPhotos: List<Pair<String, Pair<String, Int>>> = listOf(
        "preset://garden" to ("Bahçe & Nikâh" to R.drawable.img_cover_garden),
        "preset://floral" to ("Çiçekli Aranjman" to R.drawable.img_cover_floral),
        "preset://gold" to ("Altın Işıltı" to R.drawable.img_cover_gold),
        "preset://kina" to ("Kına Gecesi" to R.drawable.img_theme_kina),
        "preset://birthday" to ("Renkli Kutlama" to R.drawable.img_theme_birthday),
        "preset://baby_shower" to ("Baby Shower" to R.drawable.img_theme_baby_shower),
        "preset://graduation" to ("Mezuniyet" to R.drawable.img_theme_graduation),
        "preset://bachelorette" to ("Parti & Disko" to R.drawable.img_theme_bachelorette),
        "preset://proposal" to ("Evlilik Teklifi" to R.drawable.img_theme_proposal),
        "preset://corporate" to ("Kurumsal & Açılış" to R.drawable.img_theme_corporate)
    )

    fun presetsForCategory(eventType: String): List<InvitationThemePreset> {
        val exact = allPresets.filter { preset ->
            preset.eventCategories.any { it.equals(eventType, ignoreCase = true) }
        }
        return if (exact.isNotEmpty()) exact else allPresets
    }

    fun filterPresets(eventType: String?, selectedTag: String): List<InvitationThemePreset> {
        val base = if (eventType.isNullOrBlank() || eventType == "Tümü") {
            allPresets
        } else {
            val matching = presetsForCategory(eventType)
            val remaining = allPresets.filterNot { it in matching }
            matching + remaining
        }
        return if (selectedTag == ThemeFilterTags.ALL) {
            base
        } else {
            base.filter { selectedTag in it.tags }
        }
    }

    fun defaultPresetForCategory(eventType: String): InvitationThemePreset {
        return when (eventType.lowercase()) {
            "düğün" -> allPresets.first { it.id == "eternal_romance_garden" }
            "nikâh" -> allPresets.first { it.id == "eternal_floral_ivory" }
            "nişan", "söz" -> allPresets.first { it.id == "the_promise_champagne" }
            "kına gecesi" -> allPresets.first { it.id == "ottoman_night_kina" }
            "doğum günü", "çocuk doğum günü" -> allPresets.first { it.id == "color_pop_birthday" }
            "baby shower", "cinsiyet partisi" -> allPresets.first { it.id == "little_wonder_pastel" }
            "mezuniyet" -> allPresets.first { it.id == "new_chapter_graduation" }
            "bekârlığa veda" -> allPresets.first { it.id == "party_mode_bachelorette" }
            "yıl dönümü" -> allPresets.first { it.id == "golden_moments_anniversary" }
            "evlilik teklifi" -> allPresets.first { it.id == "say_yes_proposal" }
            "kurumsal etkinlik", "açılış" -> allPresets.first { it.id == "modern_business_corporate" }
            else -> allPresets.first()
        }
    }

    fun resolvePreset(templateCategory: String?, eventType: String?): InvitationThemePreset {
        if (!templateCategory.isNullOrBlank()) {
            val direct = allPresets.firstOrNull {
                it.id.equals(templateCategory, ignoreCase = true) ||
                    it.name.equals(templateCategory, ignoreCase = true)
            }
            if (direct != null) return direct

            val legacyMatch = when (templateCategory.lowercase()) {
                "çiçekli" -> allPresets.first { it.id == "eternal_floral_ivory" }
                "klasik" -> allPresets.first { it.id == "the_promise_champagne" }
                "minimal" -> allPresets.first { it.id == "minimal_pearl_nikah" }
                "modern" -> allPresets.first { it.id == "new_chapter_graduation" }
                "bohem" -> allPresets.first { it.id == "eternal_romance_garden" }
                "gold ve lüks" -> allPresets.first { it.id == "golden_moments_anniversary" }
                else -> null
            }
            if (legacyMatch != null) return legacyMatch
        }
        return defaultPresetForCategory(eventType.orEmpty())
    }

    @DrawableRes
    fun resolveCoverDrawable(coverImageUri: String?, fallbackPreset: InvitationThemePreset): Int? {
        return when (coverImageUri) {
            null, "" -> fallbackPreset.coverDrawableRes
            "preset://floral" -> R.drawable.img_cover_floral
            "preset://gold" -> R.drawable.img_cover_gold
            "preset://garden" -> R.drawable.img_cover_garden
            "preset://kina" -> R.drawable.img_theme_kina
            "preset://birthday" -> R.drawable.img_theme_birthday
            "preset://graduation" -> R.drawable.img_theme_graduation
            "preset://baby_shower" -> R.drawable.img_theme_baby_shower
            "preset://bachelorette" -> R.drawable.img_theme_bachelorette
            "preset://proposal" -> R.drawable.img_theme_proposal
            "preset://corporate" -> R.drawable.img_theme_corporate
            else -> null
        }
    }

    fun defaultMessageForCategory(eventType: String): String = when (eventType.lowercase()) {
        "düğün", "nikâh" -> "Hayatımızın en güzel gününde, mutluluğumuza tanıklık etmenizden büyük onur duyarız."
        "nişan", "söz" -> "Mutluluğa giden ilk adımımızda siz değerli sevdiklerimizi de yanımızda görmekten mutluluk duyarız."
        "kına gecesi" -> "Gelenekle neşeyi buluşturduğumuz bu özel kına gecemizde bizimle birlikte eğlenmeye davetlisiniz."
        "doğum günü", "çocuk doğum günü" -> "Yeni yaşımı kutlarken pasta, müzik ve unutulmaz anılar için seni de bekliyorum!"
        "baby shower", "cinsiyet partisi" -> "Küçük mucizemizi heyecanla beklerken tatlı sürprizimizi birlikte kutlayalım."
        "mezuniyet" -> "Emeklerimizin taçlandığı bu yeni başlangıçta gururumuzu ve heyecanımızı paylaşmaya davetlisiniz."
        "bekârlığa veda" -> "Müzik, ışıltı ve sınırsız eğlence dolu bu özel gecede yerini almayı unutma!"
        "yıl dönümü" -> "Birlikte geçirdiğimiz güzel yılları mum ışığında ve sevgiyle kutlamak için soframıza davetlisiniz."
        "evlilik teklifi" -> "Hayatımın en özel sorusuna evet dediği bu büyülü anı sevdiklerimizle taçlandırıyoruz."
        "kurumsal etkinlik" -> "Yeni dönem vizyonumuzu ve iş birliği hedeflerimizi paylaşacağımız bu özel buluşmaya davetlisiniz."
        "açılış" -> "Yeni mekânımızın kapılarını siz değerli konuklarımızla birlikte açmaktan büyük mutluluk duyarız."
        else -> "Bu özel günümüzde sizleri de aramızda görmekten büyük mutluluk duyarız."
    }
}
