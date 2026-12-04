package com.rotasalerta.app.data

import android.content.Context
import android.content.SharedPreferences
import com.rotasalerta.app.domain.FilterSettings

/**
 * Configurações em memória (snapshot imutável). O serviço lê current() sem tocar em disco;
 * save() atualiza a memória e persiste em segundo plano.
 */
object SettingsRepository {
    private const val PREFS_NAME = "rotas_alerta_prefs"

    private lateinit var prefs: SharedPreferences
    @Volatile private var cached: FilterSettings = FilterSettings()

    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        cached = readFromPrefs()
    }

    fun current(): FilterSettings = cached

    fun save(settings: FilterSettings) {
        cached = settings
        prefs.edit()
            .putFloat("min_fare", settings.minFare.toFloat())
            .putFloat("min_per_km", settings.minPerKm.toFloat())
            .putFloat("max_distance_km", settings.maxDistanceKm.toFloat())
            .putString("blocked_keywords", settings.blockedKeywords)
            .putBoolean("monitor_enabled", settings.monitorEnabled)
            .putBoolean("auto_click_enabled", settings.autoClickEnabled)
            .putBoolean("paused", settings.paused)
            .putInt("max_clicks_hour", settings.maxClicksPerHour)
            .apply()
    }

    fun setPaused(paused: Boolean) {
        save(cached.copy(paused = paused))
    }

    private fun readFromPrefs(): FilterSettings {
        val p = prefs
        return FilterSettings(
            minFare = p.getFloat("min_fare", 7.00f).toDouble(),
            minPerKm = p.getFloat("min_per_km", 2.00f).toDouble(),
            maxDistanceKm = p.getFloat("max_distance_km", 5.0f).toDouble(),
            blockedKeywords = p.getString("blocked_keywords", "") ?: "",
            monitorEnabled = p.getBoolean("monitor_enabled", true),
            autoClickEnabled = p.getBoolean("auto_click_enabled", true),
            paused = p.getBoolean("paused", false),
            maxClicksPerHour = p.getInt("max_clicks_hour", 30)
        )
    }
}
