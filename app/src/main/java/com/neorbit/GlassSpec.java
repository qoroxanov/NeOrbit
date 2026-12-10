package com.neorbit;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.Configuration;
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
}
