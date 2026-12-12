package com.careloop.shared.compat

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.localTimeZone
import platform.Foundation.timeZoneWithName

actual fun platformFormatDate(epochMs: Long, pattern: String, localeTag: String, timeZoneId: String): String {
    val f = NSDateFormatter()
    f.locale = NSLocale(localeIdentifier = localeTag.replace('-', '_'))
    f.timeZone = NSTimeZone.timeZoneWithName(timeZoneId) ?: NSTimeZone.localTimeZone
    f.dateFormat = pattern
    return f.stringFromDate(NSDate.dateWithTimeIntervalSince1970(epochMs / 1000.0))
}

actual fun platformMediumDate(epochMs: Long, localeTag: String): String {
    val f = NSDateFormatter()
    f.locale = NSLocale(localeIdentifier = localeTag.replace('-', '_'))
    f.dateStyle = platform.Foundation.NSDateFormatterMediumStyle
    f.timeStyle = platform.Foundation.NSDateFormatterNoStyle
    return f.stringFromDate(NSDate.dateWithTimeIntervalSince1970(epochMs / 1000.0))
}

actual fun platformFormatNumber(value: Double, minFraction: Int, maxFraction: Int, localeTag: String): String {
    val f = platform.Foundation.NSNumberFormatter()
    f.locale = NSLocale(localeIdentifier = localeTag.replace('-', '_'))
    f.numberStyle = platform.Foundation.NSNumberFormatterDecimalStyle
    f.minimumFractionDigits = minFraction.toULong()
    f.maximumFractionDigits = maxFraction.toULong()
    return f.stringFromNumber(platform.Foundation.NSNumber(value)) ?: value.toString()
}

actual fun platformFormatCurrency(value: Double, currencyCode: String, localeTag: String): String {
    val f = platform.Foundation.NSNumberFormatter()
    f.locale = NSLocale(localeIdentifier = localeTag.replace('-', '_'))
    f.numberStyle = platform.Foundation.NSNumberFormatterCurrencyStyle
    f.currencyCode = currencyCode
    return f.stringFromNumber(platform.Foundation.NSNumber(value)) ?: value.toString()
}
