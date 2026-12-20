package com.diego.offlock

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Desbloqueo de emergencia: desbloquea solo a los 15 minutos.
 *
 * Sin permisos especiales: lo que manda es la hora guardada en Prefs. Se comprueba cuando
 * importa (al abrir una app con el servicio, al abrir Offlock, al reiniciar). Además se programa
 * una alarma normal (no exacta, puede retrasarse unos minutos) solo para que el widget y la
 * app se enteren aunque no abras nada.
 */
object Emergency {
    const val DELAY_MS = 15 * 60 * 1000L

    fun start(ctx: Context) {
        val at = System.currentTimeMillis() + DELAY_MS
        Prefs(ctx).emergencyAt = at
        alarms(ctx).set(AlarmManager.RTC_WAKEUP, at, pendingIntent(ctx))
    }

    fun cancel(ctx: Context) {
        Prefs(ctx).emergencyAt = 0L
        alarms(ctx).cancel(pendingIntent(ctx))
    }

    /** Si la hora ya pasó, desbloquea. Devuelve true si ha desbloqueado. */
    fun checkExpired(ctx: Context): Boolean {
        val at = Prefs(ctx).emergencyAt
        if (at == 0L || System.currentTimeMillis() < at) return false
        Locker.unlock(ctx)
        Toast.makeText(ctx.applicationContext, "Desbloqueo de emergencia", Toast.LENGTH_LONG).show()
        return true
    }

    /** Tras reiniciar se pierden las alarmas: se vuelve a programar si sigue pendiente. */
    fun reschedule(ctx: Context) {
        val at = Prefs(ctx).emergencyAt
        if (at != 0L && !checkExpired(ctx)) {
            alarms(ctx).set(AlarmManager.RTC_WAKEUP, at, pendingIntent(ctx))
        }
    }

    private fun pendingIntent(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 0, Intent(ctx, EmergencyReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun alarms(ctx: Context) = ctx.getSystemService(AlarmManager::class.java)
}

/** Salta cuando vence la alarma de emergencia. */
class EmergencyReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Emergency.checkExpired(ctx)
    }
}
