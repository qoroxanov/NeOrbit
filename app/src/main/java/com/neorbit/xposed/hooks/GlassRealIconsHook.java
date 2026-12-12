package com.neorbit.xposed.hooks;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;

import com.neorbit.ConfigConstants;
import com.neorbit.GlassSpec;
import com.neorbit.xposed.ConfigReader;
import com.neorbit.xposed.FileDiag;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Glass app icons on the home screen: every icon becomes a white glyph with real OriginOS live glass behind it.
 *
 * The glyph is swapped inside the launcher's own icon cache, so the desktop, the dock, folder previews and open
 * folders all show it. The plate is the system material (VivoBlurRender) limited by setMaterialRegion to the icon's
 * square, so the label area below it stays clear. Icons inside a folder get the same treatment.
 *
 * Off by default; the launcher has to be restarted after a change.
 */
public class GlassRealIconsHook {

    private static final String TAG = "GlassIcons";
    private static final int TAG_RETRY = 0x4e4f4704; // view tag key: the icon was already re-set once, waiting for its app info
    private static final int TAG_GLASS = 0x4e4f4703; // view tag key: live glass already set up on this icon
    private static final int GLYPH_PX = 192;
    private static final int PLATE = 0x2AFFFFFF; // barely visible over the live glass, enough to give the icon its shape

