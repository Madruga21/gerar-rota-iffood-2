package com.rotasalerta.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rotasalerta.app.core.EventLog
import com.rotasalerta.app.data.SettingsRepository

/** Botão rápido de pausa/retomada na notificação. */
class ControlReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_PAUSE = "com.rotasalerta.app.PAUSE"
        const val ACTION_RESUME = "com.rotasalerta.app.RESUME"
    }

    override fun onReceive(context: Context, intent: Intent) {
        SettingsRepository.init(context)
        EventLog.init(context)
        val pause = when (intent.action) {
            ACTION_PAUSE -> true
            ACTION_RESUME -> false
            else -> return
        }
        SettingsRepository.setPaused(pause)
        EventLog.log("PAUSE_TOGGLE", "paused" to pause)
        EventLog.status(if (pause) "PAUSADO pelo usuário." else "Retomado.")
        WatchdogService.start(context)  // reconstrói a notificação com o novo estado
    }
}
