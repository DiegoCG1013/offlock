package com.diego.offlock

import android.content.Context

/**
 * Único punto de entrada para cambiar el estado del candado.
 * Lo llaman el deslizable de la app, el widget y el tag NFC.
 *
 * El bloqueo lo hace cumplir BlockerService (accesibilidad), que lee Prefs en cada evento:
 * aquí solo se guarda el estado y se avisa a quien lo muestra (widget).
 */
object Locker {

    /**
     * Modo prueba: sin tag registrado, la app y el widget pueden desbloquear. En cuanto hay
     * tag, solo el tag (o la emergencia) te pone Online.
     */
    fun canUnlockWithoutTag(ctx: Context) = Prefs(ctx).tagId == null

    /** Lo que hará un tag válido: cancela la emergencia pendiente e invierte el estado. */
    fun toggle(ctx: Context) {
        if (Prefs(ctx).locked) unlock(ctx) else lock(ctx)
        SwitchOverlay.show(ctx, Prefs(ctx).locked)
    }

    /** Bloquear siempre está permitido, con o sin tag. */
    fun lock(ctx: Context) {
        val prefs = Prefs(ctx)
        if (!prefs.locked) prefs.lockedAt = System.currentTimeMillis()
        prefs.locked = true
        Accessibility.ensureEnabled(ctx) // anti-trampas opcional (WRITE_SECURE_SETTINGS)
        LockWidget.updateAll(ctx)
    }

    /** Solo desde el tag (vía toggle), la emergencia o el modo prueba. */
    fun unlock(ctx: Context) {
        Emergency.cancel(ctx)
        val prefs = Prefs(ctx)
        prefs.locked = false
        prefs.lockedAt = 0L
        LockWidget.updateAll(ctx)
    }

    /** Cambia la lista de apps. Devuelve false si el candado está puesto (no se permite). */
    fun setBlockedApps(ctx: Context, apps: Set<String>): Boolean {
        val prefs = Prefs(ctx)
        if (prefs.locked) return false
        prefs.blockedApps = apps
        return true
    }
}
