package com.diego.offlock

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Vibraciones con el motor directamente y con una categoría que no es "toque": las vibraciones
 * de toque se silencian si el usuario tiene desactivada la "vibración al tocar" del sistema.
 */
object Haptics {
    /** Golpe fuerte y corto. */
    fun lock(ctx: Context) = play(ctx, VibrationEffect.createOneShot(70, 255))
    /** Más suave. */
    fun unlock(ctx: Context) = play(ctx, VibrationEffect.createOneShot(35, 160))
    /** Doble toque: "no se puede". */
    fun refuse(ctx: Context) =
        play(ctx, VibrationEffect.createWaveform(longArrayOf(0, 40, 80, 40), intArrayOf(0, 200, 0, 200), -1))

    private fun play(ctx: Context, effect: VibrationEffect) {
        val v: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            ctx.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // "Respuesta física": como la vibración de un botón de hardware.
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_HARDWARE_FEEDBACK))
        } else {
            v.vibrate(effect)
        }
    }
}
