package com.neorbit.xposed.hooks;

import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import com.neorbit.ConfigConstants;
import com.neorbit.GlassSpec;
import com.neorbit.xposed.ConfigReader;
import com.neorbit.xposed.FileDiag;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * OriginOS 7 live glass on the real workspace icons of com.bbk.launcher2, to match the OriginOS Studio
 * "live glass icons 1x1". The mechanism and presets come from the guide by OriginOS Studio (used with permission),
 * see {@link GlassSpec}.
 *
 * Per guide section 4: the material goes on the square icon view (not the whole ItemIcon, else it covers the label),
 * the glyph under it is made transparent so the refraction shows, all icons share one group with forceUpdateBg=false,
 * and setMaterial runs only on attach, never in onDraw. First version; the launcher must be restarted to revert.
 */
public class LiveGlassIconsHook {

    private static final String TAG = "LiveGlassIcons";
    private static final int TAG_DONE = 0x4e4f4702;
    private static int sLogged = 0;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.bbk.launcher2".equals(lpparam.packageName)) return;
        Class<?> itemIcon = XposedHelpers.findClassIfExists("com.bbk.launcher2.icon.ItemIcon", lpparam.classLoader);
        if (itemIcon == null) { FileDiag.log(TAG, "ItemIcon class not found"); return; }

        XC_MethodHook onAttach = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                try {
                    View item = (View) param.thisObject;
                    if (item.getTag(TAG_DONE) != null) return;
                    if (!ConfigReader.getConfig(null).getBoolean(ConfigConstants.KEY_OOS7_GLASS_ICONS, false)) return;
                    int style = ConfigReader.getConfig(null).getInt(ConfigConstants.KEY_OOS7_GLASS_STYLE, 0);
                    applyToIcon(item, style);
                    item.setTag(TAG_DONE, Boolean.TRUE);
                } catch (Throwable t) {
                    XposedBridge.log("NeOrigin-" + TAG + ": " + t);
                    FileDiag.log(TAG, "apply failed: " + t);
                }
            }
        };
        try { XposedHelpers.findAndHookMethod(itemIcon, "onAttachedToWindow", onAttach); }
        catch (Throwable t) { FileDiag.log(TAG, "hook onAttachedToWindow failed: " + t); }
    }

    private static void applyToIcon(View item, int style) {
        ImageView icon = findIconView(item);
        if (icon == null) { FileDiag.log(TAG, "icon view not found in " + item.getClass().getName()); return; }

        GlassSpec spec = GlassSpec.build(icon.getContext(), style);
        if (spec == null) return; // system blur off or super power saving

        // Transparent glyph so the glass refraction shows through the opaque app plate.
        Drawable src = icon.getDrawable();
        if (src != null) {
            int size = Math.max(icon.getWidth(), 1);
            if (size < 8) size = (int) (48 * icon.getResources().getDisplayMetrics().density);
            Bitmap glyph = GlassSpec.transparentGlyph(src, size);
            icon.setImageDrawable(new BitmapDrawable(icon.getResources(), glyph));
        }

        apply(icon, spec);
        icon.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int min = Math.min(r - l, b - t);
            if (min <= 0) return;
            apply(v, spec); // keep the circle sized to the icon
        });
    }

    private static void apply(View icon, GlassSpec spec) {
        int min = Math.min(icon.getWidth(), icon.getHeight());
        if (min <= 0) min = (int) (48 * icon.getResources().getDisplayMetrics().density);
        float radius = min * 0.5f; // full circle, like the Studio glass icons
        call(icon, "setMaterial", spec.material);
        call(icon, "setMaterialForceUpdateBg", false);
        call(icon, "setMaterialGroupID", 3);
        call(icon, "enableMaterialG2Style", false); // off for full circles, else G2 gives 45-degree teeth
        call(icon, "setMaterialCustomized", spec.customized);
        call(icon, "chooseMaterialBlurIteration", spec.iteration);
        call(icon, "setMaterialCornerRadius", radius);
        if (!spec.weak) {
            call(icon, "setGlassEffectCustomized", spec.refraction(Math.min(spec.refractionRange, min * 0.22f)));
            call(icon, "setGlassEffectInnerStrokeLight", spec.stroke);
        }
    }

    /** The square icon view inside an ItemIcon: an ImageView with a drawable, not the title. */
    private static ImageView findIconView(View v) {
        if (v instanceof ImageView && ((ImageView) v).getDrawable() != null) {
            String n = v.getClass().getName().toLowerCase();
            if (n.contains("icon") || n.contains("image")) return (ImageView) v;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (sLogged++ < 30) FileDiag.log(TAG, "child " + g.getChildAt(i).getClass().getName());
                ImageView hit = findIconView(g.getChildAt(i));
                if (hit != null) return hit;
            }
        }
        return null;
    }

    private static void call(View v, String name, Object arg) {
        try { XposedHelpers.callMethod(v, name, arg); }
        catch (Throwable t) { FileDiag.log(TAG, name + " failed: " + t); }
    }
}
