package com.diego.offlock

import android.app.AppOpsManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.provider.Settings

/**
 * Permisos "especiales": Android no los pide con un diálogo, solo se conceden en Ajustes.
 * Aquí está cómo comprobar cada uno y a qué pantalla de Ajustes llevar al usuario.
 */
object Permissions {

    @Suppress("DEPRECATION") // la alternativa nueva no existe en Android 10 (minSdk 29)
    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        val mode = ops.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Notificaciones. Sin ellas, Android 13+ oculta también los avisos (toasts) de la app. */
    fun hasNotifications(ctx: Context) =
        ctx.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    /** Ajustes de notificaciones de Offlock (si ya se denegó y el sistema no vuelve a preguntar). */
    fun notificationsIntent(ctx: Context) =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)

    /** Info de la app: ahí está "⋮ → Permitir ajustes restringidos" (apps instaladas fuera de Play). */
    fun appInfoIntent(ctx: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    /**
     * Ajustes → Accesibilidad con Offlock resaltado en la lista. (La pantalla que va directa al
     * interruptor de un servicio no es pública; el resaltado es un extra que entiende Ajustes.)
     */
    fun accessibilityIntent(ctx: Context): Intent {
        val key = Accessibility.component(ctx).flattenToString()
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .putExtra(":settings:fragment_args_key", key)
            .putExtra(":settings:show_fragment_args", Bundle().apply {
                putString(":settings:fragment_args_key", key)
            })
    }

    /** Va directo al interruptor de Offlock en "Acceso a datos de uso". */
    fun usageAccessIntent(ctx: Context) =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
}
