package com.neorbit.glass;

import android.app.ActivityManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.Settings;
import android.widget.RemoteViews;

import com.neorbit.ConfigConstants;
import com.neorbit.R;
import com.neorbit.ui.Localization;

import java.util.Locale;

/**
 * Glass card "system monitor" 4x2 with the shared card styling (see GlassClockWidget): memory and storage rings,
 * battery level with temperature, storage used and the uptime. Everything is read locally, no permissions needed.
 * The values refresh with the 30 minute widget period (the system minimum) and on every redraw.
 */
public class GlassMonitorWidget extends AppWidgetProvider {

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
        for (int id : mgr.getAppWidgetIds(new ComponentName(ctx, GlassMonitorWidget.class))) update(ctx, mgr, id);
    }

    public static void update(Context ctx, AppWidgetManager mgr, int id) {
        SharedPreferences cfg = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        float d = ctx.getResources().getDisplayMetrics().density;
        Bundle o = mgr.getAppWidgetOptions(id);
        float wDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 300), 200);
        float hDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150), 100);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_glass_monitor);
        rv.setImageViewBitmap(R.id.card_anchors, GlassClockWidget.overlay(Math.round(wDp * d), Math.round(hDp * d)));

        // memory in use
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        ctx.getSystemService(ActivityManager.class).getMemoryInfo(mi);
        int ram = mi.totalMem > 0 ? Math.round(100f * (mi.totalMem - mi.availMem) / mi.totalMem) : 0;
        // storage in use
        StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
        long total = sf.getTotalBytes(), used = total - sf.getAvailableBytes();
        int rom = total > 0 ? Math.round(100f * used / total) : 0;
        double gib = 1024.0 * 1024 * 1024;
        // battery
        Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = 0;
        float temp = 0;
        if (bat != null) {
            int scale = Math.max(bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100), 1);
            level = Math.round(100f * bat.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) / scale);
            temp = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f;
        }
        long up = SystemClock.elapsedRealtime();
        long days = up / 86400000L, hours = (up % 86400000L) / 3600000L, mins = (up % 3600000L) / 60000L;
        String uptime = days > 0 ? days + Localization.get("mon_d") + " " + hours + Localization.get("mon_h")
                : hours + Localization.get("mon_h") + " " + mins + Localization.get("mon_m");

        rv.setTextViewText(R.id.card_big, level + "% · " + String.format(Locale.getDefault(), "%.1f", temp) + "°C");
        rv.setTextViewText(R.id.card_small, Localization.get("mon_storage") + ": " + Math.round(used / gib) + " / "
                + Math.round(total / gib) + " " + Localization.get("mon_gb"));
        rv.setTextViewText(R.id.card_badge, Localization.get("mon_uptime") + ": " + uptime);
        boolean dark = GlassClockWidget.darkText(ctx, cfg);
        rv.setImageViewBitmap(R.id.card_gauges, gauges(Math.round(132 * d), Math.round(68 * d), ram, rom,
                dark ? 0xFF16181D : 0xFFFFFFFF, d));

        Intent tap = TapAction.custom(ctx, cfg, "monitor");
        if (tap == null && cfg.getInt(ConfigConstants.KEY_OOS7_MONITOR_TAP, 0) == 0) {
            ResolveInfo ri = ctx.getPackageManager().resolveActivity(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS), 0);
            if (ri != null && ri.activityInfo != null) {
                tap = new Intent().setClassName(ri.activityInfo.packageName, ri.activityInfo.name)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            }
        }
        if (tap == null) tap = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        if (tap != null) {
            PendingIntent pi = PendingIntent.getActivity(ctx, id, tap,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            rv.setOnClickPendingIntent(R.id.card_anchors, pi);
            rv.setOnClickPendingIntent(R.id.card_root, pi);
            rv.setOnClickPendingIntent(R.id.card_gauges, pi);
            rv.setOnClickPendingIntent(R.id.card_big, pi);
            rv.setOnClickPendingIntent(R.id.card_small, pi);
            rv.setOnClickPendingIntent(R.id.card_badge, pi);
        }

        GlassClockWidget.styleCard(ctx, rv, cfg, wDp, hDp, new int[]{R.id.card_big, R.id.card_small, R.id.card_badge});
        mgr.updateAppWidget(id, rv);
    }

    /** Two rings side by side, memory in teal and storage in amber, with the percent in the middle. */
    private static Bitmap gauges(int w, int h, int ramPct, int romPct, int color, float d) {
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        float stroke = 6 * d, r = Math.min(w / 4f, h / 2f) - stroke / 2f - 1 * d;
        int[] pct = {ramPct, romPct};
        int[] tint = {0xFF4DD0B8, 0xFFFFC94D};
        String[] name = {"RAM", Localization.get("mon_rom")};
        Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(stroke);
        ring.setStrokeCap(Paint.Cap.ROUND);
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(color);
        for (int i = 0; i < 2; i++) {
            float cx = w * (i == 0 ? 0.25f : 0.75f), cy = h / 2f;
            RectF box = new RectF(cx - r, cy - r, cx + r, cy + r);
            ring.setColor(color);
            ring.setAlpha(55);
            c.drawArc(box, 0, 360, false, ring);
            ring.setColor(tint[i]);
            ring.setAlpha(255);
            c.drawArc(box, -90, 360f * Math.min(Math.max(pct[i], 0), 100) / 100f, false, ring);
            text.setTypeface(Typeface.DEFAULT_BOLD);
            text.setTextSize(13 * d);
            text.setAlpha(255);
            c.drawText(pct[i] + "%", cx, cy + 1 * d, text);
            text.setTypeface(Typeface.DEFAULT);
            text.setTextSize(9 * d);
            text.setAlpha(190);
            c.drawText(name[i], cx, cy + 12 * d, text);
        }
        return bmp;
    }
}
