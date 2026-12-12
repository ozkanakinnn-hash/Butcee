package com.careloop.shared.compat

actual fun platformFormatDate(epochMs: Long, pattern: String, localeTag: String, timeZoneId: String): String =
    java.text.SimpleDateFormat(pattern, java.util.Locale.forLanguageTag(localeTag)).apply {
        timeZone = java.util.TimeZone.getTimeZone(timeZoneId)
    }.format(java.util.Date(epochMs))

actual fun platformMediumDate(epochMs: Long, localeTag: String): String =
    java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM, java.util.Locale.forLanguageTag(localeTag)).format(java.util.Date(epochMs))

actual fun platformFormatNumber(value: Double, minFraction: Int, maxFraction: Int, localeTag: String): String {
    val nf = java.text.NumberFormat.getNumberInstance(java.util.Locale.forLanguageTag(localeTag))
    nf.minimumFractionDigits = minFraction
    nf.maximumFractionDigits = maxFraction
    return nf.format(value)
}

actual fun platformFormatCurrency(value: Double, currencyCode: String, localeTag: String): String {
    val nf = java.text.NumberFormat.getCurrencyInstance(java.util.Locale.forLanguageTag(localeTag))
    runCatching { nf.currency = java.util.Currency.getInstance(currencyCode) }
    return nf.format(value)
}
