package com.diego.offlock

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.Toast

/**
 * Widget interruptor 2×1: libre con el candado a la izquierda, bloqueado a la derecha.
 * Al tocarlo cambia, con un fundido animado. No consume nada: solo se redibuja cuando cambia
 * el estado (Locker llama a [updateAll]). Android no permite arrastrar dentro de un widget.
 */
class LockWidget : AppWidgetProvider() {

    // Primera vez (o el launcher lo pide): dibujo completo.
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) =
        mgr.updateAppWidget(ids, views(ctx))

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == ACTION_TAP) onTap(ctx) else super.onReceive(ctx, intent)
    }

    private fun onTap(ctx: Context) {
        BlockerService.instance?.atHome() // ver atHome: que no te mueva de página del inicio
        when {
            !Prefs(ctx).locked -> { Haptics.lock(ctx); Locker.lock(ctx); SwitchOverlay.show(ctx, true) }
            Locker.canUnlockWithoutTag(ctx) -> { Haptics.unlock(ctx); Locker.unlock(ctx); SwitchOverlay.show(ctx, false) }
            else -> {
                Haptics.refuse(ctx)
                Toast.makeText(ctx, "Para pasar a Online, acerca el tag", Toast.LENGTH_SHORT).show()
            }
        }
    }

    companion object {
        private const val ACTION_TAP = "com.diego.offlock.WIDGET_TAP"

        /**
         * Cambia el widget al estado actual. Es una actualización "parcial": solo dice qué
         * hijo del ViewFlipper mostrar, así el launcher conserva la vista y anima el cambio.
         */
        fun updateAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, LockWidget::class.java))
            if (ids.isNotEmpty()) mgr.partiallyUpdateAppWidget(ids, views(ctx))
        }

        /** Dibujo completo (sin animación): al abrir la app, por si el widget tenía un diseño viejo. */
        fun redrawAll(ctx: Context) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, LockWidget::class.java))
            if (ids.isNotEmpty()) mgr.updateAppWidget(ids, views(ctx))
        }

        private fun views(ctx: Context) = RemoteViews(ctx.packageName, R.layout.widget_switch).apply {
            val i = if (Prefs(ctx).locked) 1 else 0 // 0 = libre, 1 = bloqueado, en los 4 flippers
            for (id in intArrayOf(R.id.wBg, R.id.wLeft, R.id.wLabel, R.id.wRight)) setDisplayedChild(id, i)
            val tap = PendingIntent.getBroadcast(
                ctx, 0, Intent(ctx, LockWidget::class.java).setAction(ACTION_TAP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            setOnClickPendingIntent(R.id.wRoot, tap)
        }
    }
}
