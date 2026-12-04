package com.rotasalerta.app.service

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.rotasalerta.app.core.EventLog

object AccessibilityRecovery {

    private fun me(ctx: Context) = ComponentName(ctx, IfoodRouteAccessibilityService::class.java)

    /** O serviço está marcado como ativo nas configurações do Android? */
    fun isEnabled(ctx: Context): Boolean {
        val enabled = Settings.Secure.getString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val self = me(ctx)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == self }
    }

    fun canWriteSecureSettings(ctx: Context): Boolean =
        ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /**
     * Equivale ao "desligar e ligar" manual. Só funciona se a permissão WRITE_SECURE_SETTINGS
     * tiver sido concedida uma vez por ADB (ver README). Retorna false se não for possível.
     */
    fun restart(ctx: Context): Boolean {
        if (!canWriteSecureSettings(ctx)) return false
        val cr = ctx.contentResolver
        val self = me(ctx)
        return try {
            val current = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
            val others = current.split(':').filter {
                it.isNotEmpty() && ComponentName.unflattenFromString(it) != self
            }
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, others.joinToString(":"))

            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    val now = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
                    val list = now.split(':').filter { it.isNotEmpty() }.toMutableList()
                    if (list.none { ComponentName.unflattenFromString(it) == self }) {
                        list.add(self.flattenToString())
                    }
                    Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, list.joinToString(":"))
                    Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
                } catch (t: Throwable) {
                    EventLog.error("a11y.restart.enable", t)
                }
            }, 600L)
            true
        } catch (t: Throwable) {
            EventLog.error("a11y.restart", t)
            false
        }
    }
}
