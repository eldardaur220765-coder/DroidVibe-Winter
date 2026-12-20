package dev.droidvibe.winter

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.RemoteViews
import androidx.core.content.ContextCompat

class SnowWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetRenderer.updateCompact(context, manager, ids)
    }
}

class WinterWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetRenderer.updateWide(context, manager, ids)
    }
}

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != WidgetRenderer.ACTION_TOGGLE) return
        val key = intent.getStringExtra(WidgetRenderer.EXTRA_KEY) ?: return
        val current = WinterPrefs.load(context)
        val next = when (key) {
            "snow" -> current.copy(snowEnabled = !current.snowEnabled)
            "frost" -> current.copy(frostEnabled = !current.frostEnabled)
            "accumulation" -> current.copy(accumulationEnabled = !current.accumulationEnabled)
            else -> current
        }
        WinterPrefs.save(context, next)

        if (WinterPrefs.hasAnyEffect(context) && Settings.canDrawOverlays(context)) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, WinterOverlayService::class.java).setAction(WinterOverlayService.ACTION_SYNC)
            )
        } else if (!WinterPrefs.hasAnyEffect(context)) {
            context.stopService(Intent(context, WinterOverlayService::class.java))
        } else {
            val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(open)
        }
        WidgetRenderer.updateAll(context)
    }
}

object WidgetRenderer {
    const val ACTION_TOGGLE = "dev.droidvibe.winter.widget.TOGGLE"
    const val EXTRA_KEY = "effect_key"

    fun updateAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val compact = manager.getAppWidgetIds(ComponentName(context, SnowWidgetProvider::class.java))
        val wide = manager.getAppWidgetIds(ComponentName(context, WinterWidgetProvider::class.java))
        updateCompact(context, manager, compact)
        updateWide(context, manager, wide)
    }

    fun updateCompact(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val s = WinterPrefs.load(context)
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_snow)
            views.setTextViewText(R.id.widget_snow_state, if (s.snowEnabled) "Снегопад активен" else "Снег выключен")
            views.setTextViewText(R.id.widget_snow_value, "❄  ${s.snowDensity.toInt()}%")
            views.setTextViewText(R.id.widget_snow_toggle, if (s.snowEnabled) "ON" else "OFF")
            views.setOnClickPendingIntent(R.id.widget_snow_toggle, toggleIntent(context, "snow", 101))
            views.setOnClickPendingIntent(R.id.widget_snow_card, toggleIntent(context, "snow", 102))
            manager.updateAppWidget(id, views)
        }
    }

    fun updateWide(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val s = WinterPrefs.load(context)
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget_winter)
            views.setTextViewText(R.id.widget_snow_toggle, if (s.snowEnabled) "ON" else "OFF")
            views.setTextViewText(R.id.widget_frost_toggle, if (s.frostEnabled) "ON" else "OFF")
            views.setTextViewText(R.id.widget_accumulation_toggle, if (s.accumulationEnabled) "ON" else "OFF")
            views.setOnClickPendingIntent(R.id.widget_snow_toggle, toggleIntent(context, "snow", 201))
            views.setOnClickPendingIntent(R.id.widget_frost_toggle, toggleIntent(context, "frost", 202))
            views.setOnClickPendingIntent(R.id.widget_accumulation_toggle, toggleIntent(context, "accumulation", 203))
            manager.updateAppWidget(id, views)
        }
    }

    private fun toggleIntent(context: Context, key: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, WidgetActionReceiver::class.java)
            .setAction(ACTION_TOGGLE)
            .putExtra(EXTRA_KEY, key)
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
