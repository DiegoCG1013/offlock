package com.diego.offlock

import android.accessibilityservice.AccessibilityService
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Toast
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath

/**
 * Aviso al cambiar de modo fuera de la app (tag con la app cerrada, widget): en el centro de la
 * pantalla, la galleta (Online) se transforma en el cuadrado (Offline) o al revés, como en el
 * inicio de la app. A la vez, esa misma forma sale como una onda medio transparente que barre
 * la pantalla: el borde avanza y lo de detrás se desvanece. Dura ~1,2 s. No intercepta toques.
 *
 * Lo dibuja el servicio de accesibilidad (ventana de accesibilidad: sin permisos extra y sin el
 * límite de avisos de Android). View normal, sin Compose: no pesa nada mientras no se ve.
 * Si el servicio no está activo o las animaciones del sistema están quitadas: aviso normal.
 */
object SwitchOverlay {

    fun show(ctx: Context, locked: Boolean) {
        val service = BlockerService.instance
        if (service == null || !ValueAnimator.areAnimatorsEnabled()) {
            Toast.makeText(ctx.applicationContext, if (locked) "Offline" else "Online", Toast.LENGTH_SHORT).show()
            return
        }
        service.showSwitch(locked)
    }

    /** Lo llama el servicio (hilo principal). */
    internal fun attach(service: AccessibilityService, locked: Boolean, previous: View?): View {
        val wm = service.getSystemService(WindowManager::class.java)
        previous?.let { runCatching { wm.removeView(it) } }
        // Pantalla completa (barras incluidas), pero los toques pasan a lo de debajo.
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        val v = MorphView(service, locked)
        wm.addView(v, lp)
        v.play { runCatching { wm.removeView(v) } }
        return v
    }
}

private class MorphView(ctx: Context, private val locked: Boolean) : View(ctx) {
    private val morph = Morph(
        RoundedPolygon.star(8, innerRadius = 0.8f, rounding = CornerRounding(0.25f), innerRounding = CornerRounding(0.25f)),
        RoundedPolygon.rectangle(width = 1.8f, height = 1.8f, rounding = CornerRounding(0.5f)),
    )
    private val path = Path()
    private val onBg = ctx.getColor(R.color.sw_on_bg); private val onFg = ctx.getColor(R.color.sw_on_fg)
    private val offBg = ctx.getColor(R.color.sw_off_bg); private val offFg = ctx.getColor(R.color.sw_off_fg)
    // Mancha de Online: tono medio, no claro (un velo claro parece que sube el brillo).
    private val onWash = ctx.getColor(R.color.sw_on_wash)
    private val argb = ArgbEvaluator()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2 * resources.displayMetrics.density }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER; textSize = 17 * resources.displayMetrics.scaledDensity
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val iconLock = ctx.getDrawable(R.drawable.ic_lock)!!.mutate()
    private val iconOpen = ctx.getDrawable(R.drawable.ic_lock_open)!!.mutate()

    // Estado de la animación. t: 0 = modo anterior, 1 = modo nuevo (pasa un poco de 1 al rebotar).
    private var t = 0f
    private var appear = 0f
    private var leave = 0f
    private var wash = 0f   // onda: 0 = sale del centro, 1 = ya ha salido de la pantalla
    private val washPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    // Para borrar lo de detrás del borde de la onda, poco a poco (estela que se desvanece).
    private val eraser = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT)
        alpha = (0.17f * 255).toInt()
    }

    fun play(onEnd: () -> Unit) {
        fun anim(ms: Long, delay: Long, interp: android.animation.TimeInterpolator, set: (Float) -> Unit) =
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = ms; startDelay = delay; interpolator = interp
                addUpdateListener { set(it.animatedValue as Float); invalidate() }
            }
        AnimatorSet().apply {
            playTogether(
                anim(200, 0, DecelerateInterpolator()) { appear = it },
                anim(600, 120, OvershootInterpolator(1.6f)) { t = it },
                anim(1150, 120, DecelerateInterpolator(0.8f)) { wash = it },
                anim(300, 900, DecelerateInterpolator()) { leave = it },
            )
            addListener(object : AnimatorListenerAdapter() { override fun onAnimationEnd(a: Animator) = onEnd() })
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        val cx = width / 2f; val cy = height / 2f
        val r = 84 * d
        val scale = (0.7f + 0.3f * appear) * (1f - 0.1f * leave)
        val alpha = (appear * (1f - leave) * 255).toInt()
        // De la forma del modo anterior a la del nuevo (galleta = 0, cuadrado = 1).
        val shapeP = (if (locked) t else 1f - t).coerceIn(0f, 1f)
        val colorP = t.coerceIn(0f, 1f)
        val bg = argb.evaluate(colorP, if (locked) onBg else offBg, if (locked) offBg else onBg) as Int
        val fg = argb.evaluate(colorP, if (locked) onFg else offFg, if (locked) offFg else onFg) as Int

        val newFg = if (locked) offFg else onFg

        val rot = (if (locked) t else 1f - t) * 90f
        morph.toPath(shapeP, path)

        // La onda: la misma forma (galleta o cuadrado, girando) crece hasta salir de la pantalla;
        // detrás del borde se va borrando en [trail] px. /0.75: también la parte más estrecha
        // de la galleta tiene que llegar a las esquinas.
        val far = Math.hypot(cx.toDouble(), cy.toDouble()).toFloat() / 0.75f
        val trail = far * 0.45f
        val front = r + (far + trail - r) * wash
        washPaint.color = if (locked) offBg else onWash
        washPaint.alpha = ((if (locked) 0.45f else 0.22f) * 255).toInt()
        canvas.saveLayer(null, null)
        fun shape(radius: Float, paint: Paint) {
            if (radius <= 0f) return
            canvas.save(); canvas.translate(cx, cy); canvas.rotate(rot); canvas.scale(radius, radius)
            canvas.drawPath(path, paint); canvas.restore()
        }
        shape(front, washPaint)
        for (k in 1..16) shape(front - trail * k / 16f, eraser) // cada paso borra un poco más
        canvas.restore()

        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(scale, scale)
        canvas.rotate(rot)
        canvas.scale(r, r)
        fill.color = bg; fill.alpha = (alpha * 0.8f).toInt() // forma un poco transparente: pesa menos
        canvas.drawPath(path, fill)
        edge.color = fg; edge.alpha = alpha / 4; edge.strokeWidth = 2 * resources.displayMetrics.density / r
        canvas.drawPath(path, edge) // borde suave: que el negro se vea sobre fondos oscuros
        canvas.restore()

        // Candado y texto, sin girar. Cambian a mitad de la transformación.
        val nowLocked = if (t >= 0.5f) locked else !locked
        val icon = if (nowLocked) iconLock else iconOpen
        val s = (44 * resources.displayMetrics.density * scale).toInt()
        val top = (cy - s * 0.85f).toInt()
        icon.setBounds((cx - s / 2).toInt(), top, (cx + s / 2).toInt(), top + s)
        icon.setTint(fg); icon.alpha = alpha
        icon.draw(canvas)
        text.color = fg; text.alpha = alpha; text.textSize = 17 * resources.displayMetrics.scaledDensity * scale
        canvas.drawText(if (nowLocked) "Offline" else "Online", cx, cy + s * 0.75f, text)
    }
}
