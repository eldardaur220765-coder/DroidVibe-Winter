package dev.droidvibe.winter

import android.content.Context

data class MainSettings(
    val gridColumns: Int = 4,
    val iconSize: Float = 58f,
    val iconOpacity: Float = 100f,
    val showLabels: Boolean = true,
    val backgroundStyle: Int = 0
)

object MainPrefs {
    private const val FILE = "droidvibe_main_preferences"

    fun load(context: Context): MainSettings {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return MainSettings(
            gridColumns = prefs.getInt("gridColumns", 4).coerceIn(3, 6),
            iconSize = prefs.getFloat("iconSize", 58f).coerceIn(40f, 88f),
            iconOpacity = prefs.getFloat("iconOpacity", 100f).coerceIn(30f, 100f),
            showLabels = prefs.getBoolean("showLabels", true),
            backgroundStyle = prefs.getInt("backgroundStyle", 0).coerceIn(0, 2)
        )
    }

    fun save(context: Context, settings: MainSettings) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putInt("gridColumns", settings.gridColumns.coerceIn(3, 6))
            .putFloat("iconSize", settings.iconSize.coerceIn(40f, 88f))
            .putFloat("iconOpacity", settings.iconOpacity.coerceIn(30f, 100f))
            .putBoolean("showLabels", settings.showLabels)
            .putInt("backgroundStyle", settings.backgroundStyle.coerceIn(0, 2))
            .apply()
    }
}
