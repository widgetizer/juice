package com.juice.battery.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.juice.battery.MainActivity
import com.juice.battery.R
import com.juice.battery.prefs.JuicePreferencesStore
import com.juice.battery.sensors.BatteryService
import com.juice.battery.sensors.ChargingState

class JuiceWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        ChargingMonitorJobService.schedule(context)
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_POWER_CONNECTED -> requestUpdate(context)
            Intent.ACTION_POWER_DISCONNECTED -> requestUpdate(context, forceUnplugged = true)
            Intent.ACTION_BATTERY_LOW,
            Intent.ACTION_BATTERY_OKAY -> requestUpdate(context)
        }
    }

    companion object {
        fun requestUpdate(context: Context, forceUnplugged: Boolean = false) {
            ChargingMonitorJobService.schedule(context)
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, JuiceWidgetProvider::class.java))
            for (id in ids) {
                updateWidget(context, manager, id, forceUnplugged)
            }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int,
            forceUnplugged: Boolean = false
        ) {
            val prefs = JuicePreferencesStore(context).load()
            val rawSnap = BatteryService.readCurrent(context)
            val snap = if (forceUnplugged) {
                rawSnap.copy(chargingState = ChargingState.UNPLUGGED)
            } else {
                rawSnap
            }

            val views = RemoteViews(context.packageName, R.layout.widget_juice)
            val vesselBmp = JuiceWidgetRenderer.renderHorizontalVessel(
                widthPx = 320,
                heightPx = 128,
                fillFraction = snap.level,
                liquidColorArgb = prefs.liquidColorArgb
            )
            views.setImageViewBitmap(R.id.widget_vessel_image, vesselBmp)

            val label = if (snap.chargingState.isActivelyCharging) {
                "⚡ ${snap.percentageInt}%"
            } else {
                "${snap.percentageInt}%"
            }
            views.setTextViewText(R.id.widget_percent_text, label)

            val launchIntent = Intent(context, MainActivity::class.java)
            val pending = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)

            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
