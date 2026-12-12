package com.careloop.shared.logic

import com.careloop.shared.compat.*
import com.careloop.shared.i18n.SupportedLanguage
import kotlin.math.roundToInt

/** Android RegionalFormatter'ın ortak karşılığı (sayı/tarih biçimi platform yerel ayarıyla). */
object RegionalFormatter {

    fun formatDate(epochMs: Long, language: SupportedLanguage): String {
        return wrapLtrIfRtl(platformMediumDate(epochMs, language.code), language)
    }

    fun formatShortDate(epochMs: Long, language: SupportedLanguage): String {
        val locale = language.toJavaLocale()
        val pattern = when (language.code) {
            "en" -> "MMM d"
            "ja", "ko" -> "MM/dd"
            else -> "dd/MM"
        }
        val sdf = SimpleDateFormat(pattern, locale)
        return wrapLtrIfRtl(sdf.format(Date(epochMs)), language)
    }

    fun formatTime(epochMs: Long, use24Hour: Boolean, language: SupportedLanguage): String {
        val locale = language.toJavaLocale()
        val pattern = if (use24Hour) "HH:mm" else "h:mm a"
        val sdf = SimpleDateFormat(pattern, locale)
        sdf.timeZone = TimeZone.getDefault()
        return wrapLtrIfRtl(sdf.format(Date(epochMs)), language)
    }

    fun formatTimeString(hhMm: String, use24Hour: Boolean, language: SupportedLanguage): String {
        val parts = hhMm.split(":")
        if (parts.size != 2) return wrapLtrIfRtl(hhMm, language)
        val hour = parts[0].toIntOrNull() ?: return wrapLtrIfRtl(hhMm, language)
        val min = parts[1].toIntOrNull() ?: return wrapLtrIfRtl(hhMm, language)
        val formatted = if (use24Hour) {
            String.format(Locale.US, "%02d:%02d", hour, min)
        } else {
            val suffix = if (hour >= 12) "PM" else "AM"
            val h12 = when {
                hour == 0 -> 12
                hour > 12 -> hour - 12
                else -> hour
            }
            String.format(Locale.US, "%d:%02d %s", h12, min, suffix)
        }
        return wrapLtrIfRtl(formatted, language)
    }

    fun formatNumber(value: Double, decimals: Int = 1, language: SupportedLanguage): String {
        val minFrac = if (decimals > 0 && value % 1.0 != 0.0) decimals else 0
        return wrapLtrIfRtl(platformFormatNumber(value, minFrac, decimals, language.code), language)
    }

    fun formatTemperature(tempCelsius: Double, tempUnit: String, language: SupportedLanguage): String {
        val displayValue = if (tempUnit == "F") (tempCelsius * 9.0 / 5.0) + 32.0 else tempCelsius
        val unitLabel = if (tempUnit == "F") "°F" else "°C"
        return "${formatNumber(displayValue, 1, language)} $unitLabel"
    }

    fun formatGlucose(mgDl: Double, glucoseUnit: String, language: SupportedLanguage): String {
        return if (glucoseUnit == "mmol_l") {
            val mmol = mgDl / 18.0182
            "${formatNumber(mmol, 1, language)} mmol/L"
        } else {
            "${formatNumber(mgDl.roundToInt().toDouble(), 0, language)} mg/dL"
        }
    }

    private const val KG_TO_LB = 2.2046226218

    fun celsiusToFahrenheit(c: Double): Double = (c * 9.0 / 5.0) + 32.0

    fun fahrenheitToCelsius(f: Double): Double = (f - 32.0) * 5.0 / 9.0

    fun mgDlToMmolL(mgDl: Double): Double = mgDl / 18.0182

    fun kgToLb(kg: Double): Double = kg * KG_TO_LB

    fun lbToKg(lb: Double): Double = lb / KG_TO_LB

    fun kgToDisplayWeight(kgValue: Double, weightUnit: String): Double =
        if (weightUnit == "lb") kgValue * KG_TO_LB else kgValue

    fun weightToCanonicalKg(rawValue: Double, weightUnit: String): Double =
        if (weightUnit == "lb") rawValue / KG_TO_LB else rawValue

    fun formatWeight(kgValue: Double, weightUnit: String, language: SupportedLanguage): String {
        val display = kgToDisplayWeight(kgValue, weightUnit)
        val unitLabel = if (weightUnit == "lb") "lb" else "kg"
        return "${formatNumber(display, 1, language)} $unitLabel"
    }

    fun formatHeight(cmValue: Double, language: SupportedLanguage): String =
        "${formatNumber(cmValue, 1, language)} cm"

    fun formatBmi(bmiValue: Double, language: SupportedLanguage): String =
        "${formatNumber(bmiValue, 1, language)} kg/m²"

    fun formatSleepHours(hours: Double, language: SupportedLanguage): String =
        "${formatNumber(hours, 1, language)} h"

    fun normalizeDigitsToAscii(raw: String): String {
        if (raw.isEmpty()) return raw
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - '\u0660'.code)).toChar())
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - '\u06F0'.code)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatCurrency(usdBaseline: Double, currencyCode: String, language: SupportedLanguage): String {
        val rate = when (currencyCode) {
            "TRY" -> 35.0
            "EUR" -> 0.92
            "BRL" -> 5.6
            "JPY" -> 150.0
            "KRW" -> 1380.0
            "SAR" -> 3.75
            else -> 1.0
        }
        return wrapLtrIfRtl(platformFormatCurrency(usdBaseline * rate, currencyCode, language.code), language)
    }

    fun wrapLtrIfRtl(text: String, language: SupportedLanguage): String {
        // Android BidiFormatter.unicodeWrap karşılığı: soldan sağa yalıtım
        if (!language.isRtl) return text
        return "\u2066$text\u2069"
    }

    fun dateKeyForEpochMs(epochMs: Long, timeZone: TimeZone = TimeZone.getDefault()): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        sdf.timeZone = timeZone
        return sdf.format(Date(epochMs))
    }

    fun todayDateKey(): String = dateKeyForEpochMs(System.currentTimeMillis())
}
