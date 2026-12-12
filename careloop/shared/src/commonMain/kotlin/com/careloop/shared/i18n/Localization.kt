package com.careloop.shared.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import careloop.shared.generated.resources.Res
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.jetbrains.compose.resources.ExperimentalResourceApi

data class SupportedLanguage(
    val code: String,
    val nativeName: String,
    val flagEmoji: String,
    val isRtl: Boolean = false,
    val defaultUse24Hour: Boolean = true,
    val defaultCurrencyCode: String = "USD",
    val defaultTempUnit: String = "C",
    val defaultGlucoseUnit: String = "mg_dl"
) {
    /** Android'deki toJavaLocale() karşılığı: platform biçimlendiricisine verilecek dil etiketi. */
    fun toJavaLocale(): String = code
}

object LanguageRegistry {
    val supportedLanguages: List<SupportedLanguage> = listOf(
        SupportedLanguage("en", "English", "🇺🇸", defaultUse24Hour = false, defaultCurrencyCode = "USD", defaultTempUnit = "F"),
        SupportedLanguage("tr", "Türkçe", "🇹🇷", defaultCurrencyCode = "TRY"),
        SupportedLanguage("es", "Español", "🇪🇸", defaultCurrencyCode = "EUR"),
        SupportedLanguage("de", "Deutsch", "🇩🇪", defaultCurrencyCode = "EUR"),
        SupportedLanguage("fr", "Français", "🇫🇷", defaultCurrencyCode = "EUR"),
        SupportedLanguage("pt-BR", "Português (BR)", "🇧🇷", defaultCurrencyCode = "BRL"),
        SupportedLanguage("ja", "日本語", "🇯🇵", defaultCurrencyCode = "JPY"),
        SupportedLanguage("ko", "한국어", "🇰🇷", defaultUse24Hour = false, defaultCurrencyCode = "KRW"),
        SupportedLanguage("ar", "العربية", "🇸🇦", isRtl = true, defaultUse24Hour = false, defaultCurrencyCode = "SAR"),
        SupportedLanguage("it", "Italiano", "🇮🇹", defaultCurrencyCode = "EUR")
    )

    fun byCode(code: String?): SupportedLanguage {
        if (code.isNullOrBlank()) return supportedLanguages.first()
        return supportedLanguages.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: supportedLanguages.firstOrNull { it.code.substringBefore('-') == code.substringBefore('-') }
            ?: supportedLanguages.first()
    }

    /** [languageTag]: cihazın dil etiketi (ör. "tr-TR", "pt-BR"). */
    fun detectDeviceLanguage(languageTag: String = deviceLanguageTag()): SupportedLanguage {
        if (languageTag.startsWith("pt", ignoreCase = true)) return byCode("pt-BR")
        val lang = languageTag.substringBefore('-').substringBefore('_').lowercase()
        return supportedLanguages.firstOrNull { it.code == lang } ?: supportedLanguages.first()
    }
}

/** Cihazın tercih ettiği dil etiketi (iOS: NSLocale.preferredLanguages). */
expect fun deviceLanguageTag(): String

data class LocalizedStrings(
    val language: SupportedLanguage,
    private val map: Map<String, String>,
    private val fallbackMap: Map<String, String>
) {

    fun get(key: String, vararg args: Any): String {
        val raw = map[key]?.takeIf { it.isNotBlank() }
            ?: fallbackMap[key]?.takeIf { it.isNotBlank() }
            ?: ""
        if (raw.isEmpty()) return ""
        return if (args.isEmpty()) raw else formatPositional(raw, args, language.code)
    }

    companion object {
        fun empty(language: SupportedLanguage) = LocalizedStrings(language, emptyMap(), emptyMap())
        private val PLACEHOLDER = Regex("%(\\d+)\\$([sd])|%([sd])")
        private const val ARABIC_INDIC = "٠١٢٣٤٥٦٧٨٩"

        /**
         * Java String.format'ın metinlerde kullanılan alt kümesi: %1$s, %2$d, %s, %d.
         * Arapçada sayılar Android'deki gibi Arap-Hint rakamlarıyla yazılır.
         */
        fun formatPositional(raw: String, args: Array<out Any>, languageCode: String): String {
            var seq = 0
            return try {
                PLACEHOLDER.replace(raw) { m ->
                    val index = m.groupValues[1].toIntOrNull()?.minus(1) ?: seq++
                    val kind = m.groupValues[2].ifEmpty { m.groupValues[3] }
                    val value = args[index]
                    if (kind == "d") {
                        val digits = (value as? Number)?.toLong()?.toString() ?: value.toString()
                        if (languageCode == "ar") digits.map { c -> if (c in '0'..'9') ARABIC_INDIC[c - '0'] else c }.joinToString("") else digits
                    } else value.toString()
                }
            } catch (_: Exception) {
                raw
            }
        }
    }
}

val LocalStrings = staticCompositionLocalOf {
    LocalizedStrings(LanguageRegistry.byCode("en"), emptyMap(), emptyMap())
}

object LocalizationManager {
    private val cache = mutableMapOf<String, Map<String, String>>()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun loadStrings(languageCode: String): LocalizedStrings {
        val lang = LanguageRegistry.byCode(languageCode)
        return LocalizedStrings(lang, loadMap(lang.code), if (lang.code == "en") emptyMap() else loadMap("en"))
    }

    /** Test ve önizleme için: JSON metninden doğrudan yükler. */
    fun parse(jsonText: String): Map<String, String> =
        (json.parseToJsonElement(jsonText) as? JsonObject)?.mapValues { (_, v) -> (v as? JsonPrimitive)?.contentOrNull ?: "" } ?: emptyMap()

    @OptIn(ExperimentalResourceApi::class)
    private suspend fun loadMap(code: String): Map<String, String> {
        cache[code]?.let { return it }
        return try {
            parse(Res.readBytes("files/locales/$code.json").decodeToString()).also { cache[code] = it }
        } catch (_: Exception) {
            emptyMap()
        }
    }
}
