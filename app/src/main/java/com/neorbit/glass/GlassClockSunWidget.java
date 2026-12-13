package com.neorbit.glass;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.text.format.DateFormat;
import android.widget.RemoteViews;

import com.neorbit.ConfigConstants;
import com.neorbit.R;
import com.neorbit.ui.Localization;

import java.util.Date;
import java.util.TimeZone;

/**
 * Glass card "clock and sunrise" 4x1 with the shared card styling (see GlassClockWidget). Time and date are TextClocks;
 * the sun arc and the next sun event are drawn at every update (every 30 minutes) from the coordinates in the settings,
 * Tashkent by default. Tap opens the Clock app or NeOrbit, like the clock card.
 */
public class GlassClockSunWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) update(ctx, mgr, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle options) {
        update(ctx, mgr, id);
    }

    public static void refreshAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        for (int id : mgr.getAppWidgetIds(new ComponentName(ctx, GlassClockSunWidget.class))) update(ctx, mgr, id);
    }

    public static void update(Context ctx, AppWidgetManager mgr, int id) {
        SharedPreferences cfg = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        float d = ctx.getResources().getDisplayMetrics().density;
        Bundle o = mgr.getAppWidgetOptions(id);
        float wDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 300), 200);
        float hDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 70), 40);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_glass_clocksun);
        rv.setImageViewBitmap(R.id.card_anchors, GlassClockWidget.overlay(Math.round(wDp * d), Math.round(hDp * d)));

        double lat = cfg.getFloat(ConfigConstants.KEY_OOS7_LAT, 41.2995f), lon = cfg.getFloat(ConfigConstants.KEY_OOS7_LON, 69.2401f);
        long now = System.currentTimeMillis();
        TimeZone tz = TimeZone.getDefault();
        long[] today = SunTimes.compute(lat, lon, now, tz);
        String label;
        float frac;
        if (today[0] < 0 || today[1] < 0) {
            label = "";
            frac = 0.5f;
        } else if (now < today[0]) {
            label = Localization.get("sun_rise") + " " + DateFormat.getTimeFormat(ctx).format(new Date(today[0]));
            frac = 0f;
        } else if (now < today[1]) {
            label = Localization.get("sun_set") + " " + DateFormat.getTimeFormat(ctx).format(new Date(today[1]));
            frac = (float) (now - today[0]) / (today[1] - today[0]);
        } else {
            long[] next = SunTimes.compute(lat, lon, now + 86400000L, tz);
            label = Localization.get("sun_rise") + " " + (next[0] < 0 ? "" : DateFormat.getTimeFormat(ctx).format(new Date(next[0])));
            frac = 1f;
        }
        boolean dark = GlassClockWidget.darkText(ctx, cfg);
        rv.setImageViewBitmap(R.id.card_arc, arc(Math.round(96 * d), Math.round(46 * d), frac, dark ? 0xFF16181D : 0xFFFFFFFF, d));
        rv.setTextViewText(R.id.card_badge, label);

        Intent tap = TapAction.custom(ctx, cfg, "clocksun");
        if (tap == null && cfg.getInt(ConfigConstants.KEY_OOS7_CLOCK_TAP, 0) == 0) {
            ResolveInfo ri = ctx.getPackageManager().resolveActivity(new Intent(AlarmClock.ACTION_SHOW_ALARMS), 0);
            if (ri != null && ri.activityInfo != null) {
                tap = ctx.getPackageManager().getLaunchIntentForPackage(ri.activityInfo.packageName);
            }
        }
        if (tap == null) tap = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        if (tap != null) {
            PendingIntent pi = PendingIntent.getActivity(ctx, id, tap,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            rv.setOnClickPendingIntent(R.id.card_anchors, pi);
            rv.setOnClickPendingIntent(R.id.card_root, pi);
            rv.setOnClickPendingIntent(R.id.card_big, pi);
            rv.setOnClickPendingIntent(R.id.card_small, pi);
            rv.setOnClickPendingIntent(R.id.card_arc, pi);
            rv.setOnClickPendingIntent(R.id.card_badge, pi);
        }

        GlassClockWidget.styleCard(ctx, rv, cfg, wDp, hDp, new int[]{R.id.card_big, R.id.card_small, R.id.card_badge});
        mgr.updateAppWidget(id, rv);
    }

    /** The day arc: a half circle over a horizon line and the sun as a dot at its place between sunrise and sunset. */
    private static Bitmap arc(int w, int h, float frac, int color, float d) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setColor(color);
        p.setAlpha(110);
        float pad = 6 * d, r = Math.min((w - 2 * pad) / 2f, h - pad - 4 * d), cx = w / 2f, base = h - 4 * d;
        c.drawArc(new RectF(cx - r, base - r, cx + r, base + r), 180, 180, false, p);
        c.drawLine(cx - r - 3 * d, base, cx + r + 3 * d, base, p);
        double a = Math.PI * (1 - frac);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFC94D);
        p.setAlpha(255);
        c.drawCircle((float) (cx + r * Math.cos(a)), (float) (base - r * Math.sin(a)), 4.5f * d, p);
        return bmp;
    }
}
