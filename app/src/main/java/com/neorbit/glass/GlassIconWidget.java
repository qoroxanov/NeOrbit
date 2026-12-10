package com.neorbit.glass;

import android.app.PendingIntent;
import android.app.WallpaperManager;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.widget.RemoteViews;

import com.neorbit.ConfigConstants;
import com.neorbit.GlassSpec;
import com.neorbit.R;

/**
 * Live glass icon 1x1: an app icon on a VivoBlurRender glass tile, as a home screen widget.
 *
 * The material parameters come from the guide by OriginOS Studio (used with the author's permission), see {@link GlassSpec}.
 * Widget pitfalls from the guide: the manifest meta-data, invisible alpha anchors on the real widget edges,
 * and the optics are set on every full update because the launcher drops them on a restart.
 * Options (glyph colour, shape, tile size, label) mirror the OriginOS Studio icon settings.
 */
public class GlassIconWidget extends AppWidgetProvider {

    static final String PREFS = "glass_icons";
    private static final int GLYPH_PX = 192;
    private static final float LABEL_DP = 16f; // room under the tile when the label is on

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

    /** Re-render every placed glass icon, called after an option changed. */
    public static void refreshAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        for (int id : mgr.getAppWidgetIds(new ComponentName(ctx, GlassIconWidget.class))) update(ctx, mgr, id);
    }

    public static void update(Context ctx, AppWidgetManager mgr, int id) {
        String pkg = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("pkg_" + id, null);
        if (pkg == null) return;

        SharedPreferences cfg = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        int color = cfg.getInt(ConfigConstants.KEY_OOS7_ICON_COLOR, 0);
        int shape = cfg.getInt(ConfigConstants.KEY_OOS7_ICON_SHAPE, 0);
        int sizeDp = cfg.getInt(ConfigConstants.KEY_OOS7_ICON_SIZE, 60);
        boolean label = cfg.getBoolean(ConfigConstants.KEY_OOS7_ICON_LABEL, false);

        float d = ctx.getResources().getDisplayMetrics().density;
        Bundle o = mgr.getAppWidgetOptions(id);
        float cellW = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 70), 60);
        float cellH = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 70), 60);
        float labelDp = label ? LABEL_DP : 0f;
        float tileDp = Math.min(sizeDp, Math.min(cellW, cellH - labelDp)); // the tile must fit above the label

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_glass_icon);
        rv.setImageViewBitmap(R.id.glass_glyph, glyph(ctx, pkg, cellW, cellH, tileDp, labelDp, color, label));
        Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
        if (launch != null) {
            rv.setOnClickPendingIntent(R.id.glass_glyph, PendingIntent.getActivity(ctx, id, launch,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            rv.setViewLayoutWidth(R.id.glass_root, tileDp, TypedValue.COMPLEX_UNIT_DIP);
            rv.setViewLayoutHeight(R.id.glass_root, tileDp, TypedValue.COMPLEX_UNIT_DIP);
            // a centred child with a bottom margin of L sits exactly L/2 higher: tile centre = (cell - L) / 2
            rv.setViewLayoutMargin(R.id.glass_root, RemoteViews.MARGIN_BOTTOM, labelDp, TypedValue.COMPLEX_UNIT_DIP);
        }

        int style = cfg.getInt(ConfigConstants.KEY_OOS7_GLASS_STYLE, 0);
        GlassSpec spec = GlassSpec.build(ctx, style);
        if (spec != null) {
            float tilePx = tileDp * d;
            float radius = tilePx * (shape == 0 ? 0.5f : shape == 1 ? 0.30f : 0.12f);

            int r = R.id.glass_root;
            rv.setBundle(r, "setMaterial", spec.material);
            rv.setBoolean(r, "setMaterialForceUpdateBg", false);
            rv.setInt(r, "setMaterialGroupID", 3);
            rv.setBoolean(r, "enableMaterialG2Style", shape != 0); // off for full circles, else G2 gives 45-degree teeth
            rv.setBundle(r, "setMaterialCustomized", spec.customized);
            rv.setInt(r, "chooseMaterialBlurIteration", spec.iteration);
            rv.setFloat(r, "setMaterialCornerRadius", radius);
            if (!spec.weak) {
                float range = shape == 0 ? Math.min(spec.refractionRange, tilePx * 0.22f) : spec.refractionRange;
                rv.setBundle(r, "setGlassEffectCustomized", spec.refraction(range));
                rv.setBundle(r, "setGlassEffectInnerStrokeLight", spec.stroke);
            }
        }
        mgr.updateAppWidget(id, rv);
    }

    /**
     * The glyph bitmap covers the whole widget cell, with the glyph centred in the glass tile and the invisible
     * alpha anchors on the real widget edges. Otherwise the launcher's native scanner (mTransparentRectF) shrinks the
     * widget bounds to the logo and the open/close animation starts from a wrong rect.
     */
    private static Bitmap glyph(Context ctx, String pkg, float cellW, float cellH, float tileDp,
                                float labelDp, int color, boolean label) {
        float d = ctx.getResources().getDisplayMetrics().density;
        int w = Math.round(cellW * d), h = Math.round(cellH * d);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        try {
            Canvas c = new Canvas(bmp);
            float cx = w / 2f, cy = (h - labelDp * d) / 2f;
            int g = Math.round(tileDp * 0.6f * d); // glyph is 60% of the tile, so the shape never crops it
            Integer tint = glyphTint(ctx, color);
            android.graphics.drawable.Drawable appIcon = ctx.getPackageManager().getApplicationIcon(pkg);
            int own = tint != null ? ownGlyph(pkg) : 0;
            Bitmap glyph;
            boolean mono = android.os.Build.VERSION.SDK_INT >= 33 && appIcon instanceof android.graphics.drawable.AdaptiveIconDrawable
                    && ((android.graphics.drawable.AdaptiveIconDrawable) appIcon).getMonochrome() != null;
            if (own != 0) {
                // a detailed system icon (photo-real lens, tray): draw a simple one-colour glyph instead
                glyph = Bitmap.createBitmap(GLYPH_PX, GLYPH_PX, Bitmap.Config.ARGB_8888);
                android.graphics.drawable.Drawable gd = ctx.getDrawable(own);
                int in = GLYPH_PX / 10;
                gd.setBounds(in, in, GLYPH_PX - in, GLYPH_PX - in);
                gd.draw(new Canvas(glyph));
                mono = true;
            } else {
                glyph = GlassSpec.transparentGlyph(appIcon, GLYPH_PX, tint != null);
            }
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
            if (tint != null && mono) {
                p.setColorFilter(new PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN)); // a clean silhouette: one flat colour
            } else if (tint != null) {
                glyph = GlassSpec.tintShaded(glyph, tint); // a coloured icon: keep its inner detail
            }
            c.drawBitmap(glyph, null, new Rect(Math.round(cx - g / 2f), Math.round(cy - g / 2f),
                    Math.round(cx + g / 2f), Math.round(cy + g / 2f)), p);
            if (label) {
                Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
                t.setColor(Color.WHITE);
                t.setTextSize(10f * d);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setTextAlign(Paint.Align.CENTER);
                t.setShadowLayer(2f * d, 0, 0, 0x99000000);
                CharSequence name = ctx.getPackageManager().getApplicationLabel(
                        ctx.getPackageManager().getApplicationInfo(pkg, 0));
                CharSequence fit = TextUtils.ellipsize(name, new android.text.TextPaint(t), w - 6f * d, TextUtils.TruncateAt.END);
                c.drawText(fit.toString(), cx, h - 3f * d, t);
            }
        } catch (Throwable ignored) {}
        int ex = w - 1, ey = h - 1, mx = w / 2, my = h / 2, anchor = Color.argb(2, 0, 0, 0);
        int[][] pts = {{0, 0}, {ex, ey}, {mx, 0}, {mx, ey}, {0, my}, {ex, my}};
        for (int[] p : pts) if (Color.alpha(bmp.getPixel(p[0], p[1])) == 0) bmp.setPixel(p[0], p[1], anchor);
        return bmp;
    }

    /** A hand-drawn glyph for system apps whose own icon is too detailed to recolour well; 0 when there is none. */
    private static int ownGlyph(String pkg) {
        switch (pkg) {
            case "com.android.camera": return R.drawable.glyph_camera;
            case "com.vivo.gallery": return R.drawable.glyph_gallery;
            case "com.vivo.wallet": return R.drawable.glyph_wallet;
            default: return 0;
        }
    }

    /** null keeps the icon colours; white crystal or a light wallpaper tint recolours the glyph. */
    private static Integer glyphTint(Context ctx, int mode) {
        if (mode == 1) return Color.WHITE;
        if (mode == 2) {
            try {
                android.app.WallpaperColors wc = WallpaperManager.getInstance(ctx)
                        .getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
                if (wc != null) {
                    int c = wc.getPrimaryColor().toArgb();
                    return Color.rgb((Color.red(c) + 255 * 2) / 3, (Color.green(c) + 255 * 2) / 3, (Color.blue(c) + 255 * 2) / 3);
                }
            } catch (Throwable ignored) {}
            return Color.WHITE;
        }
        return null;
    }
}
