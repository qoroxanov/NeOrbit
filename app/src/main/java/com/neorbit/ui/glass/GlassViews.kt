// Android View wrappers around the controls, so the Java screens keep one small API.
package com.neorbit.ui.glass

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.material.materialswitch.MaterialSwitch
import com.neorbit.R
import kotlin.math.abs
import kotlin.math.roundToInt

fun interface OnToggle {
    fun onToggle(checked: Boolean)
}

class LiquidSwitch(context: Context) : AbstractComposeView(context) {
    private var on by mutableStateOf(false)
    private var active by mutableStateOf(true)
    private var listener: OnToggle? = null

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

    override fun dispatchTouchEvent(event: MotionEvent): Boolean =
        isEnabled && super.dispatchTouchEvent(event)

    private fun select(value: Boolean) {
        if (!isEnabled || value == on) return
        on = value
        listener?.onToggle(value)
    }

    @Composable
    override fun Content() {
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

    // a held button must not turn into a scroll of the screen
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) parent?.requestDisallowInterceptTouchEvent(true)
        return super.dispatchTouchEvent(event)
    }

    @Composable
    override fun Content() {
        // a filled pill in the accent colour, or a tonal one without a tint
        val fill = if (tint.isSpecified) tint else Color(context.getColor(R.color.bg_surface_inset))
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
    }
}
