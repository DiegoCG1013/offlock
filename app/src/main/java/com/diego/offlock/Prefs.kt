package com.diego.offlock

import android.content.Context
import android.content.SharedPreferences

/**
 * Todo el estado persistente de la app, en un único SharedPreferences.
 * Se lee y se escribe desde el mismo proceso: la Activity, el servicio, el widget y los receivers.
 */
class Prefs(context: Context) {
    val sp: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** true = candado puesto. */
    var locked: Boolean
        get() = sp.getBoolean(KEY_LOCKED, false)
        set(v) = sp.edit().putBoolean(KEY_LOCKED, v).apply()

    /** Desde cuándo está bloqueado (System.currentTimeMillis); 0 si no lo está. */
    var lockedAt: Long
        get() = sp.getLong(KEY_LOCKED_AT, 0L)
        set(v) = sp.edit().putLong(KEY_LOCKED_AT, v).apply()

    /** Paquetes que se bloquean con el candado puesto. */
    var blockedApps: Set<String>
        get() = sp.getStringSet(KEY_APPS, emptySet())!!.toSet() // copia: el Set devuelto no se debe modificar
        set(v) = sp.edit().putStringSet(KEY_APPS, v).apply()

    /** Momento del desbloqueo de emergencia; 0 = no hay ninguno en marcha. */
    var emergencyAt: Long
        get() = sp.getLong(KEY_EMERGENCY, 0L)
        set(v) = sp.edit().putLong(KEY_EMERGENCY, v).apply()

    /** ¿Ya se mostró la ventana del sistema pidiendo notificaciones? (solo se pide sola una vez) */
    var askedNotifications: Boolean
        get() = sp.getBoolean(KEY_ASKED_NOTIF, false)
        set(v) = sp.edit().putBoolean(KEY_ASKED_NOTIF, v).apply()

    /** Número de serie (UID, en hexadecimal) del tag registrado; null = sin tag (modo prueba). */
    var tagId: String?
        get() = sp.getString(KEY_TAG, null)
        set(v) = sp.edit().putString(KEY_TAG, v).apply()

    companion object {
        const val KEY_TAG = "tag_id"
        const val KEY_ASKED_NOTIF = "asked_notifications"
        const val FILE = "offlock"
        const val KEY_LOCKED = "locked"
        const val KEY_LOCKED_AT = "locked_at"
        const val KEY_APPS = "blocked_apps"
        const val KEY_EMERGENCY = "emergency_at"
    }
}
