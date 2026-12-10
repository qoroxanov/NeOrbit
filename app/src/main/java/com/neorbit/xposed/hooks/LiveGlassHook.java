package com.neorbit.xposed.hooks;

import android.content.ContentResolver;
import android.content.res.Configuration;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;

import com.neorbit.ConfigConstants;
import com.neorbit.xposed.ConfigReader;
import com.neorbit.xposed.FileDiag;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * OriginOS 7 "live glass" (VivoBlurRender, View OEM API) on the home screen dock of com.bbk.launcher2.
 *
 * The mechanism, its parameters and the STRONG / MEDIUM / PURE presets come from the guide
 * "OriginOS7-Liquid-Glass-Guide" by OriginOS Studio, used here with the author's permission.
 *
 * First version: only the dock. Icons need a transparent glyph under a square container (guide section 4),
 * which is the next step. Applied once on attach, the launcher has to be restarted after a settings change.
 */
public class LiveGlassHook {

    private static final String TAG = "LiveGlass";
    private static final int TAG_SIZE = 0x4e4f4701; // view tag key for the last "WxH" the glass was sized for
    private static int sLogged = 0;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.bbk.launcher2".equals(lpparam.packageName)) return;
        XposedHelpers.findAndHookMethod(View.class, "onAttachedToWindow", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    View v = (View) param.thisObject;
                    if (!(v instanceof ViewGroup) || !isDock(v)) return;
                    Bundle cfg = ConfigReader.getConfig(null);
                    if (cfg == null || !cfg.getBoolean(ConfigConstants.KEY_OOS7_GLASS, false)) return;
                    apply(v, cfg.getInt(ConfigConstants.KEY_OOS7_GLASS_STYLE, 0));
                } catch (Throwable t) {
                    XposedBridge.log("NeOrigin-" + TAG + ": " + t);
                    FileDiag.log(TAG, "attach failed: " + t);
                }
            }
        });
    }

    // shortcut: the dock is found by a view id / class name guess, tune it from the "dock candidate" log lines on the phone.
    private static boolean isDock(View v) {
        String cls = v.getClass().getSimpleName().toLowerCase();
        String id = "";
        try { if (v.getId() != View.NO_ID) id = v.getResources().getResourceEntryName(v.getId()).toLowerCase(); } catch (Throwable ignored) {}
        boolean hit = id.contains("hotseat") || id.startsWith("dock") || cls.contains("hotseat");
        if (hit && sLogged++ < 20) FileDiag.log(TAG, "dock candidate class=" + v.getClass().getName() + " id=" + id);
        return hit;
    }

    private static void apply(View v, int styleSetting) {
        ContentResolver cr = v.getContext().getContentResolver();
        // Respect the system: blur off or super power saving means no glass.
        if (Settings.System.getInt(cr, "realtime_blur_state", 1) == 0
                || Settings.System.getInt(cr, "power_save_type", 0) == 2) return;

        int sys = Settings.Secure.getInt(cr, "vivo_textures_effects_state", 0); // 0 strong, 1 medium, 2 weak
        // style: 1 strong, 2 medium, 3 pure; 0 follows the system
        int style = styleSetting != 0 ? styleSetting : (sys == 0 ? 1 : 2);
        boolean weak = styleSetting == 0 && sys == 2;
        boolean night = (v.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;

        boolean pure = style == 3, strong = style == 1;
        float blur = (strong || pure) ? 0.02f : 0.60f;
        int iter = (strong || pure) ? 4 : 1; // 2 is forbidden: soapy downscale

        Bundle m = new Bundle();
        m.putFloat("blurRadius", blur);
        m.putFloat("saturation", pure ? 20f : strong ? (night ? 40f : 20f) : (night ? 40f : 15f));
        m.putFloat("finalOpacity", 1.0f);
        m.putInt("finalFusion", 0);
        if (!pure) {
            // layer 1 / layer 2 tints, 24-bit RGB without the alpha byte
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

        Bundle material = new Bundle();
        material.putInt("style", 0);
        material.putInt("contentType", 2); // WORKSPACE: 1 would only work while dragging

        call(v, "setMaterial", material);
        call(v, "setMaterialForceUpdateBg", false);
        call(v, "setMaterialGroupID", 3);
        call(v, "setMaterialCustomized", m);
        call(v, "chooseMaterialBlurIteration", iter);

        if (!weak) {
            Bundle g = new Bundle();
            g.putFloat("refractionIntensity", pure ? 200f : 140f);
            g.putFloat("refractionRange", pure ? 90f : 60f);
            call(v, "setGlassEffectCustomized", g);

            Bundle s = new Bundle();
            s.putInt("color", 0xFFFFFFFF);
            s.putFloat("alpha", strong || pure ? 0.45f : 0.35f);
            s.putFloat("rotation", 0f);
            s.putFloat("lengthL", 1f);
            s.putFloat("lengthR", 1f);
            s.putInt("strokeWidth", 4);
            s.putFloat("saturation", strong || pure ? 0.40f : 0.25f);
            call(v, "setGlassEffectInnerStrokeLight", s);
        }

        // The corner radius needs the real size, so follow layout; this never re-runs setMaterial.
        final boolean refraction = !weak;
        v.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
            int w = r - l, h = b - t;
            String key = w + "x" + h;
            if (w <= 0 || h <= 0 || key.equals(view.getTag(TAG_SIZE))) return;
            view.setTag(TAG_SIZE, key);
            int min = Math.min(w, h);
            float radius = Math.min(28f * view.getResources().getDisplayMetrics().density, min * 0.44f);
            call(view, "setMaterialCornerRadius", radius);
            call(view, "enableMaterialG2Style", radius < min * 0.45f); // capsules get 45-degree teeth with G2
            if (refraction && min < 300 && radius >= min * 0.44f) {
                Bundle g = new Bundle(); // narrow circle: limit the range to avoid the hourglass effect
                g.putFloat("refractionIntensity", pure ? 200f : 140f);
                g.putFloat("refractionRange", Math.min(pure ? 90f : 60f, min * 0.22f));
                call(view, "setGlassEffectCustomized", g);
            }
            FileDiag.log(TAG, "glass applied " + key + " radius=" + radius);
        });
        v.requestLayout();
    }

    private static void call(View v, String name, Object arg) {
        try {
            XposedHelpers.callMethod(v, name, arg);
        } catch (Throwable t) {
            FileDiag.log(TAG, name + " failed: " + t);
        }
    }
}
