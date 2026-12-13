package com.neorbit.xposed.hooks;

import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.RemoteViews;
import android.widget.TextView;

import com.neorbit.ConfigConstants;
import com.neorbit.GlassSpec;
import com.neorbit.xposed.ConfigReader;
import com.neorbit.xposed.FileDiag;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Glass for other apps' widgets, the way the icons get it: live glass under the widget, its own flat background
 * hidden, dark text and dark one-colour glyphs turned white. Photos and coloured pictures stay.
 *
 * shortcut: a widget that paints its background and content into one picture keeps that background; only per-app
 * code could split them.
 */
public class GlassWidgetHook {

    private static final String TAG = "GlassWidgets";
    private static final int SAMPLE = 24;

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        XC_MethodHook restyle = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                AppWidgetHostView host = (AppWidgetHostView) param.thisObject;
                // posted: the new content has its size only after the layout pass
                host.post(() -> {
                    try {
                        apply(host);
                    } catch (Throwable t) {
                        FileDiag.log(TAG, "restyle failed: " + t);
                    }
                });
            }
        };
        XposedHelpers.findAndHookMethod(AppWidgetHostView.class, "onLayout",
                boolean.class, int.class, int.class, int.class, int.class, restyle);
        XposedHelpers.findAndHookMethod(AppWidgetHostView.class, "updateAppWidget", RemoteViews.class, restyle);
    }

    static boolean enabled() {
        Bundle cfg = ConfigReader.getConfig(null);
        return cfg != null && cfg.getBoolean(ConfigConstants.KEY_OOS7_GLASS_WIDGETS, false);
    }

    private static void apply(AppWidgetHostView host) {
        if (!enabled() || host.getWidth() <= 0 || host.getHeight() <= 0) return;
        AppWidgetProviderInfo info = host.getAppWidgetInfo();
        // our own widgets are glass already
        if (info == null || "com.neorbit".equals(info.provider.getPackageName())) return;
        Bundle cfg = ConfigReader.getConfig(null);
        int style = cfg.getInt(ConfigConstants.KEY_OOS7_GLASS_STYLE, 0);
        // system blur off: stripping the background would leave text floating on the wallpaper
        if (GlassSpec.build(host.getContext(), style) == null) return;
        host.setForceDarkAllowed(false); // the dark theme would turn the white text back to black
        LiveGlassHook.apply(host, style);
        restyle(host, host, false);
    }

    /** @param onColor an ancestor keeps a visible background, so its text already has its own contrast */
    private static void restyle(View v, View host, boolean onColor) {
        if (v != host) {
            boolean plate = v.getWidth() >= host.getWidth() * 0.85f && v.getHeight() >= host.getHeight() * 0.85f;
            Drawable bg = v.getBackground();
            if (bg != null) {
                if (plate) bg.mutate().setAlpha(0);
                else onColor = true;
            }
            if (v instanceof ImageView) picture((ImageView) v, plate);
            if (v instanceof TextView && !onColor) {
                int color = ((TextView) v).getCurrentTextColor();
                if (Color.luminance(color) < 0.5f) ((TextView) v).setTextColor(color | 0x00FFFFFF);
            }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) restyle(g.getChildAt(i), host, onColor);
        }
    }

    /** A flat picture behind the whole widget is its background; a small dark one-colour picture is a glyph. */
    private static void picture(ImageView view, boolean plate) {
        Drawable d = view.getDrawable();
        if (d == null) return;
        Bitmap sample = Bitmap.createBitmap(SAMPLE, SAMPLE, Bitmap.Config.ARGB_8888);
        Rect bounds = d.copyBounds();
        d.setBounds(0, 0, SAMPLE, SAMPLE);
        d.draw(new Canvas(sample));
        d.setBounds(bounds);
        int[] pixels = new int[SAMPLE * SAMPLE];
        sample.getPixels(pixels, 0, SAMPLE, 0, 0, SAMPLE, SAMPLE);
        float min = 1f, max = 0f, sum = 0f, colour = 0f;
        int painted = 0;
        float[] hsv = new float[3];
        for (int p : pixels) {
            if (Color.alpha(p) < 128) continue;
            float light = Color.luminance(p);
            min = Math.min(min, light);
            max = Math.max(max, light);
            sum += light;
            Color.colorToHSV(p, hsv);
            colour += hsv[1] * hsv[2];
            painted++;
        }
        if (painted == 0) return;
        boolean flat = max - min < 0.12f;
        if (plate) {
            if (flat) view.setImageAlpha(0);
        } else if (flat && colour / painted < 0.25f && sum / painted < 0.4f && painted < pixels.length * 0.9f) {
            view.setColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN);
        }
    }
}
