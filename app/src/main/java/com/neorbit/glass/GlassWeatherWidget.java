package com.neorbit.glass;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.RemoteViews;

import com.neorbit.ConfigConstants;
import com.neorbit.R;
import com.neorbit.ui.Localization;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Glass card weather 4x2 with the shared card styling (see GlassClockWidget). Data comes from the free Open-Meteo API
 * (no key) for the place in the settings, Tashkent by default. The answer is cached in the app prefs, the widget draws
 * from the cache at once and refreshes in the background when it is older than 30 minutes or when it is tapped.
 */
public class GlassWeatherWidget extends AppWidgetProvider {

    static final String PREFS = "glass_weather";
    private static final String ACTION_REFRESH = "com.neorbit.glass.WEATHER_REFRESH";
    private static final long STALE_MS = 30 * 60 * 1000L;

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        if (ACTION_REFRESH.equals(intent.getAction())) refreshAsync(ctx, true);
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        refreshAsync(ctx, false);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle options) {
        render(ctx, mgr, id);
    }

    /** Redraw from the cache, called after the card style or the place changed (a new place drops the cache). */
    public static void refreshAll(Context ctx) {
        refreshAsync(ctx, false);
    }

    /** Drop the cached answer: the place changed. */
    public static void invalidate(Context ctx) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong("time", 0).apply();
    }

    private static void refreshAsync(Context ctx, boolean force) {
        final Context app = ctx.getApplicationContext();
        AppWidgetManager mgr = AppWidgetManager.getInstance(app);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(app, GlassWeatherWidget.class));
        for (int id : ids) render(app, mgr, id); // the cache first, so the card is never empty
        SharedPreferences cache = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!force && System.currentTimeMillis() - cache.getLong("time", 0) < STALE_MS) return;
        new Thread(() -> {
            try {
                fetch(app);
                for (int id : ids) render(app, mgr, id);
            } catch (Throwable ignored) { /* offline: keep the cached values */ }
        }, "NeOrbit-Weather").start();
    }

    private static void fetch(Context ctx) throws Exception {
        SharedPreferences cfg = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        String url = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
                        + "&current=temperature_2m,apparent_temperature,weather_code"
                        + "&daily=weather_code,temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=4",
                cfg.getFloat(ConfigConstants.KEY_OOS7_LAT, 41.2995f), cfg.getFloat(ConfigConstants.KEY_OOS7_LON, 69.2401f));
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream()))) {
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
        } finally {
            c.disconnect();
        }
        new JSONObject(sb.toString()); // validate before it replaces the cache
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("json", sb.toString()).putLong("time", System.currentTimeMillis()).apply();
    }

    static void render(Context ctx, AppWidgetManager mgr, int id) {
        SharedPreferences cfg = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        float d = ctx.getResources().getDisplayMetrics().density;
        Bundle o = mgr.getAppWidgetOptions(id);
        float wDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 300), 200);
        float hDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150), 100);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_glass_weather);
        rv.setImageViewBitmap(R.id.card_anchors, GlassClockWidget.overlay(Math.round(wDp * d), Math.round(hDp * d)));
        rv.setTextViewText(R.id.wx_place, cfg.getString(ConfigConstants.KEY_OOS7_PLACE, "Ташкент"));

        String json = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("json", null);
        int[] dayD = {R.id.wx_d1, R.id.wx_d2, R.id.wx_d3, R.id.wx_d4};
        int[] dayI = {R.id.wx_i1, R.id.wx_i2, R.id.wx_i3, R.id.wx_i4};
        int[] dayT = {R.id.wx_t1, R.id.wx_t2, R.id.wx_t3, R.id.wx_t4};
        try {
            if (json == null) throw new IllegalStateException("no data yet");
            JSONObject root = new JSONObject(json);
            JSONObject cur = root.getJSONObject("current");
            int code = cur.getInt("weather_code");
            rv.setTextViewText(R.id.wx_temp, temp(cur.getDouble("temperature_2m")));
            rv.setTextViewText(R.id.wx_cond, Localization.get(condKey(code)));
            rv.setTextViewText(R.id.wx_feels, Localization.get("wx_feels") + " " + temp(cur.getDouble("apparent_temperature")));
            rv.setTextViewText(R.id.wx_icon, icon(code));
            JSONObject daily = root.getJSONObject("daily");
            JSONArray time = daily.getJSONArray("time"), codes = daily.getJSONArray("weather_code");
            JSONArray hi = daily.getJSONArray("temperature_2m_max"), lo = daily.getJSONArray("temperature_2m_min");
            SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd", Locale.US), out = new SimpleDateFormat("EE", Locale.getDefault());
            for (int i = 0; i < 4 && i < time.length(); i++) {
                String label = i == 0 ? Localization.get("wx_today") : out.format(in.parse(time.getString(i)));
                rv.setTextViewText(dayD[i], label);
                rv.setTextViewText(dayI[i], icon(codes.getInt(i)));
                rv.setTextViewText(dayT[i], temp(hi.getDouble(i)) + "/" + temp(lo.getDouble(i)));
            }
        } catch (Throwable t) {
            rv.setTextViewText(R.id.wx_temp, "--");
            rv.setTextViewText(R.id.wx_cond, Localization.get("wx_nodata"));
            rv.setTextViewText(R.id.wx_feels, "");
            rv.setTextViewText(R.id.wx_icon, "☁");
            for (int i = 0; i < 4; i++) {
                rv.setTextViewText(dayD[i], "");
                rv.setTextViewText(dayI[i], "");
                rv.setTextViewText(dayT[i], "");
            }
        }

        // Tap: refresh now (default) or open NeOrbit. Refreshing is useful because the system period is 30 minutes at best.
        PendingIntent pi;
        Intent custom = TapAction.custom(ctx, cfg, "weather");
        if (custom != null) {
            pi = PendingIntent.getActivity(ctx, id, custom, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        } else if (cfg.getInt(ConfigConstants.KEY_OOS7_WEATHER_TAP, 0) == 0) {
            pi = PendingIntent.getBroadcast(ctx, id, new Intent(ACTION_REFRESH).setClass(ctx, GlassWeatherWidget.class),
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        } else {
            Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
            pi = launch == null ? null : PendingIntent.getActivity(ctx, id, launch,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        }
        if (pi != null) {
            rv.setOnClickPendingIntent(R.id.card_anchors, pi);
            rv.setOnClickPendingIntent(R.id.card_root, pi);
        }

        GlassClockWidget.styleCard(ctx, rv, cfg, wDp, hDp, new int[]{R.id.wx_temp, R.id.wx_cond, R.id.wx_place, R.id.wx_feels,
                R.id.wx_d1, R.id.wx_d2, R.id.wx_d3, R.id.wx_d4, R.id.wx_t1, R.id.wx_t2, R.id.wx_t3, R.id.wx_t4});
        mgr.updateAppWidget(id, rv);
    }

    static String temp(double t) {
        long r = Math.round(t);
        return (r > 0 ? "+" : "") + r + "°";
    }

    /** WMO weather code to a short key. */
    static String condKey(int c) {
        if (c == 0) return "wx_clear";
        if (c <= 2) return "wx_partly";
        if (c == 3) return "wx_cloud";
        if (c == 45 || c == 48) return "wx_fog";
        if (c >= 51 && c <= 57) return "wx_drizzle";
        if ((c >= 61 && c <= 67) || (c >= 80 && c <= 82)) return "wx_rain";
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return "wx_snow";
        if (c >= 95) return "wx_thunder";
        return "wx_cloud";
    }

    private static String icon(int c) {
        if (c == 0) return "☀️";
        if (c <= 2) return "⛅";
        if (c == 3) return "☁️";
        if (c == 45 || c == 48) return "🌫️";
        if ((c >= 51 && c <= 67) || (c >= 80 && c <= 82)) return "🌧️";
        if ((c >= 71 && c <= 77) || c == 85 || c == 86) return "🌨️";
        if (c >= 95) return "⛈️";
        return "☁️";
    }
}
