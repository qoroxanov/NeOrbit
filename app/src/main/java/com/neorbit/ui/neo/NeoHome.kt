// Home screen in the new design, plus a View wrapper so the Java MainActivity can host it.
package com.neorbit.ui.neo

import android.content.Context
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import android.util.AttributeSet
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

data class HomeTile(val screen: Int, val icon: Int, val title: String)

/** status: 0 active, 1 core installed but not active yet, 2 core missing. */
data class HomeState(
    val status: Int,
    val kicker: String,
    val title: String,
    val steps: List<String>,
    val sectionLabel: String,
    val editLabel: String,
    val tiles: List<HomeTile>,
)

fun interface ScreenOpener {
    fun open(screen: Int)
}

class NeoHomeView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AbstractComposeView(context, attrs) {
    private val state = mutableStateOf<HomeState?>(null)
    var opener: ScreenOpener? = null
    var onEdit: Runnable? = null

    fun setHomeState(s: HomeState) {
        state.value = s
    }

    @Composable
    override fun Content() {
        val s = state.value ?: return
        NeoTheme { NeoHome(s, { opener?.open(it) }) { onEdit?.run() } }
    }
}

private val GREEN = Color(0xFF19C37D)
private val AMBER = Color(0xFFFFB020)
private val RED = Color(0xFFFF5A6E)

@Composable
fun NeoHome(s: HomeState, open: (Int) -> Unit, edit: () -> Unit) {
    val c = LocalNeo.current
    Column(
        Modifier.fillMaxSize().background(c.bg).padding(20.dp, 8.dp, 20.dp, 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusCard(s)
        s.steps.forEachIndexed { i, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NeoText("0${i + 1}", NeoStyle.Label, 12, c.mut, Modifier.width(22.dp))
                NeoText(step, NeoStyle.Body, 15, c.ink)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            NeoText(s.sectionLabel, NeoStyle.Label, 12, c.mut, Modifier.weight(1f), maxLines = 1)
            NeoText(
                s.editLabel, NeoStyle.Label, 12, c.ink,
                Modifier.clickable(role = Role.Button, onClick = edit).padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
            )
        }
        s.tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { ModuleCard(it, open, Modifier.weight(1f)) }
            }
        }
    }
}

/** Black panel with the orbit motif; the dot is the only color on the screen. */
@Composable
private fun StatusCard(s: HomeState) {
    val c = LocalNeo.current
    val dot = when (s.status) { 0 -> GREEN; 1 -> AMBER; else -> RED }
    Box(Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(28.dp)).background(c.panel)) {
        Canvas(Modifier.matchParentSize()) {
            val center = Offset(size.width - 48.dp.toPx(), size.height * 0.55f)
            rotate(-18f, center) {
                drawOval(
                    c.onPanel.copy(alpha = 0.14f), center - Offset(110.dp.toPx(), 52.dp.toPx()),
                    Size(220.dp.toPx(), 104.dp.toPx()), style = Stroke(1.dp.toPx()),
                )
            }
            drawCircle(c.onPanel.copy(alpha = 0.08f), 30.dp.toPx(), center, style = Stroke(2.dp.toPx()))
            drawCircle(dot, 11.dp.toPx(), center)
        }
        Column(Modifier.padding(18.dp).heightIn(min = 120.dp), verticalArrangement = Arrangement.SpaceBetween) {
            NeoText(s.kicker, NeoStyle.Label, 12, c.onPanel.copy(alpha = 0.6f), maxLines = 2)
            NeoText(s.title, NeoStyle.Display, 36, c.onPanel, Modifier.padding(top = 28.dp, end = 72.dp), maxLines = 3)
        }
    }
}

@Composable
private fun ModuleCard(t: HomeTile, open: (Int) -> Unit, modifier: Modifier) {
    val c = LocalNeo.current
    val shape = RoundedCornerShape(22.dp)
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.95f else 1f, label = "press")
    Row(
        modifier.height(96.dp).graphicsLayer { scaleX = scale; scaleY = scale }.shadow(4.dp, shape).clip(shape).background(c.card)
            .border(1.dp, c.stroke, shape)
            .clickable(touch, LocalIndication.current, role = Role.Button) { open(t.screen) }.padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Image(painterResource(t.icon), null, Modifier.size(24.dp), colorFilter = ColorFilter.tint(c.ink))
        NeoText(t.title, NeoStyle.Title, 12, c.ink, maxLines = 2)
    }
}
