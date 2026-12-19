package akinai.app1

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.SharedPreferences
import android.widget.RemoteViews
import es.antonborri.home_widget.HomeWidgetLaunchIntent
import es.antonborri.home_widget.HomeWidgetProvider

/** Deprem widget'ı: son deprem (büyüklük, yer, zaman) ve son 24 saat sayısı. Veri: lib/services/news_widget.dart. */
class QuakeWidgetProvider : HomeWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray, widgetData: SharedPreferences) {
        appWidgetIds.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.quake_widget).apply {
                setTextViewText(R.id.qw_mag, widgetData.getString("q_mag", null) ?: "–")
                setTextViewText(R.id.qw_place, widgetData.getString("q_place", null) ?: "Uygulamayı açınca güncellenir")
                setTextViewText(R.id.qw_meta, widgetData.getString("q_meta", null) ?: "")
                setOnClickPendingIntent(R.id.qw_root, HomeWidgetLaunchIntent.getActivity(context, MainActivity::class.java))
            }
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}
