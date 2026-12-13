// New NeOrbit design system: flat colored tiles, hard edge, dot grid. Light and dark follow the system.
@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.neorbit.ui.neo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.neorbit.R

@Immutable
class NeoColors(
    val bg: Color, val ink: Color, val mut: Color, val rule: Color, val surf: Color,
    val invBg: Color, val invFg: Color, val acc: Color, val onAcc: Color, val edge: Color, val dot: Color,
)

val NeoLight = NeoColors(
    Color(0xFFF1F2F4), Color(0xFF101114), Color(0xFF5B616B), Color(0xFFC9CDD3), Color(0xFFE3E5E9),
    Color(0xFF101114), Color(0xFFF1F2F4), Color(0xFF2B3BFF), Color(0xFFFFFFFF), Color(0xFF101114), Color(0xFFD5D8DE),
)
val NeoDark = NeoColors(
    Color(0xFF0E0F12), Color(0xFFF1F2F4), Color(0xFF9AA1AC), Color(0xFF2B2E35), Color(0xFF1B1D22),
    Color(0xFFF1F2F4), Color(0xFF101114), Color(0xFF8C97FF), Color(0xFF0E0F12), Color(0xFF000000), Color(0xFF1E2026),
)

val LocalNeo = staticCompositionLocalOf { NeoLight }

@Composable
fun NeoTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNeo provides if (isSystemInDarkTheme()) NeoDark else NeoLight, content = content)
}

private fun archivo(weight: Int, width: Float) = FontFamily(
    Font(
        R.font.archivo, FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
    ),
)

private val mono = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
)

private fun em(v: Float) = TextUnit(v, TextUnitType.Em)

/** Display = wide heavy Archivo, Title = bold Archivo, Body = regular Archivo, Label = mono caps. */
enum class NeoStyle { Display, Title, Body, Label }

@Composable
fun NeoText(
    text: String,
    style: NeoStyle,
    size: Int,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
) {
    val ts = when (style) {
        NeoStyle.Display -> TextStyle(fontFamily = archivo(800, 112f), letterSpacing = em(-0.02f))
        NeoStyle.Title -> TextStyle(fontFamily = archivo(700, 100f))
        NeoStyle.Body -> TextStyle(fontFamily = archivo(500, 100f))
        NeoStyle.Label -> TextStyle(fontFamily = mono, letterSpacing = em(0.06f))
    }
    BasicText(
        text = if (style == NeoStyle.Label) text.uppercase() else text,
        modifier = modifier,
        style = ts.copy(
            color = color,
            fontSize = (if (style == NeoStyle.Label) size - 1 else size).sp,
            lineHeight = (size * (if (style == NeoStyle.Display) 1.04f else 1.25f)).sp,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Flat tile with a 2dp edge and a hard 4dp shadow underneath. Leave 4dp of space below it. */
fun Modifier.hardTile(color: Color, edge: Color, radius: Dp = 24.dp): Modifier = this
    .drawBehind {
        drawRoundRect(edge, topLeft = Offset(0f, 4.dp.toPx()), size = size, cornerRadius = CornerRadius(radius.toPx()))
    }
    .clip(RoundedCornerShape(radius))
    .background(color)
    .border(2.dp, edge, RoundedCornerShape(radius))

/** Faint dot grid, like graph paper. */
fun Modifier.dotGrid(color: Color, step: Dp = 18.dp): Modifier = drawBehind {
    val s = step.toPx()
    val r = 1.dp.toPx()
    var y = s / 2
    while (y < size.height) {
        var x = s / 2
        while (x < size.width) {
            drawCircle(color, r, Offset(x, y))
            x += s
        }
        y += s
    }
}
