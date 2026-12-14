package com.example.data

import com.example.i18n.tx
import java.util.Calendar

/**
 * Ana sayfa başlığındaki dilek cümlesi: her gün değişir; Cuma, Ramazan, kandil, arefe,
 * bayram, hicri yılbaşı ve Aşure gibi günlerde o güne özel olur.
 * Yalnızca dilek/dua cümleleri; kaynak gerektiren bir bilgi iddiası içermez.
 */
object DailyWish {
  private val general = listOf(
    Bi("Sağlıklı, huzurlu ve bereketli bir gün geçirmeniz dileğiyle…", "Wishing you a healthy, peaceful and blessed day…"),
    Bi("Gününüz hayırla başlasın, hayırla tamamlansın…", "May your day begin and end in goodness…"),
    Bi("Rabbim gönlünüze huzur, evinize bereket versin…", "May God grant peace to your heart and blessings to your home…"),
    Bi("Kıldığınız her namaz gününüze nur olsun…", "May every prayer you offer bring light to your day…"),
    Bi("Dualarınızın kabul olduğu güzel bir gün dileriz…", "Wishing you a good day in which your prayers are answered…"),
    Bi("Sevdiklerinizle birlikte huzurlu bir gün geçirin…", "Have a peaceful day with your loved ones…"),
    Bi("Emeğinize bereket, işinize kolaylık dileriz…", "Wishing you blessings in your work and ease in your affairs…"),
    Bi("Bugün de şükürle, sabırla ve tebessümle geçsin…", "May today pass with gratitude, patience and a smile…"),
    Bi("Kalbinize ferahlık, yüzünüze tebessüm dileriz…", "Wishing ease to your heart and a smile to your face…"),
    Bi("Rabbim bu günü hakkımızda hayırlı eylesin…", "May God make this day good for us…"),
    Bi("Attığınız her adım hayra vesile olsun…", "May every step you take lead to goodness…"),
    Bi("Sofranız bereketli, gönlünüz geniş olsun…", "May your table be blessed and your heart generous…"),
    Bi("Zikirle, duayla ve huzurla dolu bir gün dileriz…", "Wishing you a day full of remembrance, prayer and peace…"),
    Bi("Rabbim sıhhat ve afiyet versin, gününüz aydın olsun…", "May God grant you good health; have a bright day…"),
  )

  fun forToday(cal: Calendar = Calendar.getInstance()): String {
    val b = special(cal) ?: general[(cal.get(Calendar.DAY_OF_YEAR) + cal.get(Calendar.YEAR)) % general.size]
    return tx(b.tr, b.en)
  }

  private fun special(cal: Calendar): Bi? {
    val title = IslamicDays.forYear(cal.get(Calendar.YEAR))[RamadanCalendar.dateKey(cal)]?.title.orEmpty()
    val ramadanDay = RamadanCalendar.dayOfRamadan(cal)
    when {
      title.contains("Arefe") -> return Bi("Arefe gününüz mübarek olsun; dualarınız kabul olsun…", "Blessed Day of Arafah; may your prayers be accepted…")
      title.contains("Üç Ayların") -> return Bi("Üç aylarınız mübarek olsun; Rabbim bizi Ramazan'a ulaştırsın…", "Blessed sacred months; may God let us reach Ramadan…")
    }
    val occasion = GreetingOccasion.forToday(cal)
    if (occasion != null && occasion != GreetingOccasion.RAMAZAN && occasion != GreetingOccasion.CUMA) {
      return occasion.messages.first().body
    }
    if (ramadanDay != null) {
      return if (ramadanDay == 1) Bi("Hoş geldin on bir ayın sultanı; Ramazan'ınız mübarek olsun…", "Welcome, Sultan of eleven months; blessed Ramadan…")
      else Bi("Ramazan'ın $ramadanDay. günü; oruçlarınız ve dualarınız kabul olsun…", "Day $ramadanDay of Ramadan; may your fasts and prayers be accepted…")
    }
    if (occasion == GreetingOccasion.CUMA) {
      val m = occasion.messages
      return m[cal.get(Calendar.WEEK_OF_YEAR) % m.size].body
    }
    return null
  }
}
