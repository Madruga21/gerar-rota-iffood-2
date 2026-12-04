package com.rotasalerta.app.action

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object Alerter {
    // Instância única: criar ToneGenerator a cada alerta custa tempo.
    private val tone: ToneGenerator? by lazy {
        try {
            ToneGenerator(AudioManager.STREAM_ALARM, 100)
        } catch (_: Throwable) {
            null
        }
    }

    /** Chamado DEPOIS do clique: o alerta nunca atrasa o aceite. */
    fun notifyMatch(context: Context) {
        try {
            tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 400)
        } catch (_: Throwable) {
        }
        try {
            vibrate(context)
        } catch (_: Throwable) {
        }
    }

    private fun vibrate(context: Context) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        vibrator.vibrate(VibrationEffect.createOneShot(350L, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}
