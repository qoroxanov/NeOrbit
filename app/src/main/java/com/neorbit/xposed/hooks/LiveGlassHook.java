package com.neorbit.xposed.hooks;

import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import com.neorbit.ConfigConstants;
import com.neorbit.GlassSpec;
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
 * Only the dock plate (hotseat_background) gets the glass, once per view; the launcher has to be restarted after a settings change.
 */
public class LiveGlassHook {

    private static final String TAG = "LiveGlass";
    private static final int TAG_SIZE = 0x4e4f4701; // view tag key for the last "WxH" the glass was sized for
    private static final int TAG_APPLIED = 0x4e4f4702; // view tag key: glass already applied to this view
    private static int sLogged = 0;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.bbk.launcher2".equals(lpparam.packageName)) return;
        XposedHelpers.findAndHookMethod(View.class, "onAttachedToWindow", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    View v = (View) param.thisObject;
                    tint(v);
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

    /**
     * Lays a colour over app icons, folders and widgets: the view is drawn into its own layer and the colour is painted
     * onto its opaque pixels only. Read once on attach, so the launcher has to be restarted after a change.
     */
    private static void tint(View v) {
        boolean icon = isA(v, "com.bbk.launcher2.icon.ItemIcon") || isA(v, "com.bbk.launcher2.folder.OriginFolderIcon");
        boolean widget = !icon && v instanceof android.appwidget.AppWidgetHostView && !GlassWidgetHook.enabled();
        if (!icon && !widget) return;
        Bundle cfg = ConfigReader.getConfig(null);
        if (cfg == null || !cfg.getBoolean(icon ? ConfigConstants.KEY_OOS7_TINT_ICONS : ConfigConstants.KEY_OOS7_TINT_WIDGETS, false)) return;
        if (widget) {
            // our own glass widgets stay untouched: a layer would cut their live blur off from the wallpaper
            android.appwidget.AppWidgetProviderInfo info = ((android.appwidget.AppWidgetHostView) v).getAppWidgetInfo();
            if (info != null && "com.neorbit".equals(info.provider.getPackageName())) return;
        }
        int rgb = cfg.getInt(ConfigConstants.KEY_OOS7_TINT_COLOR, 0x4A5BFF) & 0xFFFFFF;
        int alpha = Math.max(0, Math.min(100, cfg.getInt(ConfigConstants.KEY_OOS7_TINT_LEVEL, 35))) * 255 / 100;
        Paint paint = new Paint();
        paint.setColorFilter(new PorterDuffColorFilter(alpha << 24 | rgb, PorterDuff.Mode.SRC_ATOP));
        v.setLayerType(View.LAYER_TYPE_HARDWARE, paint);
    }

    private static boolean isA(View v, String className) {
        for (Class<?> c = v.getClass(); c != null && c != View.class; c = c.getSuperclass()) {
            if (c.getName().equals(className)) return true;
        }
        return false;
    }

    // The launcher has several views with "hotseat" in the id or class (Hotseat, hotseat_background, HotseatCellLayout, the
    // library cell layout...); glass on all of them draws nested plates. Only the real plate view gets it.
    private static boolean isDock(View v) {
        String id = "";
        try { if (v.getId() != View.NO_ID) id = v.getResources().getResourceEntryName(v.getId()).toLowerCase(); } catch (Throwable ignored) {}
        boolean hit = "hotseat_background".equals(id);
        if (hit && sLogged++ < 20) FileDiag.log(TAG, "dock candidate class=" + v.getClass().getName() + " id=" + id);
        return hit;
    }

    static void apply(View v, int styleSetting) {
        if (v.getTag(TAG_APPLIED) != null) return; // already glassed: re-attach must not stack another layer
        v.setTag(TAG_APPLIED, Boolean.TRUE);
        final GlassSpec spec = GlassSpec.build(v.getContext(), styleSetting);
        if (spec == null) return; // system blur off or super power saving

        call(v, "setMaterial", spec.material);
        call(v, "setMaterialForceUpdateBg", false);
        call(v, "setMaterialGroupID", 3);
        call(v, "setMaterialCustomized", spec.customized);
        call(v, "chooseMaterialBlurIteration", spec.iteration);
        if (!spec.weak) {
            call(v, "setGlassEffectCustomized", spec.refraction(spec.refractionRange));
            call(v, "setGlassEffectInnerStrokeLight", spec.stroke);
        }

        // The corner radius needs the real size, so follow layout; this never re-runs setMaterial.
        v.addOnLayoutChangeListener((view, l, t, r, b, ol, ot, or, ob) -> {
            int w = r - l, h = b - t;
            String key = w + "x" + h;
            if (w <= 0 || h <= 0 || key.equals(view.getTag(TAG_SIZE))) return;
            view.setTag(TAG_SIZE, key);
            int min = Math.min(w, h);
            float radius = Math.min(28f * view.getResources().getDisplayMetrics().density, min * 0.44f);
            call(view, "setMaterialCornerRadius", radius);
            call(view, "enableMaterialG2Style", radius < min * 0.45f); // capsules get 45-degree teeth with G2
            if (!spec.weak && min < 300 && radius >= min * 0.44f) {
                // narrow circle: limit the range to avoid the hourglass effect
                call(view, "setGlassEffectCustomized", spec.refraction(Math.min(spec.refractionRange, min * 0.22f)));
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
