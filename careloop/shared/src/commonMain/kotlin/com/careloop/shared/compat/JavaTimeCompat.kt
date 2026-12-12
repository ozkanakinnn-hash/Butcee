package com.careloop.shared.compat

import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone as KTimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.offsetAt
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/*
 * Android'deki ilaç/istatistik hesapları java.util.Calendar ile yazılmıştı. iOS'ta java.util yok;
 * bu dosya o kodun kullandığı küçük alt kümeyi kotlinx-datetime ile birebir taklit eder, böylece
 * hesap mantığı değiştirilmeden ortak koda taşınabilir. Yalnız kullanılan özellikler vardır.
 */

class TimeZone private constructor(val zone: KTimeZone) {
    val id: String get() = zone.id

    companion object {
        fun getDefault(): TimeZone = TimeZone(KTimeZone.currentSystemDefault())
        fun getTimeZone(id: String): TimeZone =
            TimeZone(runCatching { KTimeZone.of(id) }.getOrDefault(KTimeZone.UTC))
    }
}

class Date(val time: Long = Clock.System.now().toEpochMilliseconds())

object Locale { val US = Unit }

/** "yyyy-MM-dd" ortak kodda; diğer desenler (ör. "EEE", "d") platformun yerelleştirilmiş biçimlendiricisiyle. */
class SimpleDateFormat(private val pattern: String, private val locale: Any = Unit) {
    var timeZone: TimeZone = TimeZone.getDefault()

    fun format(date: Date): String {
        if (pattern == "yyyy-MM-dd") {
            return Instant.fromEpochMilliseconds(date.time).toLocalDateTime(timeZone.zone).date.toString()
        }
        val tag = (locale as? String) ?: "en-US"
        return platformFormatDate(date.time, pattern, tag, timeZone.id)
    }
}

/** Yerelleştirilmiş tarih biçimlendirme (iOS: NSDateFormatter, Android: java.text.SimpleDateFormat). */
expect fun platformFormatDate(epochMs: Long, pattern: String, localeTag: String, timeZoneId: String): String

open class Calendar protected constructor(var timeZone: TimeZone) {
    private var year = 1970
    private var month0 = 0
    private var day = 1
    private var hour = 0
    private var minute = 0
    private var second = 0
    private var milli = 0
    var isLenient: Boolean = true

    var timeInMillis: Long
        get() = toInstant().toEpochMilliseconds()
        set(value) {
            val ldt = Instant.fromEpochMilliseconds(value).toLocalDateTime(timeZone.zone)
            year = ldt.year; month0 = ldt.month.number - 1; day = ldt.day
            hour = ldt.hour; minute = ldt.minute; second = ldt.second; milli = ldt.nanosecond / 1_000_000
        }

    init { timeInMillis = Clock.System.now().toEpochMilliseconds() }

    val time: Date get() = Date(timeInMillis)

    /** Java'nın hoşgörülü (lenient) davranışı: taşan gün/saat değerleri sonraki birimlere aktarılır. */
    private fun normalizedLocal(): LocalDateTime {
        if (!isLenient) {
            val valid = month0 in 0..11 && day in 1..daysInMonth(year, month0 + 1) &&
                hour in 0..23 && minute in 0..59 && second in 0..59
            if (!valid) throw IllegalArgumentException("Geçersiz tarih")
        }
        val totalMonths = year * 12L + month0
        val y = totalMonths.floorDiv(12L).toInt()
        val m = totalMonths.mod(12L).toInt() + 1
        val totalMs = ((hour.toLong() * 60 + minute) * 60 + second) * 1000 + milli
        val dayCarry = totalMs.floorDiv(86_400_000L)
        val msOfDay = totalMs.mod(86_400_000L)
        val date = LocalDate(y, m, 1).plus(DatePeriod(days = (day - 1 + dayCarry).toInt()))
        return date.atTime(LocalTime.fromMillisecondOfDay(msOfDay.toInt()))
    }

