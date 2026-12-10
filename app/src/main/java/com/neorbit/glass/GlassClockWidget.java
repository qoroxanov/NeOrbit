package com.neorbit.glass;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Intent;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.widget.RemoteViews;

import com.neorbit.ConfigConstants;
import com.neorbit.GlassSpec;
import com.neorbit.R;

/**
 * Glass card clock 2x1: the first widget with the OriginOS Studio "widget card styling".
 * Card styles: 0 live glass (VivoBlurRender), 1 plain dark, 2 accent, 3 no background.
 * The glass profile (follow system / clear / frosted / pure lens) is the shared one from the glass settings.
 *
 * The material parameters come from the guide by OriginOS Studio (used with the author's permission), see {@link GlassSpec}.
 */
public class GlassClockWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) update(ctx, mgr, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle options) {
        update(ctx, mgr, id);
    }

    /** Re-render every placed glass clock, called after the card style changed. */
    public static void refreshAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        for (int id : mgr.getAppWidgetIds(new ComponentName(ctx, GlassClockWidget.class))) update(ctx, mgr, id);
    }

    public static void update(Context ctx, AppWidgetManager mgr, int id) {
        SharedPreferences cfg = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        int card = cfg.getInt(ConfigConstants.KEY_OOS7_CARD_STYLE, 0);
        float d = ctx.getResources().getDisplayMetrics().density;
        Bundle o = mgr.getAppWidgetOptions(id);
        float wDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 150), 100);
        float hDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 70), 40);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_glass_clock);
        rv.setImageViewBitmap(R.id.card_anchors, anchors(Math.round(wDp * d), Math.round(hDp * d)));

        // Tap action from the NeOrbit settings: the system Clock app, or NeOrbit itself.
        Intent tap = TapAction.custom(ctx, cfg, "clock");
        if (tap == null && cfg.getInt(ConfigConstants.KEY_OOS7_CLOCK_TAP, 0) == 0) {
            // An implicit alarm intent sent in NeOrbit's name is refused by the vivo Clock, so find the clock app
            // through the system and open it with its own explicit launch intent.
            ResolveInfo ri = ctx.getPackageManager().resolveActivity(new Intent(AlarmClock.ACTION_SHOW_ALARMS), 0);
            if (ri != null && ri.activityInfo != null) {
                tap = ctx.getPackageManager().getLaunchIntentForPackage(ri.activityInfo.packageName);
            }
        }
        if (tap == null) tap = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        if (tap != null) {
            // The launcher ignores taps on the transparent anchor overlay, so the card and its texts carry the click.
            PendingIntent pi = PendingIntent.getActivity(ctx, id, tap,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            rv.setOnClickPendingIntent(R.id.card_anchors, pi);
            rv.setOnClickPendingIntent(R.id.card_root, pi);
            rv.setOnClickPendingIntent(R.id.card_time, pi);
            rv.setOnClickPendingIntent(R.id.card_date, pi);
        }

        styleCard(ctx, rv, cfg, wDp, hDp, new int[]{R.id.card_time, R.id.card_date});
        mgr.updateAppWidget(id, rv);
    }

    /** Card styling shared by the glass card widgets: text colours, plain/accent/none background, or live glass. */
    public static void styleCard(Context ctx, RemoteViews rv, SharedPreferences cfg, float wDp, float hDp, int[] texts) {
        int card = cfg.getInt(ConfigConstants.KEY_OOS7_CARD_STYLE, 0);
        float d = ctx.getResources().getDisplayMetrics().density;
        // Light glass needs dark text, dark glass and the dark styles need white.
        boolean night = (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        boolean darkText = (card == 0 || card == 3) && !night;
        for (int i = 0; i < texts.length; i++) {
            int base = darkText ? 0x16181D : 0xFFFFFF;
            rv.setTextColor(texts[i], (i == 0 ? 0xFF000000 : 0xCC000000) | base);
        }

        int r = R.id.card_root;
        if (card == 1) rv.setInt(r, "setBackgroundResource", R.drawable.bg_card_plain);
        else if (card == 2) rv.setInt(r, "setBackgroundResource", R.drawable.bg_card_accent);
        else rv.setInt(r, "setBackgroundResource", 0);

        if (card == 0) {
            GlassSpec spec = GlassSpec.build(ctx, cfg.getInt(ConfigConstants.KEY_OOS7_GLASS_STYLE, 0));
            if (spec != null) {
                float radius = Math.min(22f * d, Math.min(wDp, hDp) * d * 0.44f); // under 45% of the short side keeps G2 corners safe
                rv.setBundle(r, "setMaterial", spec.material);
                rv.setBoolean(r, "setMaterialForceUpdateBg", false);
                rv.setInt(r, "setMaterialGroupID", 3);
                rv.setBoolean(r, "enableMaterialG2Style", true);
                rv.setBundle(r, "setMaterialCustomized", spec.customized);
                rv.setInt(r, "chooseMaterialBlurIteration", spec.iteration);
                rv.setFloat(r, "setMaterialCornerRadius", radius);
                if (!spec.weak) {
                    rv.setBundle(r, "setGlassEffectCustomized", spec.refraction(spec.refractionRange));
                    rv.setBundle(r, "setGlassEffectInnerStrokeLight", spec.stroke);
                }
            }
        }
    }

    /** True when the card text must be dark: light glass or no background in the day theme. */
    public static boolean darkText(Context ctx, SharedPreferences cfg) {
        int card = cfg.getInt(ConfigConstants.KEY_OOS7_CARD_STYLE, 0);
        boolean night = (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        return (card == 0 || card == 3) && !night;
    }

    /** Near-invisible overlay (alpha 2 of 255 everywhere), see the clock. Public for the sibling widgets. */
    public static Bitmap overlay(int w, int h) { return anchors(w, h); }

    /**
     * An almost invisible overlay (alpha 2 of 255 everywhere). It carries the anchors on the widget edges, and because
     * the launcher ignores taps on fully transparent pixels, it also makes the whole card tappable.
     */
    private static Bitmap anchors(int w, int h) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bmp.eraseColor(Color.argb(2, 0, 0, 0));
        return bmp;
    }
}
