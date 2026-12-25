package com.example.reminder

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.FarzVakit
import com.example.i18n.tx
import com.example.widget.PrayerMarkReceiver

/** Vakit Yoldaşı ve Rahmet Defteri bildirimleri: ezan sesi çalmaz, her biri telefon ayarından ayrı kapatılabilir. */
object SoftNotifications {
  private const val COMPANION = "vakit_yoldasi_v1"
  private const val MERCY = "rahmet_defteri_v1"

  private fun channel(c: Context, id: String, name: String) {
    if (Build.VERSION.SDK_INT >= 26) (c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
      .createNotificationChannel(NotificationChannel(id, name, NotificationManager.IMPORTANCE_DEFAULT))
  }

  private fun open(c: Context, requestCode: Int, screen: String?): PendingIntent {
    val i = Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    if (screen != null) i.putExtra(MainActivity.EXTRA_OPEN, screen)
    return PendingIntent.getActivity(c, requestCode, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  }

  private fun builder(c: Context, channel: String, title: String, message: String) = NotificationCompat.Builder(c, channel)
    .setSmallIcon(R.drawable.ic_stat_mosque).setContentTitle(title).setContentText(message)
    .setStyle(NotificationCompat.BigTextStyle().bigText(message))
    .setPriority(NotificationCompat.PRIORITY_DEFAULT).setCategory(NotificationCompat.CATEGORY_REMINDER).setAutoCancel(true)

  private fun notify(c: Context, id: Int, b: NotificationCompat.Builder) {
    try { NotificationManagerCompat.from(c).notify(id, b.build()) } catch (_: SecurityException) { }
  }

  fun companion(c: Context, v: FarzVakit, day: String, minutesLeft: Int, id: Int) {
    channel(c, COMPANION, tx("Vakit Yoldaşı", "Prayer companion"))
    val (title, message) = if (v == FarzVakit.YATSI) tx("Yatsı namazını kıldın mı?", "Have you prayed Isha?") to tx("Uyumadan önce kılmak için güzel bir vakit. Kıldıysan işaretle.", "A good time to pray before you sleep. If you already have, mark it.")
    else tx("${v.title} vakti çıkmadan", "Before ${v.title} ends") to tx("$minutesLeft dakika var. Kıldıysan işaretle.", "$minutesLeft minutes left. If you have prayed, mark it.")
    val mark = Intent(c, PrayerMarkReceiver::class.java)
      .putExtra(PrayerMarkReceiver.EXTRA_VAKIT, v.name).putExtra(PrayerMarkReceiver.EXTRA_DAY, day).putExtra(PrayerMarkReceiver.EXTRA_NOTIFICATION_ID, id)
    val pi = PendingIntent.getBroadcast(c, 7520 + v.ordinal, mark, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    notify(c, id, builder(c, COMPANION, title, message).setContentIntent(open(c, id, null))
      .addAction(R.drawable.ic_stat_mosque, tx("✓ Kıldım", "✓ Prayed"), pi))
  }

  /** Kilit ekranında yakınların adı görünmez (telefonun "hassas içeriği gizle" ayarı açıksa). */
  fun mercy(c: Context, title: String, message: String, id: Int) {
    channel(c, MERCY, tx("Rahmet Defteri", "Book of Mercy"))
    notify(c, id, builder(c, MERCY, title, message).setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
      .setContentIntent(open(c, id, MainActivity.OPEN_MERCY)))
  }
}
