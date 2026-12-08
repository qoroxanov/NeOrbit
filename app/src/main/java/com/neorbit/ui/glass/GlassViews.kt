// Android View wrappers around the Backdrop Catalog components, so the Java screens can use them.
package com.neorbit.ui.glass

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.widget.FrameLayout
import android.widget.ScrollView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.material.materialswitch.MaterialSwitch
import com.kyant.backdrop.Backdrop
import com.neorbit.R

fun interface OnToggle {
    fun onToggle(checked: Boolean)
}

fun interface OnTab {
    fun onTab(index: Int)
}

/** Backdrop painted by Android code; [paint] gets a canvas in window coordinates. */
// shortcut: ignores the glass element's own press scaling, invert layerBlock if the sample visibly swims
private class WindowBackdrop(private val paint: (Canvas) -> Unit) : Backdrop {
    override val isCoordinatesDependent = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?
    ) {
        val position = coordinates?.positionInWindow() ?: return
        drawIntoCanvas {
            val canvas = it.nativeCanvas
            canvas.save()
            canvas.translate(-position.x, -position.y)
            paint(canvas)
            canvas.restore()
        }
    }
}

/** The screen's own gradient, for controls that sit inside the scrolling content. */
private fun orbitBackdrop(context: Context): Backdrop {
    val background = context.getDrawable(R.drawable.bg_orbit_canvas)!!
    return WindowBackdrop { canvas ->
        val metrics = context.resources.displayMetrics
        background.setBounds(0, 0, metrics.widthPixels, metrics.heightPixels)
        background.draw(canvas)
    }
}

private fun Context.accent() = Color(getColor(R.color.accent_mint))

class LiquidSwitch(context: Context) : AbstractComposeView(context) {
    private var on by mutableStateOf(false)
    private var active by mutableStateOf(true)
    private var listener: OnToggle? = null

    companion object {
        private var glassLook by mutableStateOf(true)

        /** Live: every switch on screen swaps between the glass and the ordinary Material look. */
        @JvmStatic
        fun setGlass(enabled: Boolean) {
            glassLook = enabled
        }
    }

    fun isChecked() = on

    /** Does not notify the listener. */
    fun setChecked(value: Boolean) {
        on = value
    }

    fun toggle() = select(!on)

    fun setOnCheckedChangeListener(value: OnToggle?) {
        listener = value
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        active = enabled
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled) return false
        // a held toggle must not turn into a scroll of the screen
        if (glassLook && event.actionMasked == MotionEvent.ACTION_DOWN) parent?.requestDisallowInterceptTouchEvent(true)
        return super.dispatchTouchEvent(event)
    }

    private fun select(value: Boolean) {
        if (!isEnabled || value == on) return
        on = value
        listener?.onToggle(value)
    }

    // same footprint as the glass toggle, so rows do not jump when the setting changes
    @Composable
    private fun PlainSwitch() {
        Box(Modifier.size(92.dp, 56.dp), contentAlignment = Alignment.Center) {
            AndroidView(factory = { MaterialSwitch(it) }, update = { view ->
                view.setOnCheckedChangeListener(null)
                view.isChecked = on
                view.isEnabled = active
                view.contentDescription = this@LiquidSwitch.contentDescription
                view.setOnCheckedChangeListener { _, value -> select(value) }
            })
        }
    }

    @Composable
    override fun Content() {
        if (!glassLook) {
            PlainSwitch()
            return
        }
        val backdrop = remember { orbitBackdrop(context) }
        val selected = remember { { on } }
        LiquidToggle(
            selected, ::select, backdrop, context.accent(),
            // padding is part of the touch target and leaves room for the knob, which grows 1.5x
            Modifier
                .semantics(mergeDescendants = true) {
                    contentDescription = this@LiquidSwitch.contentDescription?.toString().orEmpty()
                    toggleableState = ToggleableState(on)
                    if (!active) disabled()
                    onClick { toggle(); true }
                }
                .padding(horizontal = 14.dp, vertical = 14.dp)
        )
    }
}

class LiquidTextButton @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AbstractComposeView(context, attrs) {