    /** Yaz saati bitişinde aynı yerel saat iki kez yaşanır; Java bu durumda sonraki anı (standart saat) seçer. */
    private fun toInstant(): Instant {
        val local = normalizedLocal()
        val first = local.toInstant(timeZone.zone)
        for (minutes in listOf(120L, 60L, 30L)) {
            val later = Instant.fromEpochMilliseconds(first.toEpochMilliseconds() + minutes * 60_000L)
            if (later.toLocalDateTime(timeZone.zone) == local) return later
        }
        if (first.toLocalDateTime(timeZone.zone) != local) {
            // Yaz saati başlangıcında var olmayan saat: Java geçişten sonraki ofseti uygular.
            val asUtc = local.toInstant(KTimeZone.UTC)
            val after = timeZone.zone.offsetAt(Instant.fromEpochMilliseconds(asUtc.toEpochMilliseconds() + 26 * 3_600_000L))
            return Instant.fromEpochMilliseconds(asUtc.toEpochMilliseconds() - after.totalSeconds * 1000L)
        }
        return first
    }


    fun get(field: Int): Int {
        val ldt = normalizedLocal()
        return when (field) {
            YEAR -> ldt.year
            MONTH -> ldt.month.number - 1
            DAY_OF_MONTH -> ldt.day
            HOUR_OF_DAY -> ldt.hour
            MINUTE -> ldt.minute
            SECOND -> ldt.second
            MILLISECOND -> ldt.nanosecond / 1_000_000
            DAY_OF_WEEK -> if (ldt.dayOfWeek == DayOfWeek.SUNDAY) SUNDAY else ldt.dayOfWeek.isoDayNumber + 1
            DAY_OF_YEAR -> ldt.dayOfYear
            else -> error("Desteklenmeyen alan: $field")
        }
    }

    fun set(field: Int, value: Int) {
        when (field) {
            YEAR -> year = value
            MONTH -> month0 = value
            DAY_OF_MONTH -> day = value
            HOUR_OF_DAY -> hour = value
            MINUTE -> minute = value
            SECOND -> second = value
            MILLISECOND -> milli = value
            else -> error("Desteklenmeyen alan: $field")
        }
    }

    fun set(y: Int, m0: Int, d: Int) { year = y; month0 = m0; day = d }

    fun set(y: Int, m0: Int, d: Int, h: Int, min: Int, s: Int) {
        year = y; month0 = m0; day = d; hour = h; minute = min; second = s
    }

    fun clear() { year = 1970; month0 = 0; day = 1; hour = 0; minute = 0; second = 0; milli = 0 }

    /** Yalnız gün ekleme kullanılır; yerel saat korunur (yaz saati geçişlerinde Java ile aynı). */
    fun add(field: Int, amount: Int) {
        require(field == DAY_OF_YEAR || field == DAY_OF_MONTH) { "Desteklenmeyen alan: $field" }
        val ldt = normalizedLocal()
        val nd = ldt.date.plus(DatePeriod(days = amount))
        year = nd.year; month0 = nd.month.number - 1; day = nd.day
        hour = ldt.hour; minute = ldt.minute; second = ldt.second; milli = ldt.nanosecond / 1_000_000
    }

    fun getActualMaximum(field: Int): Int {
        require(field == DAY_OF_MONTH)
        val ldt = normalizedLocal()
        return daysInMonth(ldt.year, ldt.month.number)
    }

    fun clone(): Any = Calendar(timeZone).also {
        it.year = year; it.month0 = month0; it.day = day; it.hour = hour; it.minute = minute
        it.second = second; it.milli = milli; it.isLenient = isLenient
    }

    companion object {
        const val YEAR = 1
        const val MONTH = 2
        const val DAY_OF_MONTH = 5
        const val DAY_OF_YEAR = 6
        const val DAY_OF_WEEK = 7
        const val HOUR_OF_DAY = 11
        const val MINUTE = 12
        const val SECOND = 13
        const val MILLISECOND = 14
        const val SUNDAY = 1
        const val MONDAY = 2
        const val TUESDAY = 3
        const val WEDNESDAY = 4
        const val THURSDAY = 5
        const val FRIDAY = 6
        const val SATURDAY = 7

        fun getInstance(timeZone: TimeZone = TimeZone.getDefault()): Calendar = Calendar(timeZone)
        fun getInstance(locale: Unit): Calendar = Calendar(TimeZone.getDefault())

        private fun daysInMonth(y: Int, m: Int): Int {
            val first = LocalDate(y, m, 1)
            val next = first.plus(DatePeriod(months = 1))
            return (next.toEpochDays() - first.toEpochDays()).toInt()
        }
    }
}

