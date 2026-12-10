package com.neorbit.glass;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.widget.RemoteViews;

import com.neorbit.ConfigConstants;
import com.neorbit.R;
import com.neorbit.ui.Localization;

import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Glass card countdown 2x2 with the shared card styling (see GlassClockWidget): the event title, days left, the unit
 * and the target date. Title and date are kept per widget in the app prefs and set in the editor opened by a tap;
 * the default is the next New Year. Redrawn by the 30 minute period, so the number rolls over at midnight.
 */
public class GlassCountdownWidget extends AppWidgetProvider {

    static final String PREFS = "glass_countdown";
    static final String DATE_FORMAT = "yyyy-MM-dd";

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
        for (int id : ids) e.remove("title_" + id).remove("date_" + id);
        e.apply();
    }

    public static void refreshAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        for (int id : mgr.getAppWidgetIds(new ComponentName(ctx, GlassCountdownWidget.class))) update(ctx, mgr, id);
    }

    /** The default target: 1 January of the next year. */
    static String defaultDate() {
        Calendar c = Calendar.getInstance();
        return (c.get(Calendar.YEAR) + 1) + "-01-01";
    }

    /** Russian plural of "day": 1 день, 2 дня, 5 дней; English: day / days. */
    static String unit(long n) {
        long a = Math.abs(n);
        if (Locale.getDefault().getLanguage().equals("ru")) {
            if (a % 10 == 1 && a % 100 != 11) return Localization.get("cd_day1");
            if (a % 10 >= 2 && a % 10 <= 4 && (a % 100 < 10 || a % 100 >= 20)) return Localization.get("cd_day2");
            return Localization.get("cd_day5");
        }
        return a == 1 ? Localization.get("cd_day1") : Localization.get("cd_day5");
    }

    public static void update(Context ctx, AppWidgetManager mgr, int id) {
        SharedPreferences cfg = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        SharedPreferences st = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        float d = ctx.getResources().getDisplayMetrics().density;
        Bundle o = mgr.getAppWidgetOptions(id);
        float wDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 150), 100);
        float hDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150), 100);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_glass_countdown);
        rv.setImageViewBitmap(R.id.card_anchors, GlassClockWidget.overlay(Math.round(wDp * d), Math.round(hDp * d)));

        String title = st.getString("title_" + id, Localization.get("cd_default_title"));
        String dateStr = st.getString("date_" + id, defaultDate());
        long days = 0;
        String dateText = dateStr;
        try {
            SimpleDateFormat f = new SimpleDateFormat(DATE_FORMAT, Locale.US);
            Date target = f.parse(dateStr);
            Calendar t = Calendar.getInstance(), n = Calendar.getInstance();
            t.setTime(target);
            for (Calendar c : new Calendar[]{t, n}) { // compare whole local days, not 24 hour spans
                c.set(Calendar.HOUR_OF_DAY, 12);
                c.set(Calendar.MINUTE, 0);
                c.set(Calendar.SECOND, 0);
                c.set(Calendar.MILLISECOND, 0);
            }
            days = Math.round((t.getTimeInMillis() - n.getTimeInMillis()) / 86400000.0);
            dateText = DateFormat.getDateInstance(DateFormat.MEDIUM).format(target);
        } catch (Throwable ignored) {}

        rv.setTextViewText(R.id.card_small, title);
        rv.setTextViewText(R.id.card_big, String.valueOf(Math.abs(days)));
        rv.setTextViewText(R.id.card_month, days == 0 ? Localization.get("cd_today")
                : unit(days) + " " + Localization.get(days > 0 ? "cd_left" : "cd_ago"));
        rv.setTextViewText(R.id.card_badge, dateText);

        Intent edit = new Intent(ctx, GlassCountdownEditActivity.class)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .setData(Uri.parse("neorbit://countdown/" + id))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Intent custom = TapAction.custom(ctx, cfg, "countdown");
        PendingIntent pi = PendingIntent.getActivity(ctx, id, custom != null ? custom : edit, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        rv.setOnClickPendingIntent(R.id.card_anchors, pi);
        rv.setOnClickPendingIntent(R.id.card_root, pi);
        rv.setOnClickPendingIntent(R.id.card_big, pi);
        rv.setOnClickPendingIntent(R.id.card_small, pi);
        rv.setOnClickPendingIntent(R.id.card_month, pi);
        rv.setOnClickPendingIntent(R.id.card_badge, pi);

        GlassClockWidget.styleCard(ctx, rv, cfg, wDp, hDp, new int[]{R.id.card_big, R.id.card_small, R.id.card_month, R.id.card_badge});
        mgr.updateAppWidget(id, rv);
    }
}
