package com.neorbit.glass;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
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
        rv.setImageViewBitmap(R.id.glass_glyph, glyph(ctx, pkg, mgr.getAppWidgetOptions(id)));
        Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
        if (launch != null) {
            rv.setOnClickPendingIntent(R.id.glass_glyph, PendingIntent.getActivity(ctx, id, launch,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        }

        int style = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(ConfigConstants.KEY_OOS7_GLASS_STYLE, 0);
        GlassSpec spec = GlassSpec.build(ctx, style);
        if (spec != null) {
            // The glass tile is a fixed 60dp square in the layout, so the circle radius is exact.
            float minPx = 60f * ctx.getResources().getDisplayMetrics().density;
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

    /**
     * The glyph bitmap covers the whole widget cell, with the glyph centred inside the 60dp glass tile and the
     * invisible alpha anchors on the real widget edges. Otherwise the launcher's native scanner
     * (mTransparentRectF) shrinks the widget bounds to the logo and the open/close animation starts from a wrong rect.
     */
    private static Bitmap glyph(Context ctx, String pkg, Bundle options) {
        float d = ctx.getResources().getDisplayMetrics().density;
        int w = Math.round(Math.max(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 70), 60) * d);
        int h = Math.round(Math.max(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 70), 60) * d);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        try {
            int g = Math.round(36f * d); // 60dp tile minus 12dp inset on each side
            Bitmap glyph = GlassSpec.transparentGlyph(ctx.getPackageManager().getApplicationIcon(pkg), GLYPH_PX);
            new android.graphics.Canvas(bmp).drawBitmap(glyph, null,
                    new android.graphics.Rect((w - g) / 2, (h - g) / 2, (w + g) / 2, (h + g) / 2), null);
        } catch (Throwable ignored) {}
        int ex = w - 1, ey = h - 1, mx = w / 2, my = h / 2, anchor = Color.argb(2, 0, 0, 0);
        int[][] pts = {{0, 0}, {ex, ey}, {mx, 0}, {mx, ey}, {0, my}, {ex, my}};
        for (int[] p : pts) if (Color.alpha(bmp.getPixel(p[0], p[1])) == 0) bmp.setPixel(p[0], p[1], anchor);
        return bmp;
    }
}
