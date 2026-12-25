package com.example.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.AppPreferences
import com.example.data.FarzVakit
import com.example.data.MercyBook
import com.example.data.MercyEvent
import com.example.data.PrayerTable
import com.example.data.PrayerTimeUtils
import java.util.Calendar

/** Vakit bildirimlerini ve hatırlatıcıları AlarmManager ile kurar; her tür için yalnız bir sonraki alarm kuruludur. */
object ReminderScheduler {

  enum class Type(val requestCode: Int, val label: String) {
    SAHUR(7101, "Sahur"), IFTAR(7102, "İftar"),
    // Vakit bildirimleri (Ayarlar > Namaz Vakitleri anahtarları)
    PRAYER_IMSAK(7201, "İmsak"), PRAYER_OGLE(7202, "Öğle"), PRAYER_IKINDI(7203, "İkindi"),
    PRAYER_AKSAM(7204, "Akşam"), PRAYER_YATSI(7205, "Yatsı"),
    // Ramazan boyunca her gün farklı faydalı oruç bilgisi
    FASTING_TIP(7301, "Oruç Bilgisi"),
    // Cuma namazı hatırlatıcısı ve Ramazan'da canlı iftar geri sayımı
    CUMA(7302, "Cuma"), IFTAR_LIVE(7303, "İftar Sayacı"),
    // Vaktinden önce hatırlatıcılar (Ayarlar'daki dakika çubukları)
    BEFORE_OGLE(7211, "Öğle"), BEFORE_IKINDI(7212, "İkindi"), BEFORE_YATSI(7213, "Yatsı"),
    // Günde bir manevi hatırlatma ve Pazartesi/Perşembe kaza-nafile orucu hatırlatması
    DAILY(7304, "Günün Hatırlatması"), KAZA_FAST(7305, "Kaza Orucu"),
    // Vakit Yoldaşı: kılınmadıysa vakit çıkmadan bir kez; Rahmet Defteri: yıl dönümü, kandil, arefe, perşembe akşamı
    LAST_SABAH(7221, "Sabah"), LAST_OGLE(7222, "Öğle"), LAST_IKINDI(7223, "İkindi"), LAST_AKSAM(7224, "Akşam"), LAST_YATSI(7225, "Yatsı"),
    MERCY(7306, "Rahmet Defteri"),
    // Bildirim sihirbazı: 1 dakika sonra arka plan testi
    TEST(7901, "Test")
  }

  const val EXTRA_TYPE = "reminder_type"
  const val EXTRA_TARGET_MILLIS = "reminder_target_millis"
  private const val FASTING_TIP_TIME = "13:00"

  /** Yıl dönümü sabah, kandil/arefe/perşembe akşam hatırlatılır. */
  private const val MERCY_DAY_TIME = "10:00"
  private const val MERCY_EVENING_TIME = "20:00"

  /** Vakit Yoldaşı bildiriminin vakti; değilse null. */
  fun companionVakit(type: Type): FarzVakit? = when (type) {
    Type.LAST_SABAH -> FarzVakit.SABAH
    Type.LAST_OGLE -> FarzVakit.OGLE
    Type.LAST_IKINDI -> FarzVakit.IKINDI
    Type.LAST_AKSAM -> FarzVakit.AKSAM
    Type.LAST_YATSI -> FarzVakit.YATSI
    else -> null
  }

  /** Kaza/nafile orucu hatırlatması bir önceki akşam gelir (niyet ve sahur için). */
  private const val KAZA_FAST_TIME = "19:30"

  /** Namaz vakitleri yüklendiğinde / konum ya da yöntem değiştiğinde çağrılır. */
  fun onPrayerTimesLoaded(context: Context) = rescheduleAll(context)

  /**
   * Bu tür bildirim şu an açık mı? "Tüm Vakit Bildirimleri" ana anahtarı kapalıysa hiçbiri gönderilmez
   * (sahur/iftar ön hatırlatıcıları dahil). Hem alarm kurulurken hem alarm çaldığında kontrol edilir;
   * böylece eski bir alarm kalmış olsa bile kapalı bildirim gösterilmez.
   */
  fun isEnabled(prefs: AppPreferences, type: Type): Boolean {
    if (type == Type.TEST) return true
    if (!prefs.notificationsEnabled) return false
    return when (type) {
      Type.SAHUR -> prefs.remindBeforeImsak
      Type.IFTAR -> prefs.remindBeforeIftar
      Type.PRAYER_IMSAK -> prefs.notifyImsak
      Type.PRAYER_OGLE -> prefs.notifyOgle
      Type.PRAYER_IKINDI -> prefs.notifyIkindi
      Type.PRAYER_AKSAM -> prefs.notifyIftar
      Type.PRAYER_YATSI -> prefs.notifyYatsi
      Type.FASTING_TIP -> true
      Type.CUMA -> prefs.notifyCuma
      Type.IFTAR_LIVE -> prefs.liveIftarCountdown
      Type.BEFORE_OGLE -> prefs.remindBeforeOgle
      Type.BEFORE_IKINDI -> prefs.remindBeforeIkindi
      Type.BEFORE_YATSI -> prefs.remindBeforeYatsi
      Type.DAILY -> prefs.dailyReminder
      Type.KAZA_FAST -> prefs.kazaReminderEnabled && prefs.kazaDebtCount > 0
      Type.LAST_SABAH, Type.LAST_OGLE, Type.LAST_IKINDI, Type.LAST_AKSAM, Type.LAST_YATSI -> companionVakit(type) in prefs.companionVakits
      Type.MERCY -> prefs.mercyReminder
      Type.TEST -> true
    }
  }

