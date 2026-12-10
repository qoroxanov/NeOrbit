package com.neorbit.glass;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.widget.RemoteViews;

import com.neorbit.ConfigConstants;
import com.neorbit.GlassSpec;
import com.neorbit.R;

/**
 * Live glass icon 1x1: an app icon on a VivoBlurRender glass tile, as a home screen widget.
 *
 * The material parameters come from the guide by OriginOS Studio (used with the author's permission), see {@link GlassSpec}.
 * Widget pitfalls from the guide: the manifest meta-data, invisible alpha anchors in the glyph bitmap,
 * and the optics are set on every full update because the launcher drops them on a restart.
 */
public class GlassIconWidget extends AppWidgetProvider {

    static final String PREFS = "glass_icons";
    private static final int GLYPH_PX = 192;

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) update(ctx, mgr, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle options) {
        update(ctx, mgr, id);
    }

    @Override
    public void onDeleted(Context ctx, int[] ids) {
        SharedPreferences.Editor e = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        for (int id : ids) e.remove("pkg_" + id);
        e.apply();
    }

    public static void update(Context ctx, AppWidgetManager mgr, int id) {
        String pkg = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("pkg_" + id, null);
        if (pkg == null) return;

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_glass_icon);
        rv.setImageViewBitmap(R.id.glass_glyph, glyph(ctx, pkg));
        Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
        if (launch != null) {
            rv.setOnClickPendingIntent(R.id.glass_root, PendingIntent.getActivity(ctx, id, launch,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        }

        int style = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(ConfigConstants.KEY_OOS7_GLASS_STYLE, 0);
        GlassSpec spec = GlassSpec.build(ctx, style);
        if (spec != null) {
            Bundle o = mgr.getAppWidgetOptions(id);
            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            float minPx = Math.min(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 57),
                    o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 57)) * dm.density;
            float radius = minPx * 0.5f; // full circle, to match the OriginOS Studio glass icons

            int r = R.id.glass_root;
            rv.setBundle(r, "setMaterial", spec.material);
            rv.setBoolean(r, "setMaterialForceUpdateBg", false);
            rv.setInt(r, "setMaterialGroupID", 3);
            rv.setBoolean(r, "enableMaterialG2Style", false); // off for full circles, else G2 gives 45-degree teeth
            rv.setBundle(r, "setMaterialCustomized", spec.customized);
            rv.setInt(r, "chooseMaterialBlurIteration", spec.iteration);
            rv.setFloat(r, "setMaterialCornerRadius", radius);
            if (!spec.weak) {
                rv.setBundle(r, "setGlassEffectCustomized", spec.refraction(Math.min(spec.refractionRange, minPx * 0.22f)));
                rv.setBundle(r, "setGlassEffectInnerStrokeLight", spec.stroke);
            }
        }
        mgr.updateAppWidget(id, rv);
    }

    /** Transparent glyph: the adaptive foreground without a background plate, so the glass shows through. */
    private static Bitmap glyph(Context ctx, String pkg) {
        Bitmap bmp = Bitmap.createBitmap(GLYPH_PX, GLYPH_PX, Bitmap.Config.ARGB_8888);
        try {
            Drawable d = ctx.getPackageManager().getApplicationIcon(pkg);
            Canvas c = new Canvas(bmp);
            if (d instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) d).getForeground() != null) {
                Drawable fg = ((AdaptiveIconDrawable) d).getForeground();
                int q = GLYPH_PX / 4; // the visible part is the central 72 of 108 dp
                fg.setBounds(-q, -q, GLYPH_PX + q, GLYPH_PX + q);
                fg.draw(c);
            } else {
                int pad = GLYPH_PX / 10;
                d.setBounds(pad, pad, GLYPH_PX - pad, GLYPH_PX - pad);
                d.draw(c);
                stripBackground(bmp); // non-adaptive icon has its own plate; clear it so the glass shows through
            }
        } catch (Throwable ignored) {}
        // Invisible alpha anchors: two opposite corners and the middle of each side, otherwise the launcher's
        // native scanner shrinks the widget bounds to the logo.
        int e = GLYPH_PX - 1, m = GLYPH_PX / 2, anchor = Color.argb(2, 0, 0, 0);
        int[][] pts = {{0, 0}, {e, e}, {m, 0}, {m, e}, {0, m}, {e, m}};
        for (int[] p : pts) if (Color.alpha(bmp.getPixel(p[0], p[1])) == 0) bmp.setPixel(p[0], p[1], anchor);
        return bmp;
    }

    /** Flood fill from the edges, clearing the icon's uniform background so only the glyph stays opaque. */
    private static void stripBackground(Bitmap bmp) {
        int w = bmp.getWidth(), h = bmp.getHeight(), n = w * h;
        int[] px = new int[n];
        bmp.getPixels(px, 0, w, 0, 0, w, h);
        int bg = px[0];
        if (Color.alpha(bg) < 250) return; // already has transparency: nothing to strip
        boolean[] seen = new boolean[n];
        int[] stack = new int[n * 4]; // up to 4 neighbours pushed per pop before seen[] guards them
        int sp = 0;
        for (int x = 0; x < w; x++) { stack[sp++] = x; stack[sp++] = (h - 1) * w + x; }
        for (int y = 0; y < h; y++) { stack[sp++] = y * w; stack[sp++] = y * w + w - 1; }
        while (sp > 0) {
            int i = stack[--sp];
            if (i < 0 || i >= n || seen[i] || !near(px[i], bg)) continue;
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

    private static boolean near(int a, int b) {
        return Math.abs(Color.red(a) - Color.red(b)) + Math.abs(Color.green(a) - Color.green(b))
                + Math.abs(Color.blue(a) - Color.blue(b)) < 48 && Color.alpha(a) > 250;
    }
}
