// NeOrbit design system: monochrome, soft cards, black panels. Light and dark follow the system.
@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.neorbit.ui.neo

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.sp
import com.neorbit.R

@Immutable
class NeoColors(val bg: Color, val ink: Color, val mut: Color, val card: Color, val stroke: Color, val panel: Color, val onPanel: Color)

// keep in step with res/values*/colors.xml
val NeoLight = NeoColors(
    Color(0xFFFFFFFF), Color(0xFF111216), Color(0xFF6B6F76), Color(0xFFFFFFFF), Color(0xFFE7E8EB),
    Color(0xFF111216), Color(0xFFFFFFFF),
)
val NeoDark = NeoColors(
    Color(0xFF0B0C0E), Color(0xFFF4F5F7), Color(0xFFA3A8B0), Color(0xFF17191D), Color(0xFF2A2D33),
    Color(0xFF1C1E23), Color(0xFFFFFFFF),
)

val LocalNeo = staticCompositionLocalOf { NeoLight }

@Composable
fun NeoTheme(content: @Composable () -> Unit) {
    val base = if (isSystemInDarkTheme()) NeoDark else NeoLight
    val context = LocalContext.current
    val panel = Color(com.neorbit.ui.UiHelper.panel(context))
    val colors = NeoColors(base.bg, base.ink, base.mut, base.card, base.stroke, panel, base.onPanel)
    CompositionLocalProvider(LocalNeo provides colors, content = content)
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
        NeoStyle.Body -> TextStyle(fontFamily = archivo(400, 100f))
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
