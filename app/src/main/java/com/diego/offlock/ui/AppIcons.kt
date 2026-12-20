package com.diego.offlock.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Icono real de una app instalada, cargado fuera del hilo principal. null mientras carga. */
@Composable
fun rememberAppIcon(pkg: String, sizePx: Int = 144): State<ImageBitmap?> {
    val ctx = LocalContext.current
    return produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) { loadIcon(ctx, pkg, sizePx) }
    }
}

private fun loadIcon(ctx: Context, pkg: String, size: Int): ImageBitmap? = try {
    val d = ctx.packageManager.getApplicationIcon(pkg)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    d.setBounds(0, 0, size, size)
    d.draw(Canvas(bmp))
    bmp.asImageBitmap()
} catch (_: Exception) {
    null
}

/** Nombre visible de una app ("Instagram"), o el paquete si no está instalada. */
fun appLabel(ctx: Context, pkg: String): String = try {
    val pm = ctx.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
} catch (_: Exception) {
    pkg
}
