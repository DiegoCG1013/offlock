package com.diego.offlock

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

/** Utilidades del servicio de accesibilidad (BlockerService): ¿está activo? y reactivarlo. */
object Accessibility {

    fun component(ctx: Context) = ComponentName(ctx, BlockerService::class.java)

    /** ¿Está el servicio activado en Ajustes → Accesibilidad? */
    fun isEnabled(ctx: Context): Boolean {
        val enabled = Settings.Secure.getString(
            ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val me = component(ctx)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    /**
     * Anti-trampas opcional: si se concedió WRITE_SECURE_SETTINGS por adb, vuelve a activar
     * el servicio si alguien lo desactivó. Sin el permiso, no hace nada.
     */
    fun ensureEnabled(ctx: Context) {
        if (isEnabled(ctx)) return
        try {
            val cr = ctx.contentResolver
            val current = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            val me = component(ctx).flattenToString()
            val updated = if (current.isNullOrEmpty()) me else "$current:$me"
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, updated)
            Settings.Secure.putString(cr, Settings.Secure.ACCESSIBILITY_ENABLED, "1")
        } catch (_: SecurityException) {
            // No tenemos WRITE_SECURE_SETTINGS: es opcional.
        }
    }
}
