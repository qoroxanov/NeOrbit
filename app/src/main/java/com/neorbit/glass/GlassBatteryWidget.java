package com.neorbit.glass;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.RemoteViews;

import com.neorbit.ConfigConstants;
import com.neorbit.R;
import com.neorbit.ui.Localization;

/**
 * Glass card battery 2x1 with the same card styling as the glass clock (OriginOS Studio mechanism, see GlassSpec).
 * Refreshed by the power broadcasts and the 30 minute widget period; tap opens battery settings or NeOrbit.
 */
public class GlassBatteryWidget extends AppWidgetProvider {

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String a = intent.getAction();
        if (Intent.ACTION_POWER_CONNECTED.equals(a) || Intent.ACTION_POWER_DISCONNECTED.equals(a)
                || Intent.ACTION_BATTERY_LOW.equals(a) || Intent.ACTION_BATTERY_OKAY.equals(a)) refreshAll(ctx);
    }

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
        for (int id : mgr.getAppWidgetIds(new ComponentName(ctx, GlassBatteryWidget.class))) update(ctx, mgr, id);
    }

    public static void update(Context ctx, AppWidgetManager mgr, int id) {
        SharedPreferences cfg = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        float d = ctx.getResources().getDisplayMetrics().density;
        Bundle o = mgr.getAppWidgetOptions(id);
        float wDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 150), 100);
        float hDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 70), 40);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_glass_battery);
        rv.setImageViewBitmap(R.id.card_anchors, GlassClockWidget.overlay(Math.round(wDp * d), Math.round(hDp * d)));

        Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = 0;
        boolean charging = false;
        if (bat != null) {
            int scale = Math.max(bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100), 1);
            level = Math.round(100f * bat.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) / scale);
            int st = bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
        }
        rv.setTextViewText(R.id.card_big, level + "%");
        rv.setTextViewText(R.id.card_small, Localization.get(charging ? "bat_charging" : "bat_discharging"));

        // Tap: battery settings or NeOrbit. Settings is opened by its explicit component, like the Clock app.
        Intent tap = TapAction.custom(ctx, cfg, "battery");
        if (tap == null && cfg.getInt(ConfigConstants.KEY_OOS7_BATTERY_TAP, 0) == 0) {
            ResolveInfo ri = ctx.getPackageManager().resolveActivity(new Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS), 0);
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
            rv.setOnClickPendingIntent(R.id.card_big, pi);
            rv.setOnClickPendingIntent(R.id.card_small, pi);
        }

        GlassClockWidget.styleCard(ctx, rv, cfg, wDp, hDp, new int[]{R.id.card_big, R.id.card_small});
        mgr.updateAppWidget(id, rv);
    }
}
