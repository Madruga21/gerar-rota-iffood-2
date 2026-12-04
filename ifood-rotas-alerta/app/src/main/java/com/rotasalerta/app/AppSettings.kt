package com.rotasalerta.app

import android.content.Context
import android.content.SharedPreferences

data class FilterSettings(
    val minFare: Double = 7.00,
    val minPerKm: Double = 2.00,
    val maxDistanceKm: Double = 5.0,
    val blockedKeywords: String = "",
    val monitorEnabled: Boolean = true,
    val autoClickEnabled: Boolean = true
)

object AppSettings {
    private const val PREFS_NAME = "rotas_alerta_prefs"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): FilterSettings {
        val p = prefs(context)
        return FilterSettings(
            minFare = p.getFloat("min_fare", 7.00f).toDouble(),
            minPerKm = p.getFloat("min_per_km", 2.00f).toDouble(),
            maxDistanceKm = p.getFloat("max_distance_km", 5.0f).toDouble(),
            blockedKeywords = p.getString("blocked_keywords", "") ?: "",
            monitorEnabled = p.getBoolean("monitor_enabled", true),
            autoClickEnabled = p.getBoolean("auto_click_enabled", true)
        )
    }

    fun save(context: Context, settings: FilterSettings) {
        prefs(context).edit()
            .putFloat("min_fare", settings.minFare.toFloat())
            .putFloat("min_per_km", settings.minPerKm.toFloat())
            .putFloat("max_distance_km", settings.maxDistanceKm.toFloat())
            .putString("blocked_keywords", settings.blockedKeywords)
            .putBoolean("monitor_enabled", settings.monitorEnabled)
            .putBoolean("auto_click_enabled", settings.autoClickEnabled)
            .apply()
    }
}
