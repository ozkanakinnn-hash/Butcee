package com.careloop.shared

import com.careloop.shared.compat.Calendar as KCal
import com.careloop.shared.compat.SimpleDateFormat as KFmt
import com.careloop.shared.compat.TimeZone as KTz
import com.careloop.shared.compat.Date as KDate
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/** Ortak koddaki Calendar taklidinin, ilaç hesaplarında kullanılan işlemlerde java.util.Calendar ile aynı sonucu verdiğini doğrular. */
class JavaCalendarParityTest {
    private val zones = listOf("UTC", "Europe/Istanbul", "Europe/Berlin", "America/New_York", "Asia/Tokyo", "Asia/Riyadh", "Australia/Sydney", "America/Sao_Paulo")

    @Test
    fun parityOnRandomInstants() {
        val rnd = Random(42)
        repeat(4000) {
            val zone = zones[rnd.nextInt(zones.size)]
            val jtz = TimeZone.getTimeZone(zone)
            val ktz = KTz.getTimeZone(zone)
            val ms = rnd.nextLong(946_684_800_000L, 2_524_608_000_000L) // 2000..2050
            val h = rnd.nextInt(24); val m = rnd.nextInt(60); val add = rnd.nextInt(-40, 91)
            val j = Calendar.getInstance(jtz).apply {
                timeInMillis = ms; set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, add)
            }
            val k = KCal.getInstance(ktz).apply {
                timeInMillis = ms; set(KCal.HOUR_OF_DAY, h); set(KCal.MINUTE, m); set(KCal.SECOND, 0); set(KCal.MILLISECOND, 0)
                add(KCal.DAY_OF_YEAR, add)
            }
            assertEquals(j.timeInMillis, k.timeInMillis, "zaman $zone $ms $h:$m +$add")
            assertEquals(j.get(Calendar.DAY_OF_WEEK), k.get(KCal.DAY_OF_WEEK), "haftanın günü $zone $ms")
            assertEquals(j.get(Calendar.DAY_OF_YEAR), k.get(KCal.DAY_OF_YEAR))
            val jf = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = jtz }.format(java.util.Date(ms))
            val kf = KFmt("yyyy-MM-dd").apply { timeZone = ktz }.format(KDate(ms))
            assertEquals(jf, kf, "tarih anahtarı $zone $ms")
            // Tarih alanlarını tek tek ayarlama (computeScheduledEpochMsOnDate kalıbı)
            val y = rnd.nextInt(2000, 2050); val mo = rnd.nextInt(12); val d = rnd.nextInt(1, 29)
            val j2 = Calendar.getInstance(jtz).apply { set(Calendar.YEAR, y); set(Calendar.MONTH, mo); set(Calendar.DAY_OF_MONTH, d); set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
            val k2 = KCal.getInstance(ktz).apply { set(KCal.YEAR, y); set(KCal.MONTH, mo); set(KCal.DAY_OF_MONTH, d); set(KCal.HOUR_OF_DAY, h); set(KCal.MINUTE, m); set(KCal.SECOND, 0); set(KCal.MILLISECOND, 0) }
            assertEquals(j2.timeInMillis, k2.timeInMillis, "alan ayarı $zone $y-$mo-$d $h:$m")
        }
    }

    @Test
    fun strictDateValidationMatches() {
        for (y in listOf(2023, 2024, 2100)) for (mo in 0..11) for (d in listOf(1, 28, 29, 30, 31, 32)) {
            val jOk = runCatching { java.util.GregorianCalendar(TimeZone.getTimeZone("UTC")).apply { isLenient = false; clear(); set(y, mo, d, 0, 0, 0) }.timeInMillis }.isSuccess
            val kOk = runCatching { com.careloop.shared.compat.GregorianCalendar(KTz.getTimeZone("UTC")).apply { isLenient = false; clear(); set(y, mo, d, 0, 0, 0) }.timeInMillis }.isSuccess
            assertEquals(jOk, kOk, "$y-${mo + 1}-$d")
            if (d == 1) {
                val jMax = java.util.GregorianCalendar(TimeZone.getTimeZone("UTC")).apply { clear(); set(y, mo, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)
                val kMax = com.careloop.shared.compat.GregorianCalendar(KTz.getTimeZone("UTC")).apply { clear(); set(y, mo, 1) }.getActualMaximum(KCal.DAY_OF_MONTH)
                assertEquals(jMax, kMax)
            }
        }
    }
}
