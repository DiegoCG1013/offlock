package com.diego.offlock.ui

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// Colores del boceto, por si el móvil no tiene colores dinámicos (Android < 12).
private val Light = lightColorScheme(
    primary = Color(0xFF4F5B92), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE1FF), onPrimaryContainer = Color(0xFF0E1A4D),
    background = Color(0xFFFBF8FF), surface = Color(0xFFFBF8FF),
    surfaceContainer = Color(0xFFEFECF6), surfaceContainerHigh = Color(0xFFE9E6F2),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFC7BFFF), onPrimary = Color(0xFF1F1640),
    primaryContainer = Color(0xFF3A2F5C), onPrimaryContainer = Color(0xFFF2ECFF),
    background = Color(0xFF15131C), surface = Color(0xFF15131C),
    surfaceContainer = Color(0xFF221F2B), surfaceContainerHigh = Color(0xFF2B2836),
)

/**
 * Tema de Offlock, con dos personalidades:
 * - Libre: claro, con el color principal de tu fondo de pantalla (Material You).
 * - Bloqueado: "modo foco", negro puro (en OLED casi no gasta) y el color secundario
 *   (tertiary) de tu paleta como acento.
 *
 * @param instant cambia de golpe (mientras se expande la mancha de tinta); si no, fundido.
 */
@Composable
fun OfflockTheme(locked: Boolean, instant: Boolean = false, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val target = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (locked) focus(dynamicDarkColorScheme(ctx)) else dynamicLightColorScheme(ctx)
        else -> if (locked) focus(Dark) else Light
    }
    MaterialTheme(colorScheme = animated(target, instant), content = content)
}

/** Bloqueado: el acento pasa a ser el color secundario y el fondo, negro. */
private fun focus(d: ColorScheme) = d.copy(
    primary = d.tertiary, onPrimary = d.onTertiary,
    primaryContainer = d.tertiaryContainer, onPrimaryContainer = d.onTertiaryContainer,
    secondaryContainer = d.tertiaryContainer, onSecondaryContainer = d.onTertiaryContainer,
    background = Color.Black, surface = Color.Black,
    surfaceContainer = d.surfaceContainerLow, surfaceContainerHigh = d.surfaceContainer,
)

/** Anima los colores que usa la app entre los dos esquemas. */
@Composable
private fun animated(t: ColorScheme, instant: Boolean): ColorScheme {
    @Composable fun a(c: Color) = animateColorAsState(c, if (instant) snap() else tween(500), label = "color").value
    return t.copy(
        primary = a(t.primary), onPrimary = a(t.onPrimary),
        primaryContainer = a(t.primaryContainer), onPrimaryContainer = a(t.onPrimaryContainer),
        secondaryContainer = a(t.secondaryContainer), onSecondaryContainer = a(t.onSecondaryContainer),
        background = a(t.background), onBackground = a(t.onBackground),
        surface = a(t.surface), onSurface = a(t.onSurface), onSurfaceVariant = a(t.onSurfaceVariant),
        surfaceContainer = a(t.surfaceContainer), surfaceContainerHigh = a(t.surfaceContainerHigh),
        surfaceContainerHighest = a(t.surfaceContainerHighest),
        outline = a(t.outline), outlineVariant = a(t.outlineVariant),
        tertiary = a(t.tertiary), tertiaryContainer = a(t.tertiaryContainer),
        error = a(t.error), errorContainer = a(t.errorContainer), onErrorContainer = a(t.onErrorContainer),
    )
}
