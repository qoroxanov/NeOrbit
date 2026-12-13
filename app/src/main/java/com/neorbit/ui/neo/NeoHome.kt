// Home screen in the new design, plus a View wrapper so the Java MainActivity can host it.
package com.neorbit.ui.neo

import android.content.Context
import android.util.AttributeSet
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

data class HomeTile(val screen: Int, val title: String, val desc: String)

/** status: 0 active, 1 core installed but not active yet, 2 core missing. */
data class HomeState(
    val status: Int,
    val kicker: String,
    val title: String,
    val pills: List<String>,
    val steps: List<String>,
    val sectionLabel: String,
    val allLabel: String,
    val tiles: List<HomeTile>,
)

fun interface ScreenOpener {
    fun open(screen: Int)
}

class NeoHomeView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AbstractComposeView(context, attrs) {
    private val state = mutableStateOf<HomeState?>(null)
    var opener: ScreenOpener? = null

    fun setHomeState(s: HomeState) {
        state.value = s
    }

    @Composable
    override fun Content() {
        val s = state.value ?: return
        NeoTheme { NeoHome(s) { opener?.open(it) } }
    }
}

private val GREEN = Color(0xFF19C37D)
private val AMBER = Color(0xFFFFB020)
private val RED = Color(0xFFFF5A6E)

@Composable
fun NeoHome(s: HomeState, open: (Int) -> Unit) {
    val c = LocalNeo.current
    Column(
        Modifier.fillMaxSize().background(c.bg).dotGrid(c.dot).padding(20.dp, 20.dp, 20.dp, 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        StatusTile(s)
        if (s.steps.isNotEmpty()) {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                s.steps.forEachIndexed { i, step ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NeoText("0${i + 1}", NeoStyle.Label, 12, c.acc, Modifier.width(22.dp))
                        NeoText(step, NeoStyle.Body, 15, c.ink)
                    }
                }
            }
        }
        s.tiles.getOrNull(0)?.let { WideTile(it, open) }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            s.tiles.drop(1).take(2).forEach { SmallTile(it, open, Modifier.weight(1f)) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            NeoText(s.sectionLabel, NeoStyle.Label, 12, c.mut, Modifier.weight(1f), maxLines = 1)
            NeoText(
                s.allLabel + " →", NeoStyle.Label, 12, c.acc,
                Modifier.clickable(role = Role.Button) { open(1) }.padding(start = 12.dp),
            )
        }
    }
}

@Composable
private fun StatusTile(s: HomeState) {
    val c = LocalNeo.current
    val dot = when (s.status) { 0 -> GREEN; 1 -> AMBER; else -> RED }
    Box(Modifier.fillMaxWidth().hardTile(c.invBg, c.edge)) {
        Canvas(Modifier.align(Alignment.TopEnd).offset(30.dp, (-30).dp).size(190.dp)) {
            for (r in floatArrayOf(0.46f, 0.33f, 0.20f)) {
                drawCircle(c.invFg.copy(alpha = 0.2f), size.width * r, style = Stroke(1.dp.toPx()))
            }
        }
        Box(Modifier.align(Alignment.TopEnd).padding(top = 26.dp, end = 42.dp).size(12.dp).background(dot, CircleShape))
        Column(Modifier.padding(16.dp).heightIn(min = 136.dp), verticalArrangement = Arrangement.SpaceBetween) {
            NeoText(s.kicker, NeoStyle.Label, 12, c.invFg.copy(alpha = 0.75f), Modifier.padding(end = 56.dp), maxLines = 2)
            Spacer(Modifier.height(20.dp))
            Column {
                NeoText(s.title, NeoStyle.Display, 38, c.invFg, maxLines = 2)
                if (s.pills.isNotEmpty()) {
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        s.pills.forEach { p ->
                            Box(Modifier.border(1.5.dp, c.invFg, RoundedCornerShape(20.dp)).padding(horizontal = 9.dp, vertical = 3.dp)) {
                                NeoText(p, NeoStyle.Label, 12, c.invFg, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WideTile(t: HomeTile, open: (Int) -> Unit) {
    val c = LocalNeo.current
    val st = moduleStyle(t.screen)
    Box(
        Modifier.fillMaxWidth().height(146.dp).hardTile(st.color, c.edge)
            .clickable(role = Role.Button) { open(t.screen) },
    ) {
        NeoIcon(st.icon, st.fg.copy(alpha = 0.16f), 110.dp, Modifier.align(Alignment.BottomEnd).offset(18.dp, 18.dp), 1.4f)
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                NeoIcon(st.icon, st.fg, 28.dp)
                if (t.screen == 3) MiniIsland()
            }
            Column {
                NeoText(t.title, NeoStyle.Title, 22, st.fg, maxLines = 1)
                NeoText(t.desc, NeoStyle.Body, 13, st.fg.copy(alpha = 0.85f), Modifier.padding(top = 3.dp), maxLines = 2)
            }
        }
    }
}

@Composable
private fun SmallTile(t: HomeTile, open: (Int) -> Unit, modifier: Modifier) {
    val c = LocalNeo.current
    val st = moduleStyle(t.screen)
    Box(
        modifier.height(136.dp).hardTile(st.color, c.edge).clickable(role = Role.Button) { open(t.screen) },
    ) {
        NeoIcon(st.icon, st.fg.copy(alpha = 0.16f), 110.dp, Modifier.align(Alignment.BottomEnd).offset(18.dp, 18.dp), 1.4f)
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            NeoIcon(st.icon, st.fg, 28.dp)
            Column {
                NeoText(t.title, NeoStyle.Title, 18, st.fg, maxLines = 1)
                NeoText(t.desc, NeoStyle.Body, 13, st.fg.copy(alpha = 0.85f), Modifier.padding(top = 3.dp), maxLines = 2)
            }
        }
    }
}

/** Decorative miniature of the island on its tile. */
@Composable
private fun MiniIsland() {
    Row(
        Modifier.width(132.dp).height(34.dp).clip(RoundedCornerShape(17.dp)).background(Color(0xFF101114)).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFFFF4B2B)))
        Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White))
        Row(Modifier.padding(end = 6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
            Box(Modifier.width(3.dp).height(8.dp).background(Color.White))
            Box(Modifier.width(3.dp).height(14.dp).background(Color.White))
            Box(Modifier.width(3.dp).height(10.dp).background(Color.White))
        }
    }
}
