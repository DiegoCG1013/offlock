package com.diego.offlock.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import kotlinx.coroutines.delay

/**
 * El protagonista de la pantalla: el estado.
 * - Online (libre): forma blanda tipo galleta, candado abierto, cronómetro en 0:00 en gris.
 * - Offline (bloqueado): se transforma en un cuadrado redondeado y rígido (girando), con un brillo
 *   que "respira" detrás y el cronómetro contando el tiempo desconectado.
 */
@Composable
fun FocusHero(s: HomeState, onTagChip: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    // Formas de Material 3 Expressive hechas con graphics-shapes (radio 1, centradas en 0,0).
    val morph = remember {
        val cookie = RoundedPolygon.star(
            numVerticesPerRadius = 8, innerRadius = 0.8f,
            rounding = CornerRounding(0.25f), innerRounding = CornerRounding(0.25f),
        )
        val square = RoundedPolygon.rectangle(width = 1.8f, height = 1.8f, rounding = CornerRounding(0.5f))
        Morph(cookie, square)
    }

    // 0 = galleta, 1 = cuadrado. Empieza un poco después del cambio, cuando la mancha llega.
    val shape = remember { Animatable(if (s.locked) 1f else 0f) }
    LaunchedEffect(s.locked) {
        val to = if (s.locked) 1f else 0f
        if (shape.value != to) {
            delay(250)
            shape.animateTo(to, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow))
        }
    }

    // El brillo de detrás: aparece al bloquear y respira despacio.
    val glowAlpha by animateFloatAsState(if (s.locked) 1f else 0f, tween(900), label = "brillo")
    val breath by rememberInfiniteTransition(label = "respira").animateFloat(
        initialValue = 0.85f, targetValue = 1.1f,
        animationSpec = infiniteRepeatable(tween(2250, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "respira",
    )

    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
            // Brillo
            if (glowAlpha > 0f) {
                val glow = colors.primary
                Box(
                    Modifier.requiredSize(340.dp)
                        .graphicsLayer { scaleX = breath; scaleY = breath; alpha = glowAlpha }
                        .background(Brush.radialGradient(listOf(glow.copy(alpha = 0.38f), Color.Transparent)))
                )
            }
            // La forma (la deformación no pasa de 0..1; el giro sí rebota un poco)
            val fill = if (s.locked) colors.surfaceContainerHigh else colors.primaryContainer
            Canvas(Modifier.size(156.dp).graphicsLayer { rotationZ = shape.value * 90f }) {
                val path = morph.toPath(shape.value.coerceIn(0f, 1f)).asComposePath()
                path.transform(Matrix().apply {
                    translate(size.width / 2, size.height / 2)
                    scale(size.width / 2, size.height / 2)
                })
                drawPath(path, fill)
            }
            AnimatedContent(
                s.locked,
                transitionSpec = { (scaleIn(initialScale = 0.7f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.7f) + fadeOut()) },
                label = "candado",
            ) { l ->
                Icon(
                    if (l) OfflockIcons.Lock else OfflockIcons.LockOpen, null,
                    tint = if (l) colors.primary else colors.onPrimaryContainer,
                    modifier = Modifier.size(64.dp),
                )
            }
        }

        // Todo ocupa siempre el mismo sitio (nada salta al cambiar): solo cambian textos y
        // colores. Libre: el cronómetro se queda en 0:00, en gris clarito.
        AnimatedContent(
            s.locked,
            transitionSpec = { (fadeIn(tween(400, 150)) + scaleIn(initialScale = 0.9f)) togetherWith fadeOut(tween(150)) },
            label = "estado",
        ) { l ->
            Text(if (l) "Offline" else "Online", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = colors.onBackground)
        }
        val running = s.locked && s.lockedAt > 0
        val clockColor by animateColorAsState(
            if (running) colors.onBackground else colors.onSurfaceVariant.copy(alpha = 0.35f), tween(600), label = "reloj",
        )
        Text(
            if (running) clock(s.now - s.lockedAt) else "0:00", fontSize = 60.sp, fontWeight = FontWeight.Light,
            color = clockColor, letterSpacing = (-1).sp, maxLines = 1,
            style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
        )
        Text(
            "tiempo offline", fontSize = 15.sp, color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
        )

        // El chip del tag: recordatorio, o lo que falta para poder usarlo (y se toca).
        val (chipText, action) = when (s.chip) {
            TagChip.Ready -> (if (s.locked) "Acerca el tag para ponerte online" else "Acerca el tag para ponerte offline") to false
            TagChip.Register -> "Registrar tag" to true
            TagChip.NfcOff -> "Activa el NFC" to true
            TagChip.NoNfc -> "Este móvil no tiene NFC" to false
        }
        Row(
            Modifier.animateContentSize().clip(CircleShape)
                .background(if (action) colors.primary else colors.onBackground.copy(alpha = 0.07f))
                .clickable(enabled = action, onClick = onTagChip)
                .padding(horizontal = 18.dp, vertical = if (action) 12.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tint = if (action) colors.onPrimary else colors.onSurfaceVariant
            Icon(OfflockIcons.Nfc, null, Modifier.size(18.dp), tint = tint)
            Spacer(Modifier.width(8.dp))
            Text(chipText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = tint)
        }
    }
}

/** 0:05:07 → "5:07"; 1:23:07 → "1:23:07". */
private fun clock(ms: Long): String {
    val t = (ms / 1000).coerceAtLeast(0)
    val h = t / 3600; val m = t % 3600 / 60; val sec = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}
