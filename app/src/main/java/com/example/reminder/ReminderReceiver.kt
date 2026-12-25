package com.example.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AppPreferences
import com.example.data.DayKey
import com.example.data.FarzVakit
import com.example.data.PrayerTable
import com.example.data.RamadanCalendar
import com.example.i18n.AppLanguage
import com.example.i18n.tx
import com.example.reminder.ReminderScheduler.Type
import com.example.util.NotificationHelper
import java.util.Calendar
import java.util.Locale

/** Alarm çaldığında bildirimi gösterir ve bir sonrakini kurar. */
class ReminderReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    val prefs = AppPreferences(context)
    AppLanguage.current = prefs.language
    val type = runCatching { Type.valueOf(intent.getStringExtra(ReminderScheduler.EXTRA_TYPE) ?: "") }.getOrNull()
    val targetMillis = intent.getLongExtra(ReminderScheduler.EXTRA_TARGET_MILLIS, 0L)

    // Kullanıcı bu bildirimi kapattıysa (eski bir alarm kalmış olsa bile) hiçbir şey gösterme
    if (type != null && targetMillis > 0L && ReminderScheduler.isEnabled(prefs, type)) {
      show(context, prefs, type, targetMillis)
    }

    // Bir sonraki alarmları kur; vakit tablosu bitmek üzereyse uygulama açılmasa da arka planda yenile
    ReminderScheduler.rescheduleAll(context)
    refreshTableInBackground(context, this)
  }

  private fun show(context: Context, prefs: AppPreferences, type: Type, targetMillis: Long) {
    val targetDay = Calendar.getInstance().apply { timeInMillis = targetMillis }
    val dayKey = RamadanCalendar.dateKey(targetDay)
    val isFastingDay = RamadanCalendar.isRamadanDay(dayKey) || prefs.getFastingDates().contains(dayKey)
    val time = String.format(Locale.ROOT, "%02d:%02d", targetDay.get(Calendar.HOUR_OF_DAY), targetDay.get(Calendar.MINUTE))
    val place = listOf(prefs.province, prefs.district).filter { it.isNotBlank() }.joinToString(" / ")
    val id = type.requestCode
    val now = System.currentTimeMillis()
    // "15 dakika kaldı" bildirimi telefon uyuduğu için vakitten sonra gelirse yanlış olur; hiç gösterme
    fun late() = now > targetMillis

    when (type) {
      Type.TEST -> NotificationHelper.sendEzanNotification(context,
        tx("Arka plan testi başarılı", "Background test successful"),
        tx("Ezan ve hatırlatıcılar bu telefonda vaktinde gelecek.", "Adhan and reminders will arrive on time on this phone."), id)

      Type.FASTING_TIP -> RamadanCalendar.dayOfRamadan(targetDay)?.let { day ->
        NotificationHelper.sendNotification(context,
          tx("Ramazan'ın $day. Günü • Günün Bilgisi", "Ramadan Day $day • Daily Tip"),
          com.example.data.FastingKnowledge.tipForDay(day).text, notificationId = id)
      }

      Type.CUMA -> if (!late()) NotificationHelper.sendNotification(context,
        tx("Cuma namazı • $time", "Friday prayer • $time"), CumaMessages.random(AppLanguage.isEnglish), notificationId = id)

      Type.IFTAR_LIVE -> if (isFastingDay) NotificationHelper.sendLiveCountdown(context,
        title = tx("İftara kalan süre", "Time until iftar"),
        message = "${prefs.province} • ${tx("İftar", "Iftar")} $time", targetMillis = targetMillis, notificationId = id)

      // Kıldıysa hiç gelmez; telefon uyuyup vakit çıktıktan sonra gelirse de gösterilmez
      Type.LAST_SABAH, Type.LAST_OGLE, Type.LAST_IKINDI, Type.LAST_AKSAM, Type.LAST_YATSI -> ReminderScheduler.companionVakit(type)?.let { v ->
        val key = DayKey.of(targetDay)
        if ((v == FarzVakit.YATSI || !late()) && !com.example.data.PrayerLog.isPrayed(context, v, key))
          SoftNotifications.companion(context, v, key, minutesLeft(targetMillis, now), id)
      }

      Type.MERCY -> com.example.data.MercyBook.eventFor(context, targetDay, prefs.mercyThursday)?.let { e ->
        val (title, message) = com.example.data.MercyBook.text(e, targetDay)
        SoftNotifications.mercy(context, title, message, id)
      }

      // Günde en çok bir kez, yalnız uygulama o gün hiç açılmadıysa ve o akşam Rahmet Defteri bildirimi gelmediyse
      Type.DAILY -> if (prefs.lastOpenDay != DayKey.today() && !(prefs.mercyReminder && com.example.data.MercyBook.eventFor(context, targetDay, prefs.mercyThursday) != null)) {
        val kissa = if (com.example.data.KissaStore.isStoryDay(targetDay)) com.example.data.KissaStore.today(context) else null
        if (kissa != null) NotificationHelper.sendDailyReminder(context, kissa.text.title, kissa.text.hook, id, kissaId = kissa.id)
        else {
          val (title, message) = DailyReminderMessages.forDay(AppLanguage.isEnglish, targetDay)
          NotificationHelper.sendDailyReminder(context, title, message, id)
        }
      }

      Type.KAZA_FAST -> {
        val monday = targetDay.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
        // Ramazan'da ve oruç tutulması mekruh bayram günlerinde hatırlatma yapılmaz
        val tomorrow = (targetDay.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
        if (!RamadanCalendar.isRamadanDay(RamadanCalendar.dateKey(tomorrow)) && com.example.data.FestivalCalendar.today(prefs, tomorrow) == null)
          NotificationHelper.sendNotification(context,
            if (monday) tx("Yarın Pazartesi", "Tomorrow is Monday") else tx("Yarın Perşembe", "Tomorrow is Thursday"),
            tx("Kaza orucu için güzel bir gün. Kalan kaza orucun: ${prefs.kazaDebtCount}.",
              "A good day for a make-up fast. Fasts left: ${prefs.kazaDebtCount}."), notificationId = id)
      }

      Type.PRAYER_IMSAK, Type.PRAYER_OGLE, Type.PRAYER_IKINDI, Type.PRAYER_AKSAM, Type.PRAYER_YATSI -> {
        val farz = farz(type)
        val name = if (AppLanguage.isEnglish) farz.kaza.en else type.label
        val (title, message) = when {
          type == Type.PRAYER_AKSAM && isFastingDay ->
            tx("Akşam Ezanı • İftar Vakti", "Maghrib • Iftar time") to
              tx("$place için iftar vakti ($time). Allah orucunuzu kabul etsin!", "Iftar time in $place ($time). May Allah accept your fast!")
          type == Type.PRAYER_IMSAK ->
            tx("İmsak Vakti", "Imsak (Fajr) time") to tx("$place için imsak vakti ($time).", "Imsak in $place ($time).")
          else -> tx("$name Ezanı", "$name time") to
            tx("$place için ${type.label.lowercase(TR)} namazı vakti girdi ($time).", "It is time for $name in $place ($time).")
        }
        val mark = farz to DayKey.of(targetDay)
        // İzin yokken telefon alarmı geciktirebilir: vakitten çok sonra ezan okutmak yerine sessizce bilgi ver
        if (now - targetMillis > LATE_MS) NotificationHelper.sendNotification(context, title, message, notificationId = id)
        else NotificationHelper.sendEzanNotification(context, title, message, notificationId = id, kildim = mark)
      }

      Type.BEFORE_OGLE, Type.BEFORE_IKINDI, Type.BEFORE_YATSI -> if (!late()) {
        val vakit = when (type) { Type.BEFORE_OGLE -> FarzVakit.OGLE; Type.BEFORE_IKINDI -> FarzVakit.IKINDI; else -> FarzVakit.YATSI }
        beforePrayer(context, vakit.kaza.en, type.label, minutesLeft(targetMillis, now), time, id)
      }

      // Oruç gününde sahur/iftar mesajı; diğer günlerde kullanıcı özellikle açtıysa vakit hatırlatması
      Type.SAHUR -> if (!late()) {
        val min = minutesLeft(targetMillis, now)
        if (isFastingDay) NotificationHelper.sendDavulNotification(context,
          tx("Sahura $min dakika kaldı", "$min minutes until imsak"),
          if (AppLanguage.isEnglish) "Time for suhoor. May your fast be easy and accepted." else MotivationMessages.randomSahur(), notificationId = id)
        else beforePrayer(context, "Imsak", "İmsak", min, time, id)
      }
      Type.IFTAR -> if (!late()) {
        val min = minutesLeft(targetMillis, now)
        if (isFastingDay) NotificationHelper.sendNotification(context,
          tx("İftara $min dakika kaldı", "$min minutes until iftar"),
          if (AppLanguage.isEnglish) "Almost there. A good moment to make dua." else MotivationMessages.randomIftar(), notificationId = id)
        else if (prefs.remindBeforeAksamChosen) beforePrayer(context, "Maghrib", "Akşam", min, time, id)
      }
    }
  }

  private fun beforePrayer(context: Context, en: String, tr: String, min: Int, time: String, id: Int) =
    NotificationHelper.sendNotification(context, tx("$tr vaktine $min dakika kaldı", "$min minutes until $en"),
      tx("$tr vakti $time. Hazırlanmak için güzel bir zaman.", "$en is at $time. A good time to get ready."), notificationId = id)

  private fun minutesLeft(target: Long, now: Long) = ((target - now + 30_000L) / 60_000L).toInt().coerceAtLeast(1)

  /** İmsak bildirimi sabah namazının vaktini başlatır; hepsinde "Kıldım" düğmesi vardır. */
  private fun farz(type: Type) = when (type) {
    Type.PRAYER_IMSAK -> FarzVakit.SABAH
    Type.PRAYER_OGLE -> FarzVakit.OGLE
    Type.PRAYER_IKINDI -> FarzVakit.IKINDI
    Type.PRAYER_AKSAM -> FarzVakit.AKSAM
    else -> FarzVakit.YATSI
  }

  companion object {
    private val TR = Locale.forLanguageTag("tr")
    const val LATE_MS = 20 * 60_000L

    /** Tablo önümüzdeki haftayı kapsamıyorsa indirir ve alarmları yeni saatlerle kurar (en çok 3 saatte bir dener). */
    internal fun refreshTableInBackground(context: Context, receiver: BroadcastReceiver) {
      val app = context.applicationContext
      val prefs = AppPreferences(app)
      if (!prefs.notificationsEnabled) return
      val stories = prefs.dailyReminder && com.example.data.KissaStore.refreshDue(app)
      if (!stories && !PrayerTable.needsRefresh(app, prefs)) return
      val pending = runCatching { receiver.goAsync() }.getOrNull()
      Thread {
        try {
          if (PrayerTable.refreshIfNeeded(app, prefs)) ReminderScheduler.rescheduleAll(app)
          if (stories) com.example.data.KissaStore.refresh(app)
        } catch (_: Exception) {
        } finally { runCatching { pending?.finish() } }
      }.start()
    }
  }
}

/** Cihaz yeniden başladığında, saat/saat dilimi değiştiğinde veya uygulama güncellendiğinde alarmları yeniden kurar. */
class ReminderBootReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    // Yalnızca sistem olayları kabul edilir (dışarıdan gelen başka eylemler yok sayılır)
    when (intent.action) {
      Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
      Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
      "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" -> {
        ReminderScheduler.rescheduleAll(context)
        ReminderReceiver.refreshTableInBackground(context, this)
      }
    }
  }
}