    private static final Map<String, Bitmap> sGlyphs = new ConcurrentHashMap<>();    // app + size -> white glyph
    private static int sLogged = 0;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            // every icon the launcher shows comes from this cache: desktop, dock, folder previews, open folders
            Class<?> info = XposedHelpers.findClass("com.bbk.launcher2.launcherCommon.mode.e", lpparam.classLoader);
            XposedHelpers.findAndHookMethod("com.bbk.launcher2.icon.data.iconcache.IconManager", lpparam.classLoader,
                    "getBitmap", info, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                if (!enabled()) return;
                                Bitmap src = (Bitmap) param.getResult();
                                String pkg = packageOf(param.args[0]);
                                if (src == null || pkg == null || src.getWidth() < 48) return;
                                param.setResult(glyphIcon(src, pkg));
                            } catch (Throwable t) {
                                FileDiag.log(TAG, "icon cache failed: " + t);
                            }
                        }
                    });
            // the closed folder draws its preview from the drawable form of the same cache
            XposedHelpers.findAndHookMethod("com.bbk.launcher2.icon.data.iconcache.IconManager", lpparam.classLoader,
                    "getDrawable", info, new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            try {
                                if (!enabled()) return;
                                Object res = param.getResult();
                                String pkg = packageOf(param.args[0]);
                                if (!(res instanceof BitmapDrawable) || pkg == null) return;
                                Bitmap src = ((BitmapDrawable) res).getBitmap();
                                if (src == null || src.getWidth() < 48) return;
                                Bitmap glyph = glyphIcon(src, pkg);
                                if (glyph != src) param.setResult(new BitmapDrawable(null, glyph));
                            } catch (Throwable t) {
                                FileDiag.log(TAG, "icon cache drawable failed: " + t);
                            }
                        }
                    });
        } catch (Throwable t) {
            XposedBridge.log("NeOrigin-" + TAG + ": icon cache: " + t);
        }
        try {
            XposedHelpers.findAndHookMethod("com.bbk.launcher2.icon.ItemIcon", lpparam.classLoader, "setCompoundDrawables",
                    Drawable.class, Drawable.class, Drawable.class, Drawable.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                Drawable swap = plate((View) param.thisObject, (Drawable) param.args[1]);
                                if (swap != null) param.args[1] = swap;
                            } catch (Throwable t) {
                                FileDiag.log(TAG, "plate failed: " + t);
                            }
                        }
                    });
        } catch (Throwable t) {
            XposedBridge.log("NeOrigin-" + TAG + ": " + t);
        }
    }

    private static boolean enabled() {
        Bundle cfg = ConfigReader.getConfig(null);
        return cfg != null && cfg.getBoolean(ConfigConstants.KEY_OOS7_REAL_ICONS, false);
    }

    /**
     * The icon becomes a white glyph; behind it goes live glass, or, inside a folder, a painted plate.
     * The launcher keeps its own cached bitmaps, so the swap happens here as well as in the icon cache.
     */
    private static Drawable plate(View icon, Drawable d) {
        if (!(d instanceof BitmapDrawable) || !enabled()) return null;
        Bitmap b = ((BitmapDrawable) d).getBitmap();
        if (b == null || b.getWidth() < 48) return null;
        String pkg = packageOf(infoOf(icon));
        if (pkg == null) {
            // the icon gets its picture before its app info: set it again once the launcher has bound the item
            if (icon.getTag(TAG_RETRY) != null) return null;
            icon.setTag(TAG_RETRY, Boolean.TRUE);
            icon.post(() -> {
                try {
                    android.widget.TextView tv = (android.widget.TextView) icon;
                    Drawable[] c = tv.getCompoundDrawables();
                    tv.setCompoundDrawables(c[0], c[1], c[2], c[3]);
                } catch (Throwable ignored) {}
            });
            return null;
        }
        liveGlass(icon);
        Bitmap glyph = glyphIcon(b, pkg);
        // keep the launcher's own drawable and swap only its pixels: with a drawable of another class the closing
        // animation lost the icon's rectangle and collapsed into a stripe
        if (glyph != b) XposedHelpers.callMethod(d, "setBitmap", glyph);
        return null;
    }

    private static Object infoOf(View icon) {
        try {
            return XposedHelpers.callMethod(icon, "getInfo");
        } catch (Throwable ignored) {
            return icon.getTag();
        }
    }

    /**
     * Real OriginOS glass under the icon: the same VivoBlurRender material as the dock, limited by setMaterialRegion to
     * the square the icon is drawn in, so the label area below it stays clear.
     */
    private static void liveGlass(View icon) {
        if (icon.getTag(TAG_GLASS) != null) return;
        icon.setTag(TAG_GLASS, Boolean.TRUE);
        Bundle cfg = ConfigReader.getConfig(null);
        GlassSpec spec = GlassSpec.build(icon.getContext(), cfg == null ? 0 : cfg.getInt(ConfigConstants.KEY_OOS7_GLASS_STYLE, 0));
        if (spec == null) return; // system blur off or super power saving
        call(icon, "setMaterial", spec.material);
        call(icon, "setMaterialForceUpdateBg", false);
        call(icon, "setMaterialGroupID", 3);
        call(icon, "setMaterialCustomized", spec.customized);
        call(icon, "chooseMaterialBlurIteration", spec.iteration);
        if (!spec.weak) {
            call(icon, "setGlassEffectCustomized", spec.refraction(spec.refractionRange));
            call(icon, "setGlassEffectInnerStrokeLight", spec.stroke);
        }
        icon.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int vw = r - l, vh = b - t;
            if (vw <= 0 || vh <= 0) return;
            Drawable top = ((android.widget.TextView) v).getCompoundDrawables()[1];
            if (top == null) return;
            // the launcher draws the icon at (getIconToDrawablePaddingLeft, getPaddingTop), not centred in the cell
            float dw = top.getIntrinsicWidth(), dh = top.getIntrinsicHeight();
            float x = num(v, "getIconToDrawablePaddingLeft", (vw - dw) / 2f);
            RectF region = new RectF(x, v.getPaddingTop(), x + dw, v.getPaddingTop() + dh);
            float radius = Math.min(region.width(), region.height()) * 0.28f;
            call(v, "setMaterialCornerRadius", radius);
            call(v, "enableMaterialG2Style", true);
            try {
                XposedHelpers.callMethod(v, "setMaterialRegion", region, radius);
            } catch (Throwable t2) {
                FileDiag.log(TAG, "setMaterialRegion failed: " + t2);
            }
        });
        icon.requestLayout();
    }

    /** The cached app icon as a white glyph on a transparent square, built once per app and size. */
    private static Bitmap glyphIcon(Bitmap src, String pkg) {
        String key = pkg + "@" + src.getWidth();
        Bitmap done = sGlyphs.get(key);
        if (done != null) return done;
        if (sGlyphs.containsValue(src)) return src;
        Bitmap out = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        out.setDensity(src.getDensity());
        float side = Math.min(src.getWidth(), src.getHeight()) * 0.62f;
        float cx = src.getWidth() / 2f, cy = src.getHeight() / 2f;
        // a faint rounded square under the glyph: the launcher takes the shape of its open/close animation from the
        // icon's painted pixels, and with a bare glyph the closing window collapsed into the glyph's outline
        faintPlate(out);
        new Canvas(out).drawBitmap(glyph(src, pkg), null,
                new RectF(cx - side / 2, cy - side / 2, cx + side / 2, cy + side / 2),
                new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
        sGlyphs.put(key, out);
        return out;
    }

    /** Written as pixels, not drawn: the dark theme inverts painted colours. */
    private static void faintPlate(Bitmap out) {
        int w = out.getWidth(), h = out.getHeight();
        float radius = Math.min(w, h) * 0.28f, halfW = w / 2f - radius, halfH = h / 2f - radius;
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float dx = Math.max(Math.abs(x + 0.5f - w / 2f) - halfW, 0f);
                float dy = Math.max(Math.abs(y + 0.5f - h / 2f) - halfH, 0f);
                if (dx * dx + dy * dy <= radius * radius) px[y * w + x] = PLATE;
            }
        }
        out.setPixels(px, 0, w, 0, 0, w, h);
    }

    /**
     * White glyph, the same way the 1x1 glass widget draws it: our own drawing for the detailed system apps, else the
     * app's adaptive icon (monochrome layer first). Without the app it is cut out of the launcher's own bitmap.
     */
    private static Bitmap glyph(Bitmap shown, String pkg) {
        Context ctx = android.app.AndroidAppHelper.currentApplication();
        Drawable app = null;
        if (ctx != null && pkg != null) {
            try {
                int own = GlassSpec.ownGlyph(pkg);
                if (own != 0) {
                    Drawable mine = ctx.createPackageContext("com.neorbit", 0).getDrawable(own);
                    Bitmap b = Bitmap.createBitmap(GLYPH_PX, GLYPH_PX, Bitmap.Config.ARGB_8888);
                    mine.setBounds(GLYPH_PX / 10, GLYPH_PX / 10, GLYPH_PX * 9 / 10, GLYPH_PX * 9 / 10);
                    mine.draw(new Canvas(b));
                    return white(b); // the launcher's theme can recolour a vector, so force it
                }
                app = ctx.getPackageManager().getApplicationIcon(pkg);
            } catch (Throwable t) {
                if (sLogged++ < 10) FileDiag.log(TAG, "icon of " + pkg + ": " + t);
            }
        }
        if (app == null) app = new BitmapDrawable(null, shown);
        boolean mono = android.os.Build.VERSION.SDK_INT >= 33 && app instanceof android.graphics.drawable.AdaptiveIconDrawable
                && ((android.graphics.drawable.AdaptiveIconDrawable) app).getMonochrome() != null;
        Bitmap glyph = GlassSpec.transparentGlyph(app, GLYPH_PX, true);
        if (!mono && solid(glyph)) {
            Bitmap letter = letter(ctx, pkg);
            if (letter != null) return letter;
        }
        return mono ? white(glyph) : GlassSpec.tintShaded(glyph, Color.WHITE);
    }

    /** True when the glyph is one filled blob: such an icon reads as a white square once it is recoloured. */
    private static boolean solid(Bitmap glyph) {
        int w = glyph.getWidth(), h = glyph.getHeight();
        int[] a = new int[w * h];
        glyph.getPixels(a, 0, w, 0, 0, w, h);
        int on = 0, x0 = w, y0 = h, x1 = -1, y1 = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (Color.alpha(a[y * w + x]) <= 128) continue;
                on++;
                if (x < x0) x0 = x;
                if (x > x1) x1 = x;
                if (y < y0) y0 = y;
                if (y > y1) y1 = y;
            }
        }
        if (x1 <= x0 || y1 <= y0) return false;
        // a filled rectangle: every corner of the box is painted and almost nothing inside it is empty
        boolean corners = Color.alpha(a[y0 * w + x0]) > 128 && Color.alpha(a[y0 * w + x1]) > 128
                && Color.alpha(a[y1 * w + x0]) > 128 && Color.alpha(a[y1 * w + x1]) > 128;
        return corners && on > 0.97f * (x1 - x0 + 1) * (y1 - y0 + 1);
    }

    /** The app's first letter, white, as the glyph. */
    private static Bitmap letter(Context ctx, String pkg) {
        try {
            CharSequence label = ctx.getPackageManager().getApplicationLabel(
                    ctx.getPackageManager().getApplicationInfo(pkg, 0));
            String text = label == null ? "" : label.toString().trim();
            if (text.isEmpty()) return null;
            Bitmap out = Bitmap.createBitmap(GLYPH_PX, GLYPH_PX, Bitmap.Config.ARGB_8888);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(Color.WHITE);
            p.setTextSize(GLYPH_PX * 0.72f);
            p.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD));
            p.setTextAlign(Paint.Align.CENTER);
            Paint.FontMetrics fm = p.getFontMetrics();
            new Canvas(out).drawText(text.substring(0, 1).toUpperCase(),
                    GLYPH_PX / 2f, GLYPH_PX / 2f - (fm.ascent + fm.descent) / 2f, p);
            return white(out); // the dark theme would invert a painted colour
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** Keeps the shape, forces the colour: a colour filter would be inverted in the dark theme. */
    private static Bitmap white(Bitmap shape) {
        int w = shape.getWidth(), h = shape.getHeight();
        int[] a = new int[w * h];
        shape.getPixels(a, 0, w, 0, 0, w, h);
        for (int i = 0; i < a.length; i++) a[i] = (a[i] & 0xFF000000) | 0x00FFFFFF;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(a, 0, w, 0, 0, w, h);
        return out;
    }

    /** The icon's app: the launcher's info object names it in one of several ways, depending on the item kind. */
    private static String packageOf(Object info) {
        if (info == null) return null;
        try {
            Object name = XposedHelpers.callMethod(info, "getPackageName");
            if (name instanceof String && !((String) name).isEmpty()) return (String) name;
        } catch (Throwable ignored) {}
        try {
            Object intent = XposedHelpers.callMethod(info, "getIntent");
            if (intent instanceof android.content.Intent) {
                android.content.ComponentName cn = ((android.content.Intent) intent).getComponent();
                if (cn != null) return cn.getPackageName();
            }
        } catch (Throwable ignored) {}
        // obfuscated builds keep the component behind a one-letter name: take any no-argument ComponentName getter
        for (java.lang.reflect.Method m : info.getClass().getMethods()) {
            if (m.getParameterTypes().length != 0 || m.getReturnType() != android.content.ComponentName.class) continue;
            try {
                android.content.ComponentName cn = (android.content.ComponentName) m.invoke(info);
                if (cn != null) return cn.getPackageName();
            } catch (Throwable ignored) {}
        }
        return null;
    }

    /** A launcher geometry getter, or the fallback when this build does not have it. */
    private static float num(View v, String method, float fallback) {
        try {
            return ((Number) XposedHelpers.callMethod(v, method)).floatValue();
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    private static void call(View v, String name, Object arg) {
        try {
            XposedHelpers.callMethod(v, name, arg);
        } catch (Throwable t) {
            FileDiag.log(TAG, name + " failed: " + t);
        }
    }
}
