package com.neorbit.xposed.hooks;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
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
 * shortcut: in the dark theme the launcher dims the icon area, so the plate turns into dark glass and the glyph greys;
 * find the launcher's dimming pass if it should look the same in both themes.
 */
public class GlassRealIconsHook {

    private static final String TAG = "GlassIcons";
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
        XposedHelpers.callMethod(d, "setBitmap", glass(icon, source, pkg));
        synchronized (sDone) {
            sDone.add(d);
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
        float radius = Math.min(plate.width(), plate.height()) * 0.28f;
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        fill.setShader(new LinearGradient(0, plate.top, 0, plate.bottom, 0x55FFFFFF, 0x2AFFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(plate, radius, radius, fill);
        Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1.5f, w / 100f));
        rim.setShader(new LinearGradient(plate.left, plate.top, plate.right, plate.bottom,
                new int[]{0xCCFFFFFF, 0x22FFFFFF, 0x88FFFFFF}, null, Shader.TileMode.CLAMP));
        float inset = rim.getStrokeWidth() / 2f;
        c.drawRoundRect(new RectF(plate.left + inset, plate.top + inset, plate.right - inset, plate.bottom - inset),
                radius - inset, radius - inset, rim);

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
        Bitmap out = Bitmap.createBitmap(shape.getWidth(), shape.getHeight(), Bitmap.Config.ARGB_8888);
        Paint p = new Paint();
        p.setColorFilter(new android.graphics.PorterDuffColorFilter(Color.WHITE, android.graphics.PorterDuff.Mode.SRC_IN));
        new Canvas(out).drawBitmap(shape, 0, 0, p);
        return out;
    }
}
