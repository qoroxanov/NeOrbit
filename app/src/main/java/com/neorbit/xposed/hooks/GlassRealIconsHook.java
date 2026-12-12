package com.neorbit.xposed.hooks;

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

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Repaints the launcher's own app icons as glass: a translucent rounded plate with a white glyph, no widgets needed.
 *
 * Only the pixels of the icon bitmap are swapped, the drawable object stays the same, so the launcher's casts, bounds,
 * badges and labels keep working. The plate is painted (no live blur of the wallpaper). Off by default; the launcher
 * has to be restarted after a change.
 * In the dark theme OriginOS inverts the colours an app paints with, so the plate is written as pixels, not drawn.
 */
public class GlassRealIconsHook {

    private static final String TAG = "GlassIcons";
    private static final int TAG_GLASS = 0x4e4f4703; // view tag key: live glass already set up on this icon
    private static final Set<Drawable> sDone = Collections.newSetFromMap(new WeakHashMap<>());
    private static int sLogged = 0;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            XposedHelpers.findAndHookMethod("com.bbk.launcher2.icon.ItemIcon", lpparam.classLoader, "setCompoundDrawables",
                    Drawable.class, Drawable.class, Drawable.class, Drawable.class, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                repaint((View) param.thisObject, (Drawable) param.args[1]);
                            } catch (Throwable t) {
                                if (sLogged++ < 10) FileDiag.log(TAG, "repaint failed: " + t);
                            }
                        }
                    });
        } catch (Throwable t) {
            XposedBridge.log("NeOrigin-" + TAG + ": " + t);
        }
    }

    private static void repaint(View icon, Drawable d) {
        if (!(d instanceof BitmapDrawable) || icon.getClass().getName().contains("Folder")) return;
        Bundle cfg = ConfigReader.getConfig(null);
        if (cfg == null || !cfg.getBoolean(ConfigConstants.KEY_OOS7_REAL_ICONS, false)) return;
        synchronized (sDone) {
            if (sDone.contains(d)) return;
        }
        String pkg = packageOf(icon);
        if (pkg != null) {
            paint(icon, (BitmapDrawable) d, pkg);
            return;
        }
        // the icon gets its picture before its app info: try again once the launcher has finished binding it
        icon.post(() -> {
            try {
                String late = packageOf(icon);
                if (late == null) return; // unknown app: leave its own icon rather than draw a muddy glyph
                paint(icon, (BitmapDrawable) d, late);
                icon.invalidate();
            } catch (Throwable t) {
                FileDiag.log(TAG, "late repaint failed: " + t);
            }
        });
    }

    /** The icon's app: the launcher's info object names it in one of several ways, depending on the item kind. */
    private static String packageOf(View icon) {
        Object info = null;
        try {
            info = XposedHelpers.callMethod(icon, "getInfo");
        } catch (Throwable ignored) {}
        String pkg = packageOf(info);
        return pkg != null ? pkg : packageOf(icon.getTag());
    }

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

    private static void paint(View icon, BitmapDrawable d, String pkg) {
        synchronized (sDone) {
            if (sDone.contains(d)) return;
        }
        Bitmap source = d.getBitmap();
        if (source == null || source.getWidth() < 48) return;
        Bitmap mine = glass(icon, source, pkg);
        XposedHelpers.callMethod(d, "setBitmap", mine);
        synchronized (sDone) {
            sDone.add(d);
        }
    }

    /**
     * Real OriginOS glass under the icon: the same VivoBlurRender material as the dock, limited by setMaterialRegion to
     * the square the icon bitmap occupies, so the label area below it stays clear.
     */
    private static void liveGlass(View icon, RectF plate, int bmpW, int bmpH) {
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
        final float wide = plate.width() / Math.max(1f, bmpW), tall = plate.height() / Math.max(1f, bmpH);
        final float left = plate.left / Math.max(1f, bmpW), top0 = plate.top / Math.max(1f, bmpH);
        icon.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int vw = r - l, vh = b - t;
            if (vw <= 0 || vh <= 0) return;
            Drawable top = ((android.widget.TextView) v).getCompoundDrawables()[1];
            if (top == null) return;
            // the launcher draws the icon bitmap at its own offset, not centred in the cell
            float dw = top.getIntrinsicWidth(), dh = top.getIntrinsicHeight();
            // the launcher draws the icon at (getIconToDrawablePaddingLeft, getPaddingTop); its own padding-top getter is 0 here
            float x = num(v, "getIconToDrawablePaddingLeft", (vw - dw) / 2f);
            float y = v.getPaddingTop();
            RectF region = new RectF(x + left * dw, y + top0 * dh, x + (left + wide) * dw, y + (top0 + tall) * dh);
            if (sLogged++ < 5) FileDiag.log(TAG, "view=" + vw + "x" + vh + " pad=" + v.getPaddingLeft() + "," + v.getPaddingTop()
                    + "," + v.getPaddingRight() + "," + v.getPaddingBottom() + " drawable=" + dw + "x" + dh
                    + " iconPad=" + num(v, "getIconToDrawablePaddingLeft", -1) + "," + num(v, "getIconToDrawablePaddingTop", -1)
                    + " region=" + region, 40);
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

    private static boolean inFolder(View icon) {
        for (android.view.ViewParent p = icon.getParent(); p != null; p = p.getParent()) {
            if (p.getClass().getName().contains("Folder")) return true;
        }
        return false;
    }

    private static float clamp(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    /**
     * A painted glass plate, written pixel by pixel: in the dark theme OriginOS inverts the colours an app paints
     * with, which would turn a white plate black, while bitmap pixels are left alone.
     */
    private static void paintPlate(Bitmap out, RectF plate, int w) {
        int h = out.getHeight();
        float radius = Math.min(plate.width(), plate.height()) * 0.28f;
        float rim = Math.max(1.5f, w / 100f);
        float cx = plate.centerX(), cy = plate.centerY();
        float halfW = plate.width() / 2f - radius, halfH = plate.height() / 2f - radius;
        int[] dst = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float dx = Math.max(Math.abs(x + 0.5f - cx) - halfW, 0f);
                float dy = Math.max(Math.abs(y + 0.5f - cy) - halfH, 0f);
                float dist = (float) Math.sqrt(dx * dx + dy * dy) - radius; // <0 inside the rounded rect
                float inside = clamp(0.5f - dist);
                if (inside <= 0f) continue;
                float down = (y - plate.top) / Math.max(1f, plate.height());
                float a = (0x55 + (0x2A - 0x55) * down) * inside;        // glass body, brighter at the top
                float ring = clamp(rim / 2f - Math.abs(dist + rim / 2f)); // a lit edge just inside the border
                a += (0xCC - 0x60 * down) * ring;
                int alpha = Math.min(255, Math.round(a));
                if (alpha > 0) dst[y * w + x] = (alpha << 24) | 0x00FFFFFF;
            }
        }
        out.setPixels(dst, 0, w, 0, 0, w, h);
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

    private static Bitmap glass(View icon, Bitmap source, String pkg) {
        Bitmap soft = source.getConfig() == Bitmap.Config.HARDWARE ? source.copy(Bitmap.Config.ARGB_8888, false) : source;
        int w = soft.getWidth(), h = soft.getHeight();
        // the plate goes where the icon's own shape was, inside whatever shadow margin the launcher baked in
        int x0 = w, y0 = h, x1 = -1, y1 = -1;
        int[] px = new int[w * h];
        soft.getPixels(px, 0, w, 0, 0, w, h);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (Color.alpha(px[y * w + x]) > 200) {
                    if (x < x0) x0 = x;
                    if (x > x1) x1 = x;
                    if (y < y0) y0 = y;
                    if (y > y1) y1 = y;
                }
            }
        }
        if (x1 <= x0 || y1 <= y0) return source;
        RectF plate = new RectF(x0, y0, x1 + 1, y1 + 1);
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setDensity(source.getDensity());
        Canvas c = new Canvas(out);
        if (inFolder(icon)) {
            paintPlate(out, plate, w); // a folder draws its own container, the system material does not reach inside it
        } else {
            liveGlass(icon, plate, w, h); // on the desktop the plate is the system's own live glass, behind the view
        }
        Bitmap glyph = glyph(icon, soft, pkg);
        float side = Math.min(plate.width(), plate.height()) * 0.62f;
        c.drawBitmap(glyph, null, new RectF(plate.centerX() - side / 2, plate.centerY() - side / 2,
                plate.centerX() + side / 2, plate.centerY() + side / 2), new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
        return out;
    }

    /**
     * White glyph, the same way the 1x1 glass widget draws it: our hand-drawn one for the detailed system apps, else the
     * app's own adaptive icon (monochrome layer first). Without a package it is cut out of the launcher bitmap.
     */
    private static Bitmap glyph(View icon, Bitmap shown, String pkg) {
        Drawable app = null;
        if (pkg != null) {
            try {
                int own = GlassSpec.ownGlyph(pkg);
                if (own != 0) {
                    Drawable mine = icon.getContext().createPackageContext("com.neorbit", 0).getDrawable(own);
                    Bitmap b = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888);
                    mine.setBounds(19, 19, 173, 173);
                    mine.draw(new Canvas(b));
                    return white(b); // the launcher's theme can recolour a vector, so force it
                }
                app = icon.getContext().getPackageManager().getApplicationIcon(pkg);
            } catch (Throwable t) {
                if (sLogged++ < 10) FileDiag.log(TAG, "icon of " + pkg + ": " + t);
            }
        }
        if (app == null) app = new BitmapDrawable(icon.getResources(), shown);
        boolean mono = android.os.Build.VERSION.SDK_INT >= 33 && app instanceof android.graphics.drawable.AdaptiveIconDrawable
                && ((android.graphics.drawable.AdaptiveIconDrawable) app).getMonochrome() != null;
        Bitmap glyph = GlassSpec.transparentGlyph(app, 192, true);
        return mono ? white(glyph) : GlassSpec.tintShaded(glyph, Color.WHITE);
    }

    private static Bitmap white(Bitmap shape) {
        int w = shape.getWidth(), h = shape.getHeight();
        int[] a = new int[w * h];
        shape.getPixels(a, 0, w, 0, 0, w, h);
        for (int i = 0; i < a.length; i++) a[i] = (a[i] & 0xFF000000) | 0x00FFFFFF;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(a, 0, w, 0, 0, w, h);
        return out;
    }
}
