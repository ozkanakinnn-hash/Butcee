package akinai.app1

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.SharedPreferences
import android.widget.RemoteViews
import es.antonborri.home_widget.HomeWidgetLaunchIntent
import es.antonborri.home_widget.HomeWidgetProvider

/** Piyasa widget'ı: dolar, euro, gram altın ve günlük değişim. Veri: lib/services/news_widget.dart. */
class MarketWidgetProvider : HomeWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray, widgetData: SharedPreferences) {
        appWidgetIds.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.market_widget).apply {
                setTextViewText(R.id.mw_usd, widgetData.getString("m_usd", null) ?: "Uygulamayı açınca güncellenir")
                setTextViewText(R.id.mw_eur, widgetData.getString("m_eur", null) ?: "")
                setTextViewText(R.id.mw_gold, widgetData.getString("m_gold", null) ?: "")
                setTextViewText(R.id.mw_time, widgetData.getString("m_time", null) ?: "")
                setOnClickPendingIntent(R.id.mw_root, HomeWidgetLaunchIntent.getActivity(context, MainActivity::class.java))
            }
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}
