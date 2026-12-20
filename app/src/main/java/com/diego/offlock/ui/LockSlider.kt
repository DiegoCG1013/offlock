package com.diego.offlock.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import com.diego.offlock.Haptics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Interruptor deslizable: libre con el candado a la izquierda, bloqueado a la derecha.
 * Se arrastra con el dedo (o se toca). Al soltar pasada la mitad, cambia, con vibración.
 *
 * @param canUnlock si es false, desde bloqueado no se puede volver: el pulgar rebota y se
 *   llama a [onUnlockRefused] (con NFC, solo el tag desbloquea).
 */
@Composable
fun LockSlider(
    locked: Boolean,
    canUnlock: Boolean,
    onLock: () -> Unit,
    onUnlock: () -> Unit,
    onUnlockRefused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val ink = LocalInk.current
    val pad = 6.dp
    val thumbW = 156.dp
    val thumbH = 68.dp
    var trackPos by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(thumbH + pad * 2)
            .onGloballyPositioned { trackPos = it.positionInWindow() }
            .clip(CircleShape)
            .background(colors.surfaceContainerHigh)
    ) {
        val density = LocalDensity.current
        val maxPx = with(density) { (maxWidth - thumbW - pad * 2).toPx() }.coerceAtLeast(0f)
        // Posición del pulgar en píxeles: 0 = libre, maxPx = bloqueado.
        val pos = remember { Animatable(if (locked) maxPx else 0f) }
        val bouncy = spring<Float>(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow)

        // Si el estado cambia desde fuera (widget, emergencia), el pulgar se desliza solo.
        LaunchedEffect(locked, maxPx) { pos.animateTo(if (locked) maxPx else 0f, bouncy) }

        // Centro del pulgar (en la ventana) cuando está en `x`: de ahí sale la mancha.
        fun thumbCenter(x: Float) = with(density) {
            trackPos + Offset(x + (pad + thumbW / 2).toPx(), (pad + thumbH / 2).toPx())
        }

        // Al soltar: primero el pulgar llega a su sitio (vibra al empezar), y entonces
        // cambia el estado con la mancha de tinta saliendo del pulgar.
        fun settle(goLocked: Boolean) = scope.launch {
            val change: (() -> Unit)? = when {
                goLocked && !locked -> { Haptics.lock(ctx); onLock }
                !goLocked && locked && canUnlock -> { Haptics.unlock(ctx); onUnlock }
                !goLocked && locked -> { Haptics.refuse(ctx); onUnlockRefused(); null }
                else -> null
            }
            val target = if (goLocked || (locked && !canUnlock)) maxPx else 0f
            if (change != null) {
                pos.animateTo(target, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium))
                ink?.reveal(thumbCenter(target))
                change()
            } else {
                // Sin cambio: vuelve a su sitio con rebote.
                pos.animateTo(target, bouncy)
            }
        }

        val progress = if (maxPx > 0f) pos.value / maxPx else 0f

        // Etiquetas del fondo: se ve la del lado al que puedes ir.
        Row(
            Modifier.fillMaxSize().padding(horizontal = 30.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                "Online", fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant,
                modifier = Modifier.alpha(if (canUnlock) progress * 0.8f else 0f)
            )
            Text(
                "Offline", fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant,
                modifier = Modifier.alpha((1f - progress) * 0.8f)
            )
        }

        // El pulgar
        Row(
            Modifier
                .offset { IntOffset(pos.value.roundToInt(), 0) }
                .padding(pad)
                .width(thumbW)
                .height(thumbH)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(colors.primary)
                .semantics { contentDescription = if (locked) "Offline, bloqueado" else "Online, libre. Desliza para bloquear" }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null, role = Role.Switch,
                ) { settle(!locked) }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch { pos.snapTo((pos.value + delta).coerceIn(0f, maxPx)) }
                    },
                    onDragStopped = { velocity ->
                        // Un "flick" rápido también cuenta, aunque no llegue a la mitad.
                        val goLocked = when {
                            velocity > 1200f -> true
                            velocity < -1200f -> false
                            else -> pos.value > maxPx / 2
                        }
                        settle(goLocked)
                    },
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                if (progress > 0.5f) OfflockIcons.Lock else OfflockIcons.LockOpen,
                contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                if (progress > 0.5f) "Offline" else "Online",
                color = colors.onPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold
            )
        }
    }
}
