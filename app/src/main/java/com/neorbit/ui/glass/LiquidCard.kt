package com.neorbit.ui.glass

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import android.view.ViewTreeObserver
import androidx.annotation.RequiresApi
import com.neorbit.R

/** Replaces the card's painted background with real refraction of the wallpaper (Android 13+). */
object LiquidCard {
    @JvmStatic
    fun apply(view: View, radiusDp: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        view.background = LiquidDrawable(view, radiusDp * view.resources.displayMetrics.density)
    }
}

/** Where the wallpaper lies in window coordinates: the content frame, or the screen if there is none. */
internal fun wallpaperBounds(view: View, out: IntArray) {
    val frame = view.rootView.findViewById<View>(R.id.content_frame)
    if (frame != null) {
        frame.getLocationInWindow(out)
        out[2] = frame.width
        out[3] = frame.height
    } else {
        out[0] = 0
        out[1] = 0
        out[2] = view.resources.displayMetrics.widthPixels
        out[3] = view.resources.displayMetrics.heightPixels
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class LiquidDrawable(private val view: View, private val radius: Float) : Drawable() {
    private val density = view.resources.displayMetrics.density
    private val wallpaper = view.context.getDrawable(R.drawable.bg_orbit_canvas)!!
    private val node = RenderNode("liquidCard")
    private val lens = RuntimeShader(LENS)
    private val clip = Path()
    private val rect = RectF()
    private val surface = Paint().apply { color = 0x33101C30 }
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f * density
    }
    private val location = IntArray(2)
    private val frame = IntArray(4)
    private var drawnX = 0
    private var drawnY = 0

    // scrolling and screen transitions move the card without redrawing it
    private val onPreDraw = ViewTreeObserver.OnPreDrawListener {
        view.getLocationInWindow(location)
        if (location[0] != drawnX || location[1] != drawnY) view.invalidate()
        true
    }

    init {
        val listener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = v.viewTreeObserver.addOnPreDrawListener(onPreDraw)
            override fun onViewDetachedFromWindow(v: View) = v.viewTreeObserver.removeOnPreDrawListener(onPreDraw)
        }
        view.addOnAttachStateChangeListener(listener)
        if (view.isAttachedToWindow) listener.onViewAttachedToWindow(view)
    }

    override fun onBoundsChange(bounds: android.graphics.Rect) {
        if (bounds.isEmpty) return
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        rect.set(0f, 0f, w, h)
        clip.reset()
        clip.addRoundRect(rect, radius, radius, Path.Direction.CW)
        node.setPosition(0, 0, bounds.width(), bounds.height())
        lens.setFloatUniform("size", w, h)
        lens.setFloatUniform("radius", radius)
        lens.setFloatUniform("band", 22f * density)
        lens.setFloatUniform("amount", 34f * density)
        node.setRenderEffect(
            RenderEffect.createChainEffect(
                RenderEffect.createRuntimeShaderEffect(lens, "content"),
                RenderEffect.createBlurEffect(2f * density, 2f * density, Shader.TileMode.CLAMP)
            )
        )
        // light catches the top left and bottom right edges
        rim.shader = LinearGradient(
            0f, 0f, w, h,
            intArrayOf(0xB3FFFFFF.toInt(), 0x1AFFFFFF, 0x1AFFFFFF, 0x66FFFFFF),
            floatArrayOf(0f, 0.3f, 0.7f, 1f), Shader.TileMode.CLAMP
        )
    }

    override fun draw(canvas: Canvas) {
        if (bounds.isEmpty) return
        view.getLocationInWindow(location)
        drawnX = location[0]
        drawnY = location[1]
        canvas.save()
        canvas.clipPath(clip)
        // RenderNode needs a hardware canvas; a software draw keeps just the tint and rim
        if (canvas.isHardwareAccelerated) {
            wallpaperBounds(view, frame)
            val recording = node.beginRecording()
            recording.translate((frame[0] - drawnX).toFloat(), (frame[1] - drawnY).toFloat())
            wallpaper.setBounds(0, 0, frame[2], frame[3])
            wallpaper.draw(recording)
            node.endRecording()
            canvas.drawRenderNode(node)
        }
        canvas.drawPaint(surface)
        canvas.restore()
        // the stroke is centered on its path, so keep half of it inside the bounds
        val half = rim.strokeWidth / 2
        canvas.drawRoundRect(half, half, rect.right - half, rect.bottom - half, radius - half, radius - half, rim)
    }

    override fun getOutline(outline: Outline) = outline.setRoundRect(bounds, radius)
    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    private companion object {
        // rounded-rectangle lens: the rim bends what is behind it, with a little color fringe
        const val LENS = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float band;
uniform float amount;

half4 main(float2 coord) {
    float2 p = coord - size * 0.5;
    float2 q = abs(p) - (size * 0.5 - float2(radius));
    float sd = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
    float t = clamp(1.0 + sd / band, 0.0, 1.0);
    if (t <= 0.0) return content.eval(coord);
    float bend = 1.0 - sqrt(1.0 - t * t);
    float2 n = (q.x > 0.0 || q.y > 0.0) ? normalize(max(q, 0.0))
        : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
    float2 d = n * sign(p) * bend * amount;
    half4 c = content.eval(coord - d);
    c.r = content.eval(coord - d * 1.12).r;
    c.b = content.eval(coord - d * 0.88).b;
    return c;
}"""
    }
}
