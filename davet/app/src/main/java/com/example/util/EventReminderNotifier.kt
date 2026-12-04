package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.BudgetConfig
import com.example.data.model.DavetimEvent
import com.example.data.model.ExpenseItem
import com.example.data.model.Guest
import com.example.data.model.MemoryItem
import com.example.data.model.PrepTask
import com.example.data.model.RsvpStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class EventReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val eventId = intent.getStringExtra(EventReminderNotifier.EXTRA_EVENT_ID).orEmpty()
        val title = intent.getStringExtra(EventReminderNotifier.EXTRA_TITLE)
            ?: "Yaklaşan Davetim Etkinliği"
        val body = intent.getStringExtra(EventReminderNotifier.EXTRA_BODY)
            ?: "Etkinliğiniz yaklaşıyor. Misafir katılım durumunu kontrol edin."
        EventReminderNotifier.postNotification(
            context = context,
            notificationId = eventId.hashCode().let { if (it == 0) 2026 else abs(it) },
            title = title,
            body = body
        )
    }
}

object EventReminderNotifier {

    const val CHANNEL_ID = "davetim_event_reminders"
    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"

    private const val PREFS_NAME = "davetim_reminders_prefs"
    private const val KEY_AUTO_ENABLED = "auto_reminders_enabled"
    private const val KEY_LEAD_DAYS = "reminder_lead_days"
    private const val KEY_LAST_NOTIFIED_PREFIX = "last_notified_day_"
    private const val DAY_MS = 86_400_000L

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Yaklaşan Etkinlik & Misafir Bildirimleri",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Davet tarihi yaklaşan organizasyonlar ve Firestore misafir katılım özetleri"
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isAutoReminderEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_ENABLED, false)
    }

    fun setAutoReminderEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_ENABLED, enabled)
            .apply()
    }

    fun getReminderLeadDays(context: Context): Long {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getLong(KEY_LEAD_DAYS, 3L)
            .coerceIn(1L, 14L)
    }

    fun setReminderLeadDays(context: Context, leadDays: Long) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LEAD_DAYS, leadDays.coerceIn(1L, 14L))
            .apply()
    }

    fun computeCalendarDaysUntil(eventDateMillis: Long): Long? {
        if (eventDateMillis <= 0L) return null
        val todayStart = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val eventStart = Calendar.getInstance().apply {
            timeInMillis = eventDateMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return TimeUnit.MILLISECONDS.toDays(eventStart - todayStart)
    }

    fun buildEventGuestNotificationCopy(
        event: DavetimEvent,
        guests: List<Guest>
    ): Pair<String, String> {
        val daysLeft = computeCalendarDaysUntil(event.eventDateMillis)
        val attendingHeads = guests
            .filter { it.rsvpStatus == RsvpStatus.ATTENDING.name }
            .sumOf { it.partySize }
        val pendingCount = guests.count { it.rsvpStatus == RsvpStatus.PENDING.name }
        val declinedCount = guests.count { it.rsvpStatus == RsvpStatus.DECLINED.name }

        val title = when {
            daysLeft == null -> "Davetim Özeti: ${event.hostNames}"
            daysLeft < 0L -> "Etkinlik Hatırlatması: ${event.hostNames}"
            daysLeft == 0L -> "Bugün Büyük Gün: ${event.hostNames}"
            daysLeft == 1L -> "Yarın Etkinlik Var: ${event.hostNames}"
            else -> "$daysLeft Gün Kaldı: ${event.hostNames}"
        }

        val guestSummary = if (guests.isEmpty()) {
            "Henüz misafir kaydı eklenmedi. Misafir listenizi oluşturmaya başlayabilirsiniz."
        } else {
            "Firestore Misafir Özeti (${guests.size} kayıt): $attendingHeads kişi katılıyor, $pendingCount yanıt bekliyor, $declinedCount katılmıyor."
        }

        val body = "${event.title} • ${event.eventDate} (${event.startTime}) — ${event.venueName}\n$guestSummary"
        return title to body
    }

    fun sendApproachingEventNotification(
        context: Context,
        event: DavetimEvent,
        guests: List<Guest>
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        val (title, body) = buildEventGuestNotificationCopy(event, guests)
        val notifId = event.id.hashCode().let { if (it == 0) 2026 else abs(it) }
        return postNotification(context, notifId, title, body)
    }

    @SuppressLint("MissingPermission")
    fun postNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    /**
     * Schedules a local inexact reminder alarm (Google Play Policy compliant —
     * no SCHEDULE_EXACT_ALARM required) for [leadDays] before [event.eventDateMillis].
     * Returns the scheduled trigger time in millis, or null if the event date is not in the future.
     */
    fun scheduleApproachingEventReminder(
        context: Context,
        event: DavetimEvent,
        guests: List<Guest>,
        leadDays: Long
    ): Long? {
        if (event.eventDateMillis <= 0L) return null
        ensureChannel(context)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return null
        val (title, body) = buildEventGuestNotificationCopy(event, guests)
        val requestCode = event.id.hashCode().let { if (it == 0) 3030 else abs(it) }

        val receiverIntent = Intent(context, EventReminderReceiver::class.java).apply {
            putExtra(EXTRA_EVENT_ID, event.id)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_BODY, body)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            receiverIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val now = System.currentTimeMillis()
        val desiredTrigger = Calendar.getInstance().apply {
            timeInMillis = event.eventDateMillis - (leadDays.coerceIn(1L, 14L) * DAY_MS)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val triggerAtMillis = when {
            desiredTrigger > now -> desiredTrigger
            event.eventDateMillis + DAY_MS >= now -> now + 10_000L
            else -> return null
        }

        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )
        return triggerAtMillis
    }

    fun cancelScheduledReminder(context: Context, eventId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val requestCode = eventId.hashCode().let { if (it == 0) 3030 else abs(it) }
        val intent = Intent(context, EventReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    fun syncApproachingReminderIfEnabled(
        context: Context,
        event: DavetimEvent?,
        guests: List<Guest>
    ) {
        if (event == null || !isAutoReminderEnabled(context) || !hasNotificationPermission(context)) {
            return
        }
        val leadDays = getReminderLeadDays(context)
        val daysLeft = computeCalendarDaysUntil(event.eventDateMillis) ?: return

        if (daysLeft in 0L..leadDays) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val eventNotifKey = "$KEY_LAST_NOTIFIED_PREFIX${event.id}"
            if (prefs.getString(eventNotifKey, null) != todayKey) {
                if (sendApproachingEventNotification(context, event, guests)) {
                    prefs.edit().putString(eventNotifKey, todayKey).apply()
                }
            }
        } else if (daysLeft > leadDays) {
            scheduleApproachingEventReminder(context, event, guests, leadDays)
        }
    }

    fun syncSmartAutomationNotifications(
        context: Context,
        event: DavetimEvent?,
        guests: List<Guest>,
        tasks: List<PrepTask>,
        budgetConfig: BudgetConfig?,
        expenses: List<ExpenseItem>,
        memories: List<MemoryItem>
    ) {
        if (event == null || !isAutoReminderEnabled(context) || !hasNotificationPermission(context)) {
            return
        }
        val store = SharedPrefsNotificationStateStore(context)
        val alerts = NotificationAutomationEngine.evaluateAlerts(
            event = event,
            guests = guests,
            tasks = tasks,
            budgetConfig = budgetConfig,
            expenses = expenses,
            memories = memories
        )
        val now = System.currentTimeMillis()
        val triggerable = NotificationAutomationEngine.filterTriggerablePushAlerts(
            alerts = alerts,
            store = store,
            nowMillis = now
        )
        if (triggerable.isEmpty()) return

        val topAlert = triggerable.first()
        val notifId = topAlert.id.hashCode().let { if (it == 0) 4040 else abs(it) }
        if (postNotification(context, notifId, topAlert.title, topAlert.message)) {
            NotificationAutomationEngine.markAlertsTriggered(triggerable, store, now)
        }
    }
}
