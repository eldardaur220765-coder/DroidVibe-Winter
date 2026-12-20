package dev.droidvibe.winter

import android.content.Context

data class WinterSettings(
    val snowEnabled: Boolean = true,
    val frostEnabled: Boolean = true,
    val accumulationEnabled: Boolean = true,
    val snowSize: Float = 48f,
    val snowDensity: Float = 55f,
    val snowSpeed: Float = 48f,
    val wind: Float = 25f,
    val snowOpacity: Float = 88f,
    val frostOpacity: Float = 72f,
    val frostThickness: Float = 55f,
    val accumulationSpeed: Float = 35f,
    val maxSnowDepth: Float = 45f,
    val autoClear: Boolean = false,
    val autoStart: Boolean = false,
    val batterySaver: Boolean = true,
    val fps: Int = 45
)

object WinterPrefs {
    private const val FILE = "droidvibe_winter_preferences"

    fun load(context: Context): WinterSettings {
        val p = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        return WinterSettings(
            snowEnabled = p.getBoolean("snowEnabled", true),
            frostEnabled = p.getBoolean("frostEnabled", true),
            accumulationEnabled = p.getBoolean("accumulationEnabled", true),
            snowSize = p.getFloat("snowSize", 48f),
            snowDensity = p.getFloat("snowDensity", 55f),
            snowSpeed = p.getFloat("snowSpeed", 48f),
            wind = p.getFloat("wind", 25f),
            snowOpacity = p.getFloat("snowOpacity", 88f),
            frostOpacity = p.getFloat("frostOpacity", 72f),
            frostThickness = p.getFloat("frostThickness", 55f),
            accumulationSpeed = p.getFloat("accumulationSpeed", 35f),
            maxSnowDepth = p.getFloat("maxSnowDepth", 45f),
            autoClear = p.getBoolean("autoClear", false),
            autoStart = p.getBoolean("autoStart", false),
            batterySaver = p.getBoolean("batterySaver", true),
            fps = p.getInt("fps", 45)
        )
    }

    fun save(context: Context, settings: WinterSettings) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit()
            .putBoolean("snowEnabled", settings.snowEnabled)
            .putBoolean("frostEnabled", settings.frostEnabled)
            .putBoolean("accumulationEnabled", settings.accumulationEnabled)
            .putFloat("snowSize", settings.snowSize)
            .putFloat("snowDensity", settings.snowDensity)
            .putFloat("snowSpeed", settings.snowSpeed)
            .putFloat("wind", settings.wind)
            .putFloat("snowOpacity", settings.snowOpacity)
            .putFloat("frostOpacity", settings.frostOpacity)
            .putFloat("frostThickness", settings.frostThickness)
            .putFloat("accumulationSpeed", settings.accumulationSpeed)
            .putFloat("maxSnowDepth", settings.maxSnowDepth)
            .putBoolean("autoClear", settings.autoClear)
            .putBoolean("autoStart", settings.autoStart)
            .putBoolean("batterySaver", settings.batterySaver)
            .putInt("fps", settings.fps)
            .apply()
    }

    fun hasAnyEffect(context: Context): Boolean {
        val s = load(context)
        return s.snowEnabled || s.frostEnabled || s.accumulationEnabled
    }
}
