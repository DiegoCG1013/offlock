package com.diego.offlock.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** En qué punto está el registro del tag. */
sealed interface TagRegistration {
    data object Waiting : TagRegistration
    data object Done : TagRegistration
    data class Error(val message: String) : TagRegistration
}

/**
 * Hoja de registro del tag: el móvil con ondas saliendo de la parte de atrás mientras espera;
 * al leerlo, las ondas se convierten en un check, vibra y la hoja se cierra sola.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagSheet(
    state: TagRegistration,
    nfcOn: Boolean,
    onOpenNfc: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Registrado: se ve el check un momento y se cierra.
    LaunchedEffect(state) {
        if (state == TagRegistration.Done) {
            delay(1_600)
            sheet.hide()
            onDismiss()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = colors.surfaceContainer) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp).padding(bottom = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AnimatedContent(
                state == TagRegistration.Done,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.4f) + fadeIn())
                        .togetherWith(fadeOut(tween(150)))
                },
                label = "registro",
            ) { done ->
                Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                    if (done) {
                        Box(
                            Modifier.size(120.dp).clip(CircleShape).background(colors.primary),
                            contentAlignment = Alignment.Center,
                        ) { Icon(OfflockIcons.Check, null, tint = colors.onPrimary, modifier = Modifier.size(60.dp)) }
                    } else {
                        PhoneWaves(active = nfcOn)
                    }
                }
            }

            val (title, body) = when {
                state == TagRegistration.Done ->
                    "Tag registrado" to "Desde ahora, solo este tag te pone online. Si lo pierdes, tienes el desbloqueo de emergencia."
                !nfcOn -> "El NFC está apagado" to "Actívalo para que el móvil pueda leer el tag."
                state is TagRegistration.Error -> "No ha funcionado" to state.message
                else -> "Acerca el tag" to "Ponlo en el centro de la parte de atrás del móvil y no lo muevas hasta que vibre."
            }
            AnimatedContent(title to body, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "texto") { (t, b) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(t, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = colors.onSurface)
                    Text(b, fontSize = 15.sp, lineHeight = 21.sp, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }

            when {
                state == TagRegistration.Done -> Box(Modifier.height(48.dp))
                !nfcOn -> Button(onClick = onOpenNfc, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Activar NFC") }
                else -> TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Cancelar") }
            }
        }
    }
}

/** El móvil (de lado: su parte de atrás) y ondas que salen de él, en bucle. */
@Composable
private fun PhoneWaves(active: Boolean) {
    val colors = MaterialTheme.colorScheme
    val t by rememberInfiniteTransition(label = "ondas").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "ondas",
    )
    val line = colors.onSurface
    val wave = colors.primary
    Canvas(Modifier.size(200.dp)) {
        val c = Offset(size.width / 2, size.height / 2)
        // Ondas: tres anillos desfasados que crecen y se desvanecen.
        if (active) for (i in 0 until 3) {
            val p = (t + i / 3f) % 1f
            drawCircle(
                wave.copy(alpha = (1f - p) * 0.55f), radius = 40.dp.toPx() + p * 60.dp.toPx(), center = c,
                style = Stroke(3.dp.toPx()),
            )
        }
        // El móvil
        val w = 64.dp.toPx(); val h = 116.dp.toPx()
        drawRoundRect(
            colors.surfaceContainerHigh, topLeft = Offset(c.x - w / 2, c.y - h / 2), size = Size(w, h),
            cornerRadius = CornerRadius(14.dp.toPx()),
        )
        drawRoundRect(
            line, topLeft = Offset(c.x - w / 2, c.y - h / 2), size = Size(w, h),
            cornerRadius = CornerRadius(14.dp.toPx()), style = Stroke(3.dp.toPx()),
        )
        // Cámaras (es la parte de atrás) y el punto donde va el tag
        drawRoundRect(
            line, topLeft = Offset(c.x - w / 2 + 10.dp.toPx(), c.y - h / 2 + 10.dp.toPx()),
            size = Size(w - 20.dp.toPx(), 14.dp.toPx()), cornerRadius = CornerRadius(7.dp.toPx()),
        )
        drawCircle(wave, radius = 7.dp.toPx(), center = c)
    }
}
