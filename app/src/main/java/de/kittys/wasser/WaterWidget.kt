// Version 0.2.0
package de.kittys.wasser

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.time.LocalDate

/** Home-Screen-Widget: zeigt den Tagesstand und hat einen +250-ml-Knopf. */
class WaterWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { updateOne(context, manager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_ADD) {
            WaterStore(context).addMl(LocalDate.now(), 250)
            refreshAll(context)
        }
    }

    companion object {
        const val ACTION_ADD = "de.kittys.wasser.WIDGET_ADD"

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, WaterWidget::class.java))
            ids.forEach { updateOne(context, manager, it) }
        }

        private fun updateOne(context: Context, manager: AppWidgetManager, id: Int) {
            val store = WaterStore(context)
            val today = LocalDate.now()
            val views = RemoteViews(context.packageName, R.layout.widget_water)
            views.setTextViewText(
                R.id.widget_text,
                "${store.day(today).ml} / ${store.goalMl(today)} ml"
            )

            val intent = Intent(context, WaterWidget::class.java).setAction(ACTION_ADD)
            val pending = PendingIntent.getBroadcast(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_button, pending)
            manager.updateAppWidget(id, views)
        }
    }
}
// Version 0.2.0