  /** Tür → (vakit sırası, kaç dakika önce). Sıra: 0 imsak … 5 yatsı. */
  private fun vakitTypes(p: AppPreferences) = listOf(
    Triple(Type.SAHUR, 0, p.remindBeforeImsakMinutes), Triple(Type.IFTAR, 4, p.remindBeforeIftarMinutes),
    Triple(Type.PRAYER_IMSAK, 0, 0), Triple(Type.PRAYER_OGLE, 2, 0), Triple(Type.PRAYER_IKINDI, 3, 0),
    Triple(Type.PRAYER_AKSAM, 4, 0), Triple(Type.PRAYER_YATSI, 5, 0),
    Triple(Type.BEFORE_OGLE, 2, p.remindBeforeOgleMinutes), Triple(Type.BEFORE_IKINDI, 3, p.remindBeforeIkindiMinutes),
    Triple(Type.BEFORE_YATSI, 5, p.remindBeforeYatsiMinutes),
    Triple(Type.IFTAR_LIVE, 4, 60), // iftardan 60 dk önce canlı geri sayım (yalnız oruç günlerinde gösterilir)
  )

  /** Bir bildirimin çalacağı an ve içinde yazacak hedef vakit. */
  data class Next(val triggerAt: Long, val target: Long)

  private fun at(day: Calendar, hhmm: String): Long {
    val m = PrayerTimeUtils.parseTimeToMinutes(hhmm)
    return (day.clone() as Calendar).apply {
      set(Calendar.HOUR_OF_DAY, m / 60); set(Calendar.MINUTE, m % 60); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
  }

  /**
   * [now]'dan sonraki ilk bildirim. Her günün saati o günün kendi tablosundan okunur ([PrayerTable]);
   * "bugünün saatini yarına kopyalama" yalnız hiçbir kaynak yoksa yapılır.
   * Vakte saniyeler kalmışken yeniden kurulursa bugünkü alarm KORUNUR (eskiden 30 sn kala yarına atılıyordu).
   */
  internal fun next(context: Context, p: AppPreferences, type: Type, now: Long = System.currentTimeMillis()): Next? {
    val day = Calendar.getInstance().apply { timeInMillis = now }
    val vakit = vakitTypes(p).firstOrNull { it.first == type }
    val companion = companionVakit(type)
    repeat(9) {
      if (companion != null) {
        val n = companionAt(context, p, day, companion)
        if (n != null && n.triggerAt > now) return n
        day.add(Calendar.DAY_OF_MONTH, 1)
        return@repeat
      }
      val target: Long? = when {
        vakit != null -> vakitOf(context, p, day, vakit.second)?.let { at(day, it) }
        type == Type.CUMA -> if (day.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) vakitOf(context, p, day, 2)?.let { at(day, it) } else null
        type == Type.FASTING_TIP -> at(day, FASTING_TIP_TIME)
        type == Type.DAILY -> dailyAt(context, p, day)
        type == Type.MERCY -> mercyAt(context, p, day)
        type == Type.KAZA_FAST -> if (day.get(Calendar.DAY_OF_WEEK) in setOf(Calendar.SUNDAY, Calendar.WEDNESDAY)) at(day, KAZA_FAST_TIME) else null
        else -> null
      }
      if (target != null) {
        val before = when { vakit != null -> vakit.third; type == Type.CUMA -> p.cumaMinutesBefore; else -> 0 }
        val trigger = target - before * 60_000L
        if (trigger > now) return Next(trigger, target)
      }
      day.add(Calendar.DAY_OF_MONTH, 1)
    }
    return null
  }

  /** Seçilen saat yatsı ezanına denk geliyorsa (ilkbahar/sonbahar) iki bildirim üst üste gelmesin: yatsıdan yarım saat sonra. */
  private fun dailyAt(context: Context, p: AppPreferences, day: Calendar): Long {
    val t = at(day, p.dailyReminderTime)
    val yatsi = vakitOf(context, p, day, 5)?.let { at(day, it) } ?: return t
    return if (kotlin.math.abs(t - yatsi) < 15 * 60_000L) yatsi + 30 * 60_000L else t
  }

  /** Vaktin çıkmasına az kala; [Next.target] vaktin sonu. Yatsı imsaka kadar sürer: iki saat sonra ama en geç 23:30. */
  private fun companionAt(context: Context, p: AppPreferences, day: Calendar, v: FarzVakit): Next? {
    fun t(i: Int) = vakitOf(context, p, day, i)?.let { at(day, it) }
    fun before(end: Long?, minutes: Int) = end?.let { Next(it - minutes * 60_000L, it) }
    return when (v) {
      FarzVakit.SABAH -> before(t(1), 40)
      FarzVakit.OGLE -> before(t(3), 45)
      FarzVakit.IKINDI -> before(t(4), 45)
      FarzVakit.AKSAM -> before(t(5), 30)
      FarzVakit.YATSI -> t(5)?.let { s -> maxOf(s + 20 * 60_000L, minOf(s + 120 * 60_000L, at(day, "23:30"))).let { Next(it, it) } }
    }
  }

  /** O gün anılacak biri varsa hatırlatma anı; akşam ya da yatsı ezanıyla üst üste gelirse yarım saat sonra. */
  private fun mercyAt(context: Context, p: AppPreferences, day: Calendar): Long? {
    val e = MercyBook.eventFor(context, day, p.mercyThursday) ?: return null
    if (e.kind == MercyEvent.Kind.ANNIVERSARY) return at(day, MERCY_DAY_TIME)
    var t = at(day, MERCY_EVENING_TIME)
    for (i in 4..5) {
      val ezan = vakitOf(context, p, day, i)?.let { at(day, it) } ?: continue
      if (kotlin.math.abs(t - ezan) < 15 * 60_000L) t = ezan + 30 * 60_000L
    }
    return t
  }

  private fun vakitOf(context: Context, p: AppPreferences, day: Calendar, index: Int): String? {
    if (p.province.isBlank()) return null // konum seçilmedi: uydurma saatte bildirim gönderme
    runCatching { PrayerTable.day(context, p, day) }.getOrNull()?.let { return it.times[index] }
    return listOf(p.lastImsak, p.lastGunes, p.lastOgle, p.lastIkindi, p.lastAksam, p.lastYatsi)[index]
  }

  fun rescheduleAll(context: Context) {
    val prefs = AppPreferences(context)
    // Uygulama günlerce açılmasa da widget'lar ve yedek saatler bugünün tablosundan tazelenir
    runCatching { PrayerTable.day(context, prefs, Calendar.getInstance()) }.getOrNull()?.times?.let { t ->
      prefs.lastImsak = t[0]; prefs.lastGunes = t[1]; prefs.lastOgle = t[2]
      prefs.lastIkindi = t[3]; prefs.lastAksam = t[4]; prefs.lastYatsi = t[5]
    }
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val now = System.currentTimeMillis()
    for (type in Type.values()) {
      if (type == Type.TEST) continue
      val next = if (isEnabled(prefs, type)) next(context, prefs, type, now) else null
      if (next == null) { alarmManager.cancel(pendingIntent(context, type, 0L)); continue }
      val pi = pendingIntent(context, type, next.target)
      when (type) {
        // Saati kritik olmayanlar: uyku modunda da gelir, ezan alarmlarının önceliğini kullanmaz
        Type.FASTING_TIP, Type.DAILY, Type.KAZA_FAST, Type.MERCY,
        Type.LAST_SABAH, Type.LAST_OGLE, Type.LAST_IKINDI, Type.LAST_AKSAM, Type.LAST_YATSI -> alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.triggerAt, pi)
        else -> setPrecise(context, alarmManager, next.triggerAt, pi)
      }
    }
    // Ana ekran widget'larını da güncel tut
    com.example.widget.WidgetUpdater.updateAll(context)
  }