class GregorianCalendar(timeZone: TimeZone) : Calendar(timeZone)

object UUID {
    @OptIn(kotlin.uuid.ExperimentalUuidApi::class)
    fun randomUUID(): Any = kotlin.uuid.Uuid.random()
}

/** java.lang.System.currentTimeMillis() karşılığı. */
object System {
    fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()
}

/** Kodda kullanılan "%0Nd" biçimlerinin karşılığı (ör. "%04d-%02d-%02d"). */
/** java String.format alt kümesi: %s, %d, %0Nd, %Nd, %.Nf, %%, %x, %02x (US yerel ayarı, nokta ondalık). */
fun String.format(vararg args: Any?): String {
    var i = 0
    return Regex("%(-?)(0?)(\\d*)(?:\\.(\\d+))?([sdfx%])").replace(this) { m ->
        val conv = m.groupValues[5]
        if (conv == "%") return@replace "%"
        val arg = args.getOrNull(i++)
        val width = m.groupValues[3].toIntOrNull() ?: 0
        val zero = m.groupValues[2] == "0"
        val left = m.groupValues[1] == "-"
        val body = when (conv) {
            "d" -> (arg as? Number)?.toLong()?.toString() ?: arg.toString()
            "x" -> ((arg as? Number)?.toLong() ?: 0L).let { if (it < 0) (it and 0xff).toString(16) else it.toString(16) }
            "f" -> formatFixed((arg as? Number)?.toDouble() ?: 0.0, m.groupValues[4].toIntOrNull() ?: 6)
            else -> arg.toString()
        }
        when {
            left -> body.padEnd(width, ' ')
            zero && body.startsWith("-") -> "-" + body.drop(1).padStart(width - 1, '0')
            zero -> body.padStart(width, '0')
            else -> body.padStart(width, ' ')
        }
    }
}

private fun formatFixed(v: Double, decimals: Int): String {
    if (v.isNaN()) return "NaN"
    var factor = 1L
    repeat(decimals) { factor *= 10 }
    val neg = v < 0
    val scaled = kotlin.math.round(kotlin.math.abs(v) * factor).toLong()
    val intPart = scaled / factor
    val frac = scaled % factor
    val s = if (decimals == 0) intPart.toString() else intPart.toString() + "." + frac.toString().padStart(decimals, '0')
    return if (neg && scaled != 0L) "-$s" else s
}

/** Yerel ayara göre orta uzunlukta tarih (java.text.DateFormat.MEDIUM karşılığı). */
expect fun platformMediumDate(epochMs: Long, localeTag: String): String
/** Yerel ayara göre sayı (gruplama ve ondalık ayırıcı). */
expect fun platformFormatNumber(value: Double, minFraction: Int, maxFraction: Int, localeTag: String): String
/** Yerel ayara göre para birimi. */
expect fun platformFormatCurrency(value: Double, currencyCode: String, localeTag: String): String

/** java String.format(Locale, fmt, args) karşılığı (yerel ayar yok sayılır; desen desteği String.format ile aynı). */
fun String.Companion.format(locale: Any?, format: String, vararg args: Any?): String = format.format(*args)

/** java.text.DateFormat.getTimeInstance(SHORT) / getDateTimeInstance(SHORT, SHORT) karşılıkları (cihaz dili). */
fun shortTimeText(epochMs: Long): String =
    platformFormatDate(epochMs, "HH:mm", com.careloop.shared.i18n.deviceLanguageTag(), TimeZone.getDefault().id)
fun shortDateTimeText(epochMs: Long): String =
    platformFormatDate(epochMs, "dd.MM.yy HH:mm", com.careloop.shared.i18n.deviceLanguageTag(), TimeZone.getDefault().id)
