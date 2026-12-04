package com.rotasalerta.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import com.rotasalerta.app.core.EventLog
import com.rotasalerta.app.core.ServiceState
import com.rotasalerta.app.data.SettingsRepository

/** Camada fina: só recebe o evento, registra o "batimento" e delega. Nunca deixa uma exceção escapar. */
class IfoodRouteAccessibilityService : AccessibilityService() {

    private var monitor: RouteMonitor? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        try {
            SettingsRepository.init(this)
            EventLog.init(this)
            monitor?.shutdown()
            monitor = RouteMonitor(this)
            ServiceState.connected = true
            ServiceState.connectedAtUptime = SystemClock.uptimeMillis()
            EventLog.log("SERVICE_CONNECTED")
            EventLog.status("Serviço conectado. Aguardando tela 'ROTAS DISPONÍVEIS'...")
            WatchdogService.start(this)
        } catch (t: Throwable) {
            EventLog.error("onServiceConnected", t)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            val now = SystemClock.uptimeMillis()
            ServiceState.lastEventUptime = now
            monitor?.onEvent(event?.eventTime ?: now)
        } catch (t: Throwable) {
            EventLog.error("onAccessibilityEvent", t)
        }
    }

    override fun onInterrupt() {
        EventLog.log("SERVICE_INTERRUPT")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        ServiceState.connected = false
        monitor?.shutdown()
        monitor = null
        EventLog.log("SERVICE_UNBIND")
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        ServiceState.connected = false
        monitor?.shutdown()
        monitor = null
        super.onDestroy()
    }
}
