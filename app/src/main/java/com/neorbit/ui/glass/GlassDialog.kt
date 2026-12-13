// Look after the Backdrop Catalog's Dialog demo (Kyant0/AndroidLiquidGlass, Apache-2.0).
package com.neorbit.ui.glass

import android.app.Activity
import android.content.Context
import android.content.DialogInterface
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.ComponentDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import com.neorbit.R

/** Confirmation dialog on liquid glass, called the same way as AlertDialog.Builder. */
class GlassDialog(private val context: Context) {
    private var title = ""
    private var message = ""
    private var positive: Pair<String, DialogInterface.OnClickListener?>? = null
    private var negative: Pair<String, DialogInterface.OnClickListener?>? = null

    fun setTitle(value: CharSequence) = apply { title = value.toString() }
    fun setMessage(value: CharSequence) = apply { message = value.toString() }
    fun setPositiveButton(label: CharSequence, listener: DialogInterface.OnClickListener?) =
        apply { positive = label.toString() to listener }
    fun setNegativeButton(label: CharSequence, listener: DialogInterface.OnClickListener?) =
        apply { negative = label.toString() to listener }

    fun show() {
        if (UiDesign.material || !UiDesign.navGlass) {
            // Material Design, or the Liquid Glass switch is off: the ordinary dialog
            com.neorbit.ui.UiHelper.showStyled(
                android.app.AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .setTitle(title).setMessage(message)
                    .setPositiveButton(positive?.first, positive?.second)
                    .setNegativeButton(negative?.first, negative?.second))
            return
        }
        val dialog = ComponentDialog(context, android.R.style.Theme_Translucent_NoTitleBar)
        val source = (context as Activity).findViewById<FrameLayout>(R.id.content_frame)
        val white = Color(context.getColor(R.color.text_primary))
        val accent = Color(context.getColor(R.color.accent_mint))
        val base = Color(context.getColor(R.color.bg_main))

        val view = ComposeView(context)
        view.setContent {
            val host = LocalView.current
            val backdrop = remember {
                WindowBackdrop { canvas ->
                    // the two windows need not start at the same point of the screen
                    val mine = IntArray(2).also(host::getLocationOnScreen)
                    val theirs = IntArray(2).also(source.rootView::getLocationOnScreen)
                    canvas.translate((theirs[0] - mine[0]).toFloat(), (theirs[1] - mine[1]).toFloat())
                    canvas.drawColor(context.getColor(R.color.bg_main))
                    paintScreens(canvas, source)
                }
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(0.62f))
                    .pointerInput(Unit) { detectTapGestures { dialog.cancel() } },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    Modifier
                        .padding(28.dp)
                        .widthIn(max = 420.dp)
                        .fillMaxWidth()
                        // taps on the panel must not reach the scrim
                        .pointerInput(Unit) { detectTapGestures {} }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { RoundedRectangle(36.dp) },
                            effects = {
                                vibrancy()
                                blur(8.dp.toPx())
                                lens(24.dp.toPx(), 48.dp.toPx(), depthEffect = true)
                            },
                            onDrawSurface = { drawRect(base.copy(0.9f)) }
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    BasicText(title, style = TextStyle(white, 20.sp, FontWeight.Bold))
                    BasicText(
                        message,
                        Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                        style = TextStyle(white.copy(0.92f), 15.sp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOfNotNull(negative, positive).forEach { button ->
                            val primary = button === positive
                            val which =
                                if (primary) DialogInterface.BUTTON_POSITIVE else DialogInterface.BUTTON_NEGATIVE
                            LiquidButton(
                                {
                                    dialog.dismiss()
                                    button.second?.onClick(dialog, which)
                                },
                                backdrop,
                                Modifier.weight(1f),
                                tint = if (primary) accent else Color.Unspecified,
                                surfaceColor = if (primary) Color.Unspecified else Color.White.copy(0.18f)
                            ) {
                                BasicText(
                                    button.first,
                                    style = TextStyle(if (primary) Color.Black else white, 14.sp, FontWeight.Bold),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
        dialog.setContentView(view)
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dialog.show()
    }
}
