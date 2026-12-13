// Per-module color, icon and process tag, keyed by the screen index used in MainActivity.
package com.neorbit.ui.neo

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.size

class ModuleStyle(val color: Color, val fg: Color, val icon: String, val tag: String)

private val INK = Color(0xFF101114)
private val WHITE = Color(0xFFFFFFFF)

private const val CIRCLE = "a9 9 0 1 0 -18 0a9 9 0 1 0 18 0"

fun moduleStyle(screen: Int): ModuleStyle = when (screen) {
    3 -> ModuleStyle(Color(0xFF2B3BFF), WHITE, "M7 8h10a4 4 0 0 1 0 8H7a4 4 0 0 1 0-8z", "SystemUI")
    4 -> ModuleStyle(Color(0xFFFF4B2B), INK, "M12 3v8M6.3 6.6a8 8 0 1 0 11.4 0", "Framework")
    5 -> ModuleStyle(Color(0xFFFFC700), INK, "M4 7h10M18 7h2M4 17h2M10 17h10M14 7a2 2 0 1 0 4 0a2 2 0 1 0-4 0M6 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0", "SystemUI")
    6 -> ModuleStyle(Color(0xFFFF8FC2), INK, "M3 12${CIRCLE}M12 11v6M12 7.5v.5", "Settings")
    7 -> ModuleStyle(Color(0xFF4CC3FF), INK, "M4 6h16v12H4zM7 10l3 2-3 2M12 15h4", "Root")
    9 -> ModuleStyle(Color(0xFFFF9F1C), INK, "M4 11a7 7 0 1 0 14 0a7 7 0 1 0-14 0M16.5 16.5L21 21", "Launcher")
    11 -> ModuleStyle(Color(0xFFB6E03A), INK, "M3 19L8.5 6L14 19M5.5 14h6M16 19h5M20.5 19v-3a2.5 2.5 0 0 0-5 0", "Framework")
    12 -> ModuleStyle(Color(0xFF19C37D), INK, "M12 3c3 4 6 6.5 6 10a6 6 0 0 1-12 0c0-3.5 3-6 6-10z", "SystemUI")
    13 -> ModuleStyle(Color(0xFF7C5CFF), WHITE, "M3 12$CIRCLE" + "M12 7v5l3 2", "SystemUI")
    14 -> ModuleStyle(Color(0xFF12B5B0), INK, "M12 3a9 9 0 1 0 0 18c1.5 0 2-1 2-2s-1-1.5-1-2.5S14 15 15.5 15H18a3 3 0 0 0 3-3 9 9 0 0 0-9-9z", "Themes")
    else -> ModuleStyle(Color(0xFFD6D8DD), INK, "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z", "Beta")
}

/** Stroke icon drawn from SVG path data on a 24x24 grid. */
@Composable
fun NeoIcon(path: String, color: Color, size: Dp, modifier: Modifier = Modifier, strokeWidth: Float = 2f) {
    val p = remember(path) { PathParser().parsePathString(path).toPath() }
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, Offset.Zero) {
            drawPath(p, color, style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
