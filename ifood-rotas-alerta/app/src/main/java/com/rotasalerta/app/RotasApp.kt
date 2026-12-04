package com.rotasalerta.app

import android.app.Application
import android.util.Log
import com.rotasalerta.app.core.EventLog
import com.rotasalerta.app.data.SettingsRepository

class RotasApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SettingsRepository.init(this)
        EventLog.init(this)

        // Registra qualquer crash em disco antes do processo morrer (diagnóstico real em uso).
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            EventLog.logBlocking(
                "CRASH",
                "thread" to thread.name,
                "stack" to Log.getStackTraceString(error).take(1500)
            )
            previous?.uncaughtException(thread, error)
        }
    }
}
