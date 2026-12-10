package com.neorbit;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;

/**
 * Parameters of the OriginOS 7 live glass (VivoBlurRender, View OEM API): presets STRONG / MEDIUM / PURE
 * and the system switches that turn it off. Shared by the launcher hook and the glass widgets.
 *
 * Source: the guide "OriginOS7-Liquid-Glass-Guide" by OriginOS Studio, used with the author's permission.
 */
public final class GlassSpec {

    public Bundle material;   // setMaterial
    public Bundle customized; // setMaterialCustomized
    public int iteration;     // chooseMaterialBlurIteration (never 2: soapy)
    public boolean weak;      // no refraction and no inner stroke
    public boolean pure;
    public float refractionIntensity, refractionRange;
    public Bundle stroke;     // setGlassEffectInnerStrokeLight, null when weak

    private GlassSpec() {}

    public Bundle refraction(float range) {
        Bundle g = new Bundle();
        g.putFloat("refractionIntensity", refractionIntensity);
        g.putFloat("refractionRange", range);
        return g;
    }

    /** @param styleSetting 0 follows the system, 1 strong, 2 medium, 3 pure. Returns null when the system turned blur off. */
    public static GlassSpec build(Context ctx, int styleSetting) {
        ContentResolver cr = ctx.getContentResolver();
        if (Settings.System.getInt(cr, "realtime_blur_state", 1) == 0
                || Settings.System.getInt(cr, "power_save_type", 0) == 2) return null;

        int sys = Settings.Secure.getInt(cr, "vivo_textures_effects_state", 0); // 0 strong, 1 medium, 2 weak
        int style = styleSetting != 0 ? styleSetting : (sys == 0 ? 1 : 2);
        boolean night = (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;

        GlassSpec s = new GlassSpec();
        s.weak = styleSetting == 0 && sys == 2;
        s.pure = style == 3;
        boolean strong = style == 1, clear = strong || s.pure;
        s.iteration = clear ? 4 : 1;

        Bundle m = new Bundle();
        m.putFloat("blurRadius", clear ? 0.02f : 0.60f);
        m.putFloat("saturation", s.pure ? 20f : strong ? (night ? 40f : 20f) : (night ? 40f : 15f));
        m.putFloat("finalOpacity", 1.0f);
        m.putInt("finalFusion", 0);
        if (!s.pure) {
            // layer tints are 24-bit RGB, no alpha byte
            m.putInt("maskColor1", night ? 0x000000 : strong ? 0xE6E6E6 : 0xF2F2F2);
            m.putFloat("maskOpacity1", night ? (strong ? 0.35f : 0.40f) : 0.10f);
            m.putInt("maskFusion1", night ? 2 : 0);
            m.putInt("maskColor2", night ? 0xBFBFBF : strong ? 0x262626 : 0x1A1A1A);
            m.putFloat("maskOpacity2", night ? 0.08f : strong ? 0.10f : 0.30f);
            m.putInt("maskFusion2", night ? 0 : 7);
        }
        try { m.putFloat("maskOpacity3", Settings.Secure.getFloat(cr, "vivo.widget.material.launcher.alpha")); }
        catch (Throwable ignored) { m.putFloat("maskOpacity3", 0f); }
        m.putInt("maskColor3", 0);
        m.putInt("maskFusion3", 0);
        s.customized = m;

        s.material = new Bundle();
        s.material.putInt("style", 0);
        s.material.putInt("contentType", 2); // WORKSPACE: 1 only works while dragging

        s.refractionIntensity = s.pure ? 200f : 140f;
        s.refractionRange = s.pure ? 90f : 60f;
        if (!s.weak) {
            Bundle b = new Bundle();
            b.putInt("color", 0xFFFFFFFF);
            b.putFloat("alpha", clear ? 0.45f : 0.35f);
            b.putFloat("rotation", 0f);
            b.putFloat("lengthL", 1f);
            b.putFloat("lengthR", 1f);
            b.putInt("strokeWidth", 4);
            b.putFloat("saturation", clear ? 0.40f : 0.25f);
            s.stroke = b;
        }
        return s;
    }

    /**
     * A transparent glyph from an app icon so the glass shows through: the adaptive foreground without its
     * background plate, or, for a flat icon, the icon with its uniform background flood-filled away from the edges.
     */
    public static Bitmap transparentGlyph(Drawable d, int px) {
        return transparentGlyph(d, px, false);
    }

    /** preferMono: an icon that ships a monochrome layer (Android 13+) gives a clean silhouette for a recoloured glyph. */
    public static Bitmap transparentGlyph(Drawable d, int px, boolean preferMono) {
        Bitmap bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        try {
            Canvas c = new Canvas(bmp);
            if (preferMono && android.os.Build.VERSION.SDK_INT >= 33 && d instanceof AdaptiveIconDrawable
                    && ((AdaptiveIconDrawable) d).getMonochrome() != null) {
                Drawable mono = ((AdaptiveIconDrawable) d).getMonochrome();
                int q = px / 4;
                mono.setBounds(-q, -q, px + q, px + q);
                mono.draw(c);
                return bmp; // no plate to strip
            }
            if (d instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) d).getForeground() != null) {
                Drawable fg = ((AdaptiveIconDrawable) d).getForeground();
                int q = px / 4; // the visible part is the central 72 of 108 dp
                fg.setBounds(-q, -q, px + q, px + q);
                fg.draw(c);
            } else {
                int pad = px / 10;
                d.setBounds(pad, pad, px - pad, px - pad);
                d.draw(c);
            }
            stripBackground(bmp); // drop a flat plate from the edges, whether the foreground or a flat icon carries it
        } catch (Throwable ignored) {}
        return bmp;
    }

    /**
     * Flood fill from the edges, clearing a uniform background so only the glyph stays opaque. The plate colour is
     * sampled just inside the icon (an icon with rounded corners is transparent at the very corner), and already
     * transparent pixels let the fill pass, so a rounded-square icon loses its whole plate too.
     */
    public static void stripBackground(Bitmap bmp) {
        int w = bmp.getWidth(), h = bmp.getHeight(), n = w * h;
        int[] px = new int[n];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        int bg = 0;
        // the plate colour: the first opaque pixel met walking in from the middle of each side
        for (int k = 0; k < 4 && Color.alpha(bg) < 250; k++) {
            for (int t = 0; t < w / 3; t++) {
                int x = k == 0 ? t : k == 1 ? w - 1 - t : w / 2, y = k == 2 ? t : k == 3 ? h - 1 - t : h / 2;
                int c = px[y * w + x];
                if (Color.alpha(c) >= 250) { bg = c; break; }
            }
        }
        if (Color.alpha(bg) < 250) return; // no opaque plate at all: nothing to strip
        boolean[] seen = new boolean[n];
        int[] stack = new int[n * 4]; // up to 4 neighbours pushed per pop before seen[] guards them
        int sp = 0;
        for (int x = 0; x < w; x++) { stack[sp++] = x; stack[sp++] = (h - 1) * w + x; }
        for (int y = 0; y < h; y++) { stack[sp++] = y * w; stack[sp++] = y * w + w - 1; }
        while (sp > 0) {
            int i = stack[--sp];
            if (i < 0 || i >= n || seen[i]) continue;
            if (Color.alpha(px[i]) >= 250 && !near(px[i], bg, 110)) continue; // glyph: within 110 of the plate colour covers a gradient plate
            seen[i] = true;
            px[i] = 0;
            int x = i % w;
            if (x > 0) stack[sp++] = i - 1;
            if (x < w - 1) stack[sp++] = i + 1;
            stack[sp++] = i - w;
            stack[sp++] = i + w;
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h);
    }

    private static boolean near(int a, int b, int tol) {
        return Math.abs(Color.red(a) - Color.red(b)) + Math.abs(Color.green(a) - Color.green(b))
                + Math.abs(Color.blue(a) - Color.blue(b)) < tol && Color.alpha(a) > 250;
    }
}
