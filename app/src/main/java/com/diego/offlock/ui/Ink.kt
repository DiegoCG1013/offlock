package com.diego.offlock.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

/**
 * La "mancha de tinta": al cambiar de estado, el tema nuevo sale en círculo desde el pulgar
 * del deslizable y cubre la pantalla.
 *
 * Truco: justo antes del cambio se hace una foto de la pantalla (con el tema viejo). Después
 * la app cambia de tema de golpe, y encima se pinta la foto vieja con un agujero redondo que
 * crece. Dentro del agujero se ve la app real ya cambiada, y sigue siendo táctil.
 */
class InkController internal constructor(
    private val layer: GraphicsLayer,
    private val scope: CoroutineScope,
) {
    internal var snapshot by mutableStateOf<ImageBitmap?>(null)
    internal var origin = Offset.Zero
    internal val radius = Animatable(0f)

    /** true mientras la mancha se expande: el tema debe cambiar de golpe, sin fundido. */
    val active get() = snapshot != null

    /**
     * Foto de la pantalla actual y arranca la mancha desde [at] (coordenadas de la ventana;
     * null = más o menos donde está el candado grande). Llamar justo ANTES de cambiar el estado.
     */
    suspend fun reveal(at: Offset? = null) {
        val bmp = runCatching { layer.toImageBitmap() }.getOrNull() ?: return
        val from = at ?: Offset(bmp.width / 2f, bmp.height * 0.3f)
        origin = from
        radius.snapTo(0f)
        snapshot = bmp
        scope.launch {
            // Hasta la esquina más lejana, para cubrirlo todo.
            val far = max(
                max(hypot(from.x, from.y), hypot(bmp.width - from.x, from.y)),
                max(hypot(from.x, bmp.height - from.y), hypot(bmp.width - from.x, bmp.height - from.y)),
            )
            radius.animateTo(far, tween(850, easing = CubicBezierEasing(0.55f, 0f, 0.25f, 1f)))
            snapshot = null
        }
    }
}

val LocalInk = staticCompositionLocalOf<InkController?> { null }

/** Envuelve toda la app: graba lo que se pinta y dibuja la mancha encima. */
@Composable
fun InkHost(content: @Composable (InkController) -> Unit) {
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val ink = remember { InkController(layer, scope) }
    Box(
        Modifier.fillMaxSize().drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
            val old = ink.snapshot ?: return@drawWithContent
            val r = ink.radius.value
            val hole = Path().apply {
                addOval(Rect(ink.origin, r))
            }
            clipPath(hole, ClipOp.Difference) { drawImage(old) }
        }
    ) {
        CompositionLocalProvider(LocalInk provides ink) { content(ink) }
    }
}
