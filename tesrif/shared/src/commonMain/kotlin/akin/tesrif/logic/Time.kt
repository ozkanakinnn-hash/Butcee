package akin.tesrif.logic

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@OptIn(ExperimentalTime::class) fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()
@OptIn(ExperimentalTime::class) fun dateOf(millis: Long): LocalDate = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault()).date
@OptIn(ExperimentalTime::class) fun dateTimeOf(millis: Long): LocalDateTime = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault())
fun parseLocal(s: String?): LocalDateTime? = s?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
fun stamp(d: LocalDate, t: LocalTime): String = LocalDateTime(d, LocalTime(t.hour, t.minute)).toString()

private val MONTHS_TR = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
private val MONTHS_EN = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
private val DAYS_TR = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")
private val DAYS_EN = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

private fun two(n: Int) = n.toString().padStart(2, '0')
fun timeText(t: LocalTime, en: Boolean) = two(t.hour) + (if (en) ":" else ".") + two(t.minute)
fun dateText(d: LocalDate, en: Boolean, weekday: Boolean = true, year: Boolean = true): String {
  val m = d.month.ordinal; val w = d.dayOfWeek.ordinal
  val base = "${d.day} ${(if (en) MONTHS_EN else MONTHS_TR)[m]}" + if (year) " ${d.year}" else ""
  return if (!weekday) base else if (en) "${DAYS_EN[w]}, $base" else "$base ${DAYS_TR[w]}"
}
/** Web sayfasıyla aynı yazım: 12 Haziran 2027 Cumartesi, 19.30 */
fun whenText(start: String, en: Boolean): String = parseLocal(start)?.let { "${dateText(it.date, en)}, ${timeText(it.time, en)}" }.orEmpty()
fun dueDate(main: LocalDate, before: Int): LocalDate = main.minus(before, DateTimeUnit.DAY)
fun daysTo(from: LocalDate, to: LocalDate): Int = from.daysUntil(to)