    private var label by mutableStateOf("")
    private var textColor = Color(context.getColor(R.color.text_primary))

    init {
        if (attrs != null) {
            // attribute ids must stay in ascending order
            val values = context.obtainStyledAttributes(
                attrs, intArrayOf(android.R.attr.textColor, android.R.attr.text)
            )
            textColor = Color(values.getColor(0, context.getColor(R.color.text_primary)))
            label = values.getString(1).orEmpty()
            values.recycle()
        }
    }

    fun setText(value: CharSequence) {
        label = value.toString()
    }

    @Composable
    override fun Content() {
        val backdrop = remember { orbitBackdrop(context) }
        Box(Modifier.padding(4.dp), propagateMinConstraints = true) {
            LiquidButton({ performClick() }, backdrop, surfaceColor = Color.White.copy(0.08f)) {
                BasicText(label, style = TextStyle(textColor, 14.sp, FontWeight.Bold))
            }
        }
    }
}

class LiquidNavBar @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AbstractComposeView(context, attrs) {

    private var labels by mutableStateOf(emptyList<String>())
    private var icons = IntArray(0)
    private var selected by mutableIntStateOf(0)
    private var frame by mutableIntStateOf(0)
    private var source: FrameLayout? = null
    private var listener: OnTab? = null
    private val onScroll = ViewTreeObserver.OnScrollChangedListener { refreshBackdrop() }

    fun setTabs(tabLabels: Array<String>, tabIcons: IntArray) {
        icons = tabIcons
        labels = tabLabels.toList()
    }

    fun getSelectedIndex() = selected

    fun setSelectedIndex(index: Int) {
        selected = index
    }

    fun setOnTabSelected(value: OnTab?) {
        listener = value
    }

    /** The frame whose screens are visible through the glass. */
    fun setSource(value: FrameLayout) {
        source = value
    }

    fun refreshBackdrop() {
        frame++
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        viewTreeObserver.addOnScrollChangedListener(onScroll)
    }

    override fun onDetachedFromWindow() {
        viewTreeObserver.removeOnScrollChangedListener(onScroll)
        super.onDetachedFromWindow()
    }

    private fun paintSource(canvas: Canvas) {
        frame // state read: redraws the glass after refreshBackdrop()
        val root = source ?: return
        val location = IntArray(2)
        root.getLocationInWindow(location)
        canvas.translate(location[0].toFloat(), location[1].toFloat())
        root.background?.draw(canvas)
        // only the screens: drawing the nav bars into their own backdrop would recurse
        for (i in 0 until root.childCount) {
            val screen = root.getChildAt(i)
            if (screen !is ScrollView || screen.visibility != View.VISIBLE) continue
            // Only the content: ScrollView.draw() also applies the stretch overscroll effect, and on a
            // recording canvas that stretches the glass layer being recorded, tabs inside it included.
            val content = screen.getChildAt(0) ?: continue
            canvas.save()
            canvas.translate(screen.x + content.x - screen.scrollX, screen.y + content.y - screen.scrollY)
            content.draw(canvas)
            canvas.restore()
        }
    }

    private fun userSelect(index: Int) {
        selected = index
        listener?.onTab(index)
    }

    @Composable
    override fun Content() {
        if (labels.isEmpty()) return
        val backdrop = remember { WindowBackdrop(::paintSource) }
        val selectedIndex = remember { { selected } }
        val white = ColorFilter.tint(Color.White)
        // room for the indicator, which grows past the 64dp bar while dragged
        Box(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            LiquidBottomTabs(
                selectedTabIndex = selectedIndex,
                // also fires after programmatic changes, which must not navigate again
                onTabSelected = { if (it != selected) userSelect(it) },
                backdrop = backdrop,
                accentColor = context.accent(),
                tabsCount = labels.size
            ) {
                labels.forEachIndexed { index, label ->
                    LiquidBottomTab({ userSelect(index) }) {
                        Image(painterResource(icons[index]), null, Modifier.size(22.dp), colorFilter = white)
                        BasicText(label, style = TextStyle(Color.White, 11.sp), maxLines = 1)
                    }
                }
            }
        }
    }
}
