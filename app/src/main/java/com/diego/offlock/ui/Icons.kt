package com.diego.offlock.ui

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Iconos de trazo dibujados a mano (los mismos del boceto), para no depender de la
 * librería de iconos de Material. Cada string es un path SVG en una rejilla de 24×24.
 */
object OfflockIcons {
    private const val BODY =
        "M7.5 11h9a2.5 2.5 0 0 1 2.5 2.5v5a2.5 2.5 0 0 1-2.5 2.5h-9A2.5 2.5 0 0 1 5 18.5v-5A2.5 2.5 0 0 1 7.5 11z"

    val Lock = icon("Lock", BODY, "M8 11V8a4 4 0 0 1 8 0v3")
    val LockOpen = icon("LockOpen", BODY, "M8 11V8a4 4 0 0 1 7.6-1.7")
    val Shield = icon("Shield", "M12 3l7 3v6c0 4.5-3 7.5-7 9-4-1.5-7-4.5-7-9V6z", "M9 12l2 2 4-4")
    val Back = icon("Back", "M19 12H5", "M11 6l-6 6 6 6")
    val Search = icon("Search", "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14z", "M20 20l-3.5-3.5")
    val Nfc = icon("Nfc", "M6 8.5a8 8 0 0 1 0 7", "M9.5 6.5a12 12 0 0 1 0 11", "M13 4.5a16 16 0 0 1 0 15")
    val Check = icon("Check", "M5 12l5 5 9-10")
    val Warning = icon("Warning", "M12 4L2.5 20h19z", "M12 10v4", "M12 17.5v.01")
    val Chart = icon("Chart", "M4 18V10", "M10 18V6", "M16 18v-5", "M22 18H2")
    val Timer = icon("Timer", "M12 6a7 7 0 1 0 0 14a7 7 0 1 0 0-14z", "M12 9.5V13l2 2", "M10 2.5h4")

    private fun icon(name: String, vararg paths: String): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        for (d in paths) {
            b.addPath(
                pathData = addPathNodes(d),
                stroke = SolidColor(Color.Black), // Icon() lo tiñe con el color que toque
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }
}