  /** Ezanın dakikasında gelebilmesi için gereken izin var mı (Android 12+; 14'ten itibaren varsayılan KAPALI). */
  fun canBeExact(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
    (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()

  /**
   * Dakikası dakikasına alarm: setAlarmClock() Doze (uyku) modundan ve "9 dakikada bir" kotasından
   * muaftır, cihazı uyandırır. Ezan ve sahur/iftar hatırlatıcıları bununla kurulur.
   * Tam zamanlı alarm izni yoksa en iyi ihtimalle setAndAllowWhileIdle'a düşer.
   */
  private fun setPrecise(context: Context, alarmManager: AlarmManager, triggerAt: Long, pi: PendingIntent) {
    val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
    try {
      if (canExact) {
        val show = PendingIntent.getActivity(
          context, 7999,
          Intent(context, com.example.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, show), pi)
      } else {
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
      }
    } catch (e: SecurityException) {
      alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
    }
  }

  /** Bildirim sihirbazı: 1 dakika sonra arka planda test bildirimi. */
  fun scheduleTest(context: Context) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val at = System.currentTimeMillis() + 60_000L
    setPrecise(context, alarmManager, at, pendingIntent(context, Type.TEST, at))
  }

  private fun pendingIntent(context: Context, type: Type, targetMillis: Long): PendingIntent {
    val intent = Intent(context, ReminderReceiver::class.java).apply {
      action = "com.example.reminder.${type.name}"
      putExtra(EXTRA_TYPE, type.name)
      putExtra(EXTRA_TARGET_MILLIS, targetMillis)
    }
    return PendingIntent.getBroadcast(
      context, type.requestCode, intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
  }
}
