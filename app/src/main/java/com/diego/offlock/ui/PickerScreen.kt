package com.diego.offlock.ui

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class AppRow(val pkg: String, val label: String, val usageMs: Long)

/**
 * Elegir apps: buscador, orden por uso (últimos 7 días, si hay permiso) y casillas.
 * Las ya elegidas salen arriba.
 */
@Composable
fun PickerScreen(
    initial: Set<String>,
    usageOn: Boolean,
    onAskUsage: () -> Unit,
    onBack: () -> Unit,
    onSave: (Set<String>) -> Unit,
) {
    val ctx = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    val selected = remember { mutableStateListOf<String>().apply { addAll(initial) } }
    var all by remember { mutableStateOf<List<AppRow>?>(null) }

    // Cargar la lista fuera del hilo principal (y recargar si se concede el permiso de uso).
    LaunchedEffect(usageOn) {
        all = withContext(Dispatchers.IO) { loadApps(ctx, usageOn, initial) }
    }
    val maxUsage = all?.maxOfOrNull { it.usageMs }?.coerceAtLeast(1L) ?: 1L
    val shown = all?.filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) }

    Column(Modifier.fillMaxSize().background(colors.background).systemBarsPadding()) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(OfflockIcons.Back, "Volver", tint = colors.onBackground) }
            Text("Elegir apps", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
        }

        TextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("Buscar app") },
            leadingIcon = { Icon(OfflockIcons.Search, null) },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                focusedContainerColor = colors.surfaceContainerHigh, unfocusedContainerColor = colors.surfaceContainerHigh,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )

        if (usageOn) {
            Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(OfflockIcons.Chart, null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Text("Ordenadas por uso · últimos 7 días", fontSize = 13.sp, color = colors.onSurfaceVariant)
            }
        } else {
            TextButton(onClick = onAskUsage, modifier = Modifier.padding(horizontal = 8.dp)) {
                Icon(OfflockIcons.Chart, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Ordenar por horas de uso (dar permiso)")
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (shown == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                    items(shown, key = { it.pkg }) { app ->
                        val on = app.pkg in selected
                        val bg by animateColorAsState(if (on) colors.secondaryContainer else Color.Transparent, label = "fila")
                        val icon by rememberAppIcon(app.pkg, 120)
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(bg)
                                .clickable { if (on) selected.remove(app.pkg) else selected.add(app.pkg) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .animateItem(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(44.dp)) { icon?.let { Image(it, null, Modifier.size(44.dp)) } }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(app.label, fontSize = 16.sp, color = colors.onSurface)
                                if (app.usageMs > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        LinearProgressIndicator(
                                            progress = { (app.usageMs.toFloat() / maxUsage).coerceAtLeast(0.03f) },
                                            modifier = Modifier.width(100.dp).height(4.dp),
                                            gapSize = 0.dp, drawStopIndicator = {},
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(formatUsage(app.usageMs), fontSize = 12.sp, color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                            Checkbox(checked = on, onCheckedChange = null)
                        }
                    }
                }
            }
        }

        Button(
            onClick = { onSave(selected.toSet()) },
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
        ) { Text("Guardar · ${selected.size} apps", fontSize = 16.sp) }
    }
}

private fun loadApps(ctx: Context, withUsage: Boolean, chosen: Set<String>): List<AppRow> {
    val usage: Map<String, Long> = if (withUsage) {
        val end = System.currentTimeMillis()
        ctx.getSystemService(UsageStatsManager::class.java)
            .queryAndAggregateUsageStats(end - 7L * 24 * 60 * 60 * 1000, end)
            .mapValues { it.value.totalTimeInForeground }
    } else emptyMap()

    val pm = ctx.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(launcher, 0)
        .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
        .filter { it.first != ctx.packageName } // la propia Offlock no se puede bloquear
        .distinctBy { it.first }
        .map { (pkg, label) -> AppRow(pkg, label, usage[pkg] ?: 0L) }
        .sortedWith(
            compareByDescending<AppRow> { it.pkg in chosen }
                .thenByDescending { it.usageMs }
                .thenBy { it.label.lowercase() }
        )
}

private fun formatUsage(ms: Long): String {
    val min = ms / 60_000
    return when {
        min < 1 -> "<1 min"
        min < 60 -> "$min min"
        else -> "${min / 60} h ${min % 60} min"
    }
}
