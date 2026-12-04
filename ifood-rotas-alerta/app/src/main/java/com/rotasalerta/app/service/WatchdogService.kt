package com.rotasalerta.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.rotasalerta.app.core.EventLog
import com.rotasalerta.app.core.ServiceState
import com.rotasalerta.app.data.SettingsRepository
import com.rotasalerta.app.ui.MainActivity

/**
 * Foreground Service com notificação persistente + watchdog:
 *  - mantém o processo com prioridade de "serviço em primeiro plano" (menos mortes por bateria/OEM);
 *  - a cada 10 s confere se a acessibilidade está ativa/conectada/travada e tenta recuperar;
 *  - mostra o estado e o botão Pausar/Retomar na notificação.
 */
class WatchdogService : Service() {

    companion object {
        private const val CHANNEL = "watchdog"
        private const val CHANNEL_ALERT = "alerts"
        private const val NOTIF_ID = 1001
        private const val ALERT_ID = 1002
        private const val TICK_MS = 10_000L
        private const val GRACE_MS = 20_000L
        private const val STUCK_MS = 3_000L
        private const val RECOVERY_GAP_MS = 60_000L

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, WatchdogService::class.java))
            } catch (t: Throwable) {
                EventLog.error("watchdog.start", t)
            }
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var createdAt = 0L
    private var lastRecoveryAt = 0L
    private var alertedDisabled = false

    private val tick = object : Runnable {
        override fun run() {
            try {
                check()
            } catch (t: Throwable) {
                EventLog.error("watchdog.tick", t)
            }
            handler.postDelayed(this, TICK_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        SettingsRepository.init(this)
        EventLog.init(this)
        createdAt = SystemClock.uptimeMillis()
        createChannels()
        try {
            val n = buildNotification()
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIF_ID, n)
            }
        } catch (t: Throwable) {
            EventLog.error("watchdog.startForeground", t)
            stopSelf()
            return
        }
        EventLog.log("WATCHDOG_STARTED")
        handler.post(tick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        refreshNotification()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun check() {
        val now = SystemClock.uptimeMillis()
        val enabled = AccessibilityRecovery.isEnabled(this)

        if (!enabled) {
            if (!alertedDisabled) {
                alertedDisabled = true
                EventLog.log("A11Y_DISABLED")
                postAlert("Acessibilidade desativada", "Toque para reativar o serviço Auto Aceite.")
            }
        } else {
            alertedDisabled = false
            val busy = ServiceState.busySince
            val stuck = busy > 0L && now - busy > STUCK_MS
            val notConnected = !ServiceState.connected && now - createdAt > GRACE_MS
            if ((stuck || notConnected) && now - lastRecoveryAt > RECOVERY_GAP_MS) {
                lastRecoveryAt = now
                val reason = if (stuck) "STUCK" else "NOT_CONNECTED"
                val restarted = AccessibilityRecovery.restart(this)
                EventLog.log("RECOVERY", "reason" to reason, "restarted" to restarted)
                if (!restarted) {
                    postAlert(
                        "Serviço sem resposta",
                        "Desligue e ligue a acessibilidade (ou conceda WRITE_SECURE_SETTINGS, ver README)."
                    )
                }
            }
        }
        refreshNotification()
    }

    private fun refreshNotification() {
        try {
            getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification())
        } catch (_: Throwable) {
        }
    }

    private fun buildNotification(): Notification {
        val s = SettingsRepository.current()
        val state = when {
            !AccessibilityRecovery.isEnabled(this) -> "Acessibilidade DESATIVADA"
            !ServiceState.connected -> "Aguardando conexão da acessibilidade…"
            s.paused -> "PAUSADO"
            !s.monitorEnabled -> "Monitoramento desligado"
            s.autoClickEnabled -> "Ativo · aceite automático"
            else -> "Ativo · só alerta"
        }
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggle = PendingIntent.getBroadcast(
            this, 1,
            Intent(this, ControlReceiver::class.java)
                .setAction(if (s.paused) ControlReceiver.ACTION_RESUME else ControlReceiver.ACTION_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Auto Aceite - Rotas iFood")
            .setContentText("$state · aceites: ${ServiceState.acceptCount}")
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, if (s.paused) "RETOMAR" else "PAUSAR", toggle)
            .build()
    }

    private fun postAlert(title: String, text: String) {
        try {
            val pi = PendingIntent.getActivity(
                this, 2, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = NotificationCompat.Builder(this, CHANNEL_ALERT)
                .setSmallIcon(android.R.drawable.ic_dialog_alert)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
            getSystemService(NotificationManager::class.java).notify(ALERT_ID, n)
        } catch (_: Throwable) {
        }
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Serviço em execução", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERT, "Alertas de falha", NotificationManager.IMPORTANCE_HIGH)
        )
    }
}
