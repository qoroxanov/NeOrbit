package com.neorbit.glass;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.widget.RemoteViews;

import com.neorbit.ConfigConstants;
import com.neorbit.R;
import com.neorbit.ui.Localization;

import java.util.Calendar;
import java.util.Locale;

/**
 * Glass card "clock and date" 4x2 with the shared card styling (see GlassClockWidget): big time, weekday with date and
 * a round week-number badge. The time and date are TextClocks and roll over on their own, the week number is
 * refreshed by the 30 minute widget period. Tap opens the Clock app or NeOrbit, like the clock card.
 */
public class GlassClockDateWidget extends AppWidgetProvider {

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
        for (int id : mgr.getAppWidgetIds(new ComponentName(ctx, GlassClockDateWidget.class))) update(ctx, mgr, id);
    }

    public static void update(Context ctx, AppWidgetManager mgr, int id) {
        SharedPreferences cfg = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        float d = ctx.getResources().getDisplayMetrics().density;
        Bundle o = mgr.getAppWidgetOptions(id);
        float wDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 300), 200);
        float hDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150), 100);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_glass_clockdate);
        rv.setImageViewBitmap(R.id.card_anchors, GlassClockWidget.overlay(Math.round(wDp * d), Math.round(hDp * d)));

        int week = Calendar.getInstance(Locale.getDefault()).get(Calendar.WEEK_OF_YEAR);
        rv.setTextViewText(R.id.card_badge, week + "\n" + Localization.get("week_short"));

        // Tap: the same choice as the clock card (Clock app or NeOrbit), the Clock app opened by its explicit launch intent.
        Intent tap = TapAction.custom(ctx, cfg, "clockdate");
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
            rv.setOnClickPendingIntent(R.id.card_badge, pi);
        }

        GlassClockWidget.styleCard(ctx, rv, cfg, wDp, hDp, new int[]{R.id.card_big, R.id.card_small, R.id.card_badge});
        mgr.updateAppWidget(id, rv);
    }
}
