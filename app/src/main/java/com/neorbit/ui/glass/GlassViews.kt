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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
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
import com.kyant.backdrop.effects.runtimeShaderEffect
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.drawPlainBackdrop
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.layout.fillMaxSize
import android.os.Build
import kotlin.math.roundToInt
import kotlin.math.abs
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.key
import android.view.ViewConfiguration
import android.view.ViewGroup

/** The app-wide look: Liquid Glass (default) or plain Material Design. Compose state, so open screens follow it live. */
object UiDesign {
    @JvmStatic
    var material by mutableStateOf(false)

    /** The "Liquid Glass navigation" switch: while it is off the glass dialogs are replaced by ordinary ones too. */
    @JvmStatic
    var navGlass by mutableStateOf(true)
}

fun interface OnToggle {
    fun onToggle(checked: Boolean)
}

fun interface OnTab {
    fun onTab(index: Int)
}

/** Backdrop painted by Android code; [paint] gets a canvas in window coordinates. */
// shortcut: ignores the glass element's own press scaling, invert layerBlock if the sample visibly swims
internal class WindowBackdrop(private val paint: (Canvas) -> Unit) : Backdrop {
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

/** The visible screen of [root], in window coordinates. */
internal fun paintScreens(canvas: Canvas, root: FrameLayout) {
    val location = IntArray(2)
    root.getLocationInWindow(location)
    canvas.save()
    canvas.translate(location[0].toFloat(), location[1].toFloat())
    root.background?.draw(canvas)
    // only the screens: drawing the glass views into their own backdrop would recurse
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
    canvas.restore()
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

fun interface OnSlide {
    fun onSlide(value: Int)
}

/** Whole-number slider. The listener fires only for the user's own changes. */
class GlassSlider(context: Context) : AbstractComposeView(context) {
    private var current by mutableFloatStateOf(0f)
    private var range by mutableStateOf(0f..1f)
    private var listener: OnSlide? = null
    private var downX = 0f
    private var downY = 0f
    private var sideways = false

    fun setRange(min: Int, max: Int) {
        range = min.toFloat()..max.toFloat()
        current = current.coerceIn(range)
    }

    fun getProgress() = current.roundToInt()

    fun setProgress(value: Int) {
        current = value.toFloat().coerceIn(range)
    }

    fun setOnSlide(value: OnSlide?) {
        listener = value
    }

    private fun userSet(value: Float) {
        val before = getProgress()
        current = value.coerceIn(range)
        if (getProgress() != before) listener?.onSlide(getProgress())
    }

    // a sideways drag belongs to the slider, an up-down one to the screen's scroll
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                sideways = false
                parent?.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_MOVE -> if (!sideways) {
                val dx = abs(event.x - downX)
                val dy = abs(event.y - downY)
                val slop = ViewConfiguration.get(context).scaledTouchSlop
                if (dx > slop && dx >= dy) sideways = true
                // once the finger has rested on the slider, the screen stays put
                else if (dy > slop && event.eventTime - event.downTime < ViewConfiguration.getTapTimeout())
                    parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.dispatchTouchEvent(event)
    }

    @Composable
    override fun Content() {
        if (UiDesign.material) {
            // Material Design: the ordinary Material slider with whole steps
            val from = range.start
            val to = if (range.endInclusive > range.start) range.endInclusive else range.start + 1f
            AndroidView(
                modifier = Modifier.padding(horizontal = 4.dp),
                factory = { com.google.android.material.slider.Slider(it) },
                update = { view ->
                    view.clearOnChangeListeners()
                    view.valueFrom = from
                    view.valueTo = to
                    view.stepSize = 1f
                    view.value = current.coerceIn(from, to)
                    view.contentDescription = this@GlassSlider.contentDescription
                    view.addOnChangeListener { _, v, fromUser -> if (fromUser) userSet(v) }
                }
            )
            return
        }
        val backdrop = remember { orbitBackdrop(context) }
        val value = remember { { current } }
        // the drag animation keeps the range it was created with
        key(range) {
            LiquidSlider(
                value, ::userSet, range, 0.01f, backdrop, context.accent(),
                // room for the knob, which grows past the track while held
                Modifier
                    .padding(horizontal = 14.dp)
                    .semantics {
                        contentDescription = this@GlassSlider.contentDescription?.toString().orEmpty()
                        progressBarRangeInfo = ProgressBarRangeInfo(current, range)
                        setProgress { userSet(it); true }
                    }
            )
        }
    }
}

class LiquidTextButton @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AbstractComposeView(context, attrs) {

    private var label by mutableStateOf("")
    private var textColor by mutableStateOf(Color(context.getColor(R.color.text_primary)))
    private var tint by mutableStateOf(Color.Unspecified)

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

    fun setTextColor(color: Int) {
        textColor = Color(color)
    }

    /** Colored glass; 0 goes back to clear glass. */
    fun setTint(color: Int) {
        tint = if (color == 0) Color.Unspecified else Color(color)
    }

    // the pressed glass swells and follows the finger past this view's edges
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        clipChildren = false
        var holder = parent
        while (holder is ViewGroup && holder !is ScrollView) {
            holder.clipChildren = false
            holder.clipToPadding = false
            holder = holder.parent
        }
    }

    // a held button must not turn into a scroll of the screen
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) parent?.requestDisallowInterceptTouchEvent(true)
        return super.dispatchTouchEvent(event)
    }

    @Composable
    override fun Content() {
        if (UiDesign.material) {
            // Material Design: a filled pill in the accent colour, or a tonal one without a tint
            val fill = if (tint.isSpecified) tint else Color.White.copy(0.12f)
            Box(
                Modifier
                    .padding(4.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(fill)
                    .clickable { performClick() }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                BasicText(label, style = TextStyle(textColor, 14.sp, FontWeight.Bold, textAlign = TextAlign.Center))
            }
            return
        }
        val backdrop = remember { orbitBackdrop(context) }
        Box(Modifier.padding(4.dp), propagateMinConstraints = true) {
            val surface = if (tint.isSpecified) Color.Unspecified else Color.White.copy(0.08f)
            LiquidButton({ performClick() }, backdrop, tint = tint, surfaceColor = surface) {
                BasicText(label, style = TextStyle(textColor, 14.sp, FontWeight.Bold, textAlign = TextAlign.Center))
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
        source?.let { paintScreens(canvas, it) }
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

/** Progressive blur under the header, after the Backdrop Catalog demo. Android 13+. */
class GlassTopBlur @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AbstractComposeView(context, attrs) {

    private var frame by mutableIntStateOf(0)
    private var source: FrameLayout? = null
    private val onScroll = ViewTreeObserver.OnScrollChangedListener { refreshBackdrop() }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
    }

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

    @Composable
    override fun Content() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val backdrop = remember {
            WindowBackdrop { canvas ->
                frame // state read: redraws after a scroll
                source?.let { paintScreens(canvas, it) }
            }
        }
        val tint = Color(context.getColor(R.color.bg_main))
        Box(
            Modifier
                .fillMaxSize()
                .drawPlainBackdrop(
                    backdrop = backdrop,
                    shape = { RectangleShape },
                    effects = {
                        blur(6.dp.toPx())
                        runtimeShaderEffect("AlphaMask", ALPHA_MASK, "content") {
                            setFloatUniform("size", size.width, size.height)
                            setColorUniform("tint", tint)
                        }
                    }
                )
        )
    }

    private companion object {
        const val ALPHA_MASK = """
uniform shader content;
uniform float2 size;
layout(color) uniform half4 tint;

half4 main(float2 coord) {
    float a = smoothstep(size.y, size.y * 0.3, coord.y);
    return mix(content.eval(coord) * a, tint * a, 0.6);
}"""
    }
}
