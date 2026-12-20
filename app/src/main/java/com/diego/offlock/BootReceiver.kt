package com.diego.offlock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Tras reiniciar: reprograma la emergencia (o la ejecuta si ya venció) y redibuja el widget. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        Emergency.reschedule(ctx)
        if (Prefs(ctx).locked) Accessibility.ensureEnabled(ctx)
        LockWidget.updateAll(ctx)
    }
}
