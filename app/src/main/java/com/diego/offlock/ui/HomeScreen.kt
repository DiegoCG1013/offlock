package com.diego.offlock.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Lo que la pantalla principal necesita saber. Lo rellena MainActivity desde Prefs. */
data class HomeState(
    val locked: Boolean,
    val apps: List<String>,
    val emergencyAt: Long,
    val now: Long,
    val accessibilityOn: Boolean,
    val hasTag: Boolean,
    val chip: TagChip,
)

/** Qué dice el chip del tag bajo el estado. */
enum class TagChip { Ready, Register, NfcOff, NoNfc }

@Composable
fun HomeScreen(
    s: HomeState,
    onLock: () -> Unit,
    onUnlock: () -> Unit,
    onStartEmergency: () -> Unit,
    onOpenSetup: () -> Unit,
    onOpenPicker: () -> Unit,
    onTagChip: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var askEmergency by remember { mutableStateOf(false) }

    // Proporcional al alto de la pantalla: la forma del centro mide un 20 % y el espacio que
    // sobra se reparte arriba y abajo de ella (SpaceBetween). Cabecera arriba; abajo, a mano del
    // pulgar, las apps, el deslizable y el hueco de pista/emergencia. Si aun así no cabe (móvil
    // girado, pantalla partida, letra muy grande), se puede hacer scroll como último recurso.
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.background).systemBarsPadding()) {
        val shapeSize = (maxHeight * 0.2f).coerceIn(80.dp, 180.dp)
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                // Cabecera
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Offlock", fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground, modifier = Modifier.weight(1f))
                    FilledTonalIconButton(onClick = onOpenSetup) {
                        Icon(OfflockIcons.Shield, contentDescription = "Permisos")
                    }
                }

                // Aviso si el bloqueo no puede funcionar
                AnimatedVisibility(!s.accessibilityOn, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                    Surface(
                        onClick = onOpenSetup, shape = RoundedCornerShape(20.dp),
                        color = colors.errorContainer, contentColor = colors.onErrorContainer,
                        modifier = Modifier.padding(top = 12.dp),
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(OfflockIcons.Warning, null)
                            Spacer(Modifier.width(12.dp))
                            Text("Servicio de accesibilidad desactivado: no bloqueará nada. Toca para activarlo.",
                                fontSize = 14.sp)
                        }
                    }
                }
            }

            FocusHero(s, onTagChip, shapeSize, Modifier.padding(vertical = 20.dp))

            Column {
                BlockedAppsCard(s, onOpenPicker)
                Spacer(Modifier.height(20.dp))
                LockSlider(
                    locked = s.locked,
                    canUnlock = !s.hasTag,
                    onLock = onLock,
                    onUnlock = onUnlock,
                    onUnlockRefused = { onMessage("Para pasar a Online, acerca el tag") },
                )
                BottomSlot(s, onAskEmergency = { askEmergency = true })
            }
        }
    }

    if (askEmergency) {
        AlertDialog(
            onDismissRequest = { askEmergency = false },
            icon = { Icon(OfflockIcons.Timer, null) },
            title = { Text("Desbloqueo de emergencia") },
            text = { Text("Offlock se desbloqueará solo dentro de 15 minutos. Si acercas el tag antes, se cancela.") },
            confirmButton = { TextButton({ askEmergency = false; onStartEmergency() }) { Text("Empezar") } },
            dismissButton = { TextButton({ askEmergency = false }) { Text("Cancelar") } },
        )
    }
}

/**
 * Debajo del deslizable, siempre con la misma altura: la pista en Online; en Offline, el botón
 * de emergencia o su cuenta atrás. (Lo del tag ya lo dice el chip del centro.)
 */
@Composable
private fun BottomSlot(s: HomeState, onAskEmergency: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val mode = when {
        !s.locked -> 0
        !s.hasTag -> 3 // modo prueba: el deslizable ya te pone online, la emergencia sobra
        s.emergencyAt == 0L -> 1
        else -> 2
    }
    AnimatedContent(
        mode,
        transitionSpec = { fadeIn(tween(300, 150)) togetherWith fadeOut(tween(150)) },
        contentAlignment = Alignment.Center,
        // Mínimo fijo para que no salte al cambiar de modo; crece si el texto no cabe.
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 48.dp),
        label = "abajo",
    ) { m ->
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
            when (m) {
                0, 3 -> Text(
                    when {
                        m == 3 -> "Modo prueba: desliza a Online cuando quieras"
                        s.hasTag -> "Desliza a Offline para bloquear"
                        else -> "Modo prueba: sin tag, el deslizable también te pone online"
                    },
                    fontSize = 13.sp, color = colors.onSurfaceVariant, textAlign = TextAlign.Center,
                )
                1 -> TextButton(onClick = onAskEmergency) {
                    Icon(OfflockIcons.Timer, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Desbloqueo de emergencia")
                }
                else -> {
                    val left = ((s.emergencyAt - s.now) / 1000).coerceAtLeast(0)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(OfflockIcons.Timer, null, Modifier.size(18.dp), tint = colors.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Online en %d:%02d · el tag lo cancela".format(left / 60, left % 60),
                            fontSize = 14.sp, color = colors.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"))
                    }
                }
            }
        }
    }
}

/** Las apps elegidas, con sus iconos reales; en gris cuando están bloqueadas. */
@Composable
private fun BlockedAppsCard(s: HomeState, onOpenPicker: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val sat by animateFloatAsState(if (s.locked) 0f else 1f, tween(600), label = "gris")
    val gray = remember(sat) { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(sat) }) }

    Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp).animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Apps bloqueadas · ${s.apps.size}", fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface, modifier = Modifier.weight(1f))
                TextButton(onClick = onOpenPicker, enabled = !s.locked) {
                    Text(if (s.locked) "Con candado" else if (s.apps.isEmpty()) "Elegir" else "Editar")
                }
            }
            if (s.apps.isEmpty()) {
                Text("Ninguna todavía.", fontSize = 14.sp, color = colors.onSurfaceVariant,
                    modifier = Modifier.clickable(enabled = !s.locked, onClick = onOpenPicker).padding(vertical = 8.dp))
            } else {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val shown = s.apps.take(4)
                    for (pkg in shown) {
                        val icon by rememberAppIcon(pkg)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(68.dp)) {
                            Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                                icon?.let {
                                    Image(it, null, Modifier.size(52.dp), colorFilter = gray,
                                        alpha = 0.55f + 0.45f * sat)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(appLabel(ctx, pkg), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                color = colors.onSurfaceVariant)
                        }
                    }
                    if (s.apps.size > shown.size) {
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(colors.surfaceContainerHigh),
                            contentAlignment = Alignment.Center) {
                            Text("+${s.apps.size - shown.size}", fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        }
                    }
                }
            }
        }
    }
}
