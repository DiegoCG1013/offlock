package com.diego.offlock.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Configuración: pasos con ✓ y un botón que lleva a la pantalla exacta de Ajustes.
 * Android no deja pedir estos permisos con una ventana; al volver de Ajustes se actualiza sola.
 */
@Composable
fun SetupScreen(
    accessibilityOn: Boolean,
    usageOn: Boolean,
    notificationsOn: Boolean,
    hasTag: Boolean,
    tagChip: TagChip,
    locked: Boolean,
    onAskNotifications: () -> Unit,
    onRegisterTag: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenRestricted: () -> Unit,
    onOpenUsage: () -> Unit,
    onDone: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val done = listOf(accessibilityOn, notificationsOn, usageOn, hasTag).count { it }
    val progress by animateFloatAsState(done / 4f, label = "progreso")

    Column(
        Modifier.fillMaxSize().background(colors.background).systemBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Misma flecha que en «Elegir apps» (desplazada para que el icono quede alineado con el texto).
        IconButton(onClick = onDone, modifier = Modifier.offset(x = (-12).dp)) { Icon(OfflockIcons.Back, "Volver", tint = colors.onBackground) }

        Text(if (accessibilityOn && notificationsOn) "Todo listo" else "Casi listo", fontSize = 28.sp,
            fontWeight = FontWeight.Bold, color = colors.onBackground)
        Text("Toca cada paso: te llevamos a la pantalla de Ajustes con el interruptor de Offlock. Al volver, se marca solo.",
            fontSize = 15.sp, lineHeight = 22.sp, color = colors.onSurfaceVariant)
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(6.dp),
            gapSize = 0.dp, drawStopIndicator = {})
        Text("$done de 4 completados", fontSize = 13.sp, color = colors.onSurfaceVariant)

        SectionLabel("Permisos")
        Step(
            done = accessibilityOn, number = 1, title = "Accesibilidad",
            subtitle = "Imprescindible · es lo que te saca de las apps bloqueadas. No lee la pantalla.",
            highlighted = !accessibilityOn,
        ) {
            Text("Si Android dice «Ajuste restringido»: abre «Permitir ajustes restringidos», toca ⋮ arriba a la derecha y permítelos. Luego vuelve a «Activar».",
                fontSize = 13.sp, lineHeight = 19.sp, color = colors.onSurfaceVariant,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(colors.surfaceContainer)
                    .padding(horizontal = 12.dp, vertical = 10.dp))
            Spacer(Modifier.height(10.dp))
            Button(onClick = onOpenAccessibility, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Activar") }
            TextButton(onClick = onOpenRestricted, modifier = Modifier.fillMaxWidth()) { Text("Permitir ajustes restringidos") }
        }

        Step(
            done = notificationsOn, number = 2, title = "Avisos",
            subtitle = "Para ver «Instagram bloqueado». Sin este permiso, Android oculta los avisos de Offlock.",
            highlighted = accessibilityOn && !notificationsOn,
        ) {
            Button(onClick = onAskNotifications, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Permitir") }
        }

        Step(
            done = usageOn, number = 3, title = "Datos de uso",
            subtitle = "Opcional · ordena tus apps por horas de uso",
            highlighted = false,
        ) {
            OutlinedButton(onClick = onOpenUsage, modifier = Modifier.fillMaxWidth().height(44.dp)) { Text("Permitir") }
        }

        SectionLabel("Por último, tu tag")
        Step(
            done = hasTag, number = 4, title = "Tu tag",
            subtitle = "Acercarlo te pone offline u online. Sin tag, el deslizable hace de tag (modo prueba).",
            highlighted = accessibilityOn && notificationsOn && !hasTag && tagChip != TagChip.NoNfc,
            doneText = "Registrado",
            doneActions = {
                TextButton(onClick = onRegisterTag, enabled = !locked, modifier = Modifier.fillMaxWidth()) {
                    Text(if (locked) "Cambiar tag (ponte online primero)" else "Cambiar tag")
                }
            },
        ) {
            when (tagChip) {
                TagChip.NoNfc -> Text("Este móvil no tiene NFC: usa el deslizable.", fontSize = 14.sp, color = colors.onSurfaceVariant)
                else -> Button(onClick = onRegisterTag, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Registrar tag") }
            }
        }

        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(if (accessibilityOn) "Listo" else "Más tarde", fontSize = 16.sp)
        }
    }
}

/** Título pequeño que separa los permisos del tag. */
@Composable
private fun SectionLabel(text: String) {
    Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp))
}

/** Un paso: hecho (✓, compacto) o pendiente (con su contenido). */
@Composable
private fun Step(
    done: Boolean, number: Int, title: String, subtitle: String, highlighted: Boolean,
    doneText: String = "Activado",
    doneActions: (@Composable () -> Unit)? = null,
    actions: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (highlighted) colors.surface else colors.surfaceContainer,
        border = if (highlighted) BorderStroke(2.dp, colors.primary) else null,
        shadowElevation = if (highlighted) 4.dp else 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp).animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(CircleShape)
                        .background(if (done) colors.primary else colors.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) Icon(OfflockIcons.Check, null, tint = colors.onPrimary, modifier = Modifier.size(20.dp))
                    else Text("$number", fontWeight = FontWeight.Bold, color = colors.onPrimaryContainer)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Text(if (done) doneText else subtitle, fontSize = 13.sp, color = colors.onSurfaceVariant)
                }
            }
            if (!done) {
                Spacer(Modifier.height(12.dp))
                actions()
            } else if (doneActions != null) {
                Spacer(Modifier.height(4.dp))
                doneActions()
            }
        }
    }
}
