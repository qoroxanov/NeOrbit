package com.neorbit.glass;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.os.Environment;
import android.os.StatFs;
import android.os.SystemClock;
import android.widget.RemoteViews;

import com.neorbit.ConfigConstants;
import com.neorbit.R;
import com.neorbit.ui.Localization;

import org.json.JSONObject;

import java.util.Locale;

/**
 * The pages of the glass stack widget, picked by the bitmask from the "Composition" button: 1 clock, 2 battery,
 * 4 calendar, 8 system monitor, 16 weather. Coloured by the shared card style.
 */
public final class GlassStackService {

    static final int ALL = 31, DEFAULT_MASK = 7;
    static final int PAGE_CLOCK = 1, PAGE_BATTERY = 2, PAGE_CALENDAR = 4, PAGE_MONITOR = 8, PAGE_WEATHER = 16;

    /** The enabled page bits in a fixed order, at least one (the clock if the mask is empty). */
    static int[] pages(Context ctx) {
        int mask = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(ConfigConstants.KEY_OOS7_STACK_PAGES, DEFAULT_MASK) & ALL;
        if (mask == 0) mask = PAGE_CLOCK;
        int[] out = new int[Integer.bitCount(mask)];
        int n = 0;
        for (int bit = 1; bit <= PAGE_WEATHER; bit <<= 1) if ((mask & bit) != 0) out[n++] = bit;
        return out;
    }

    static RemoteViews buildPage(Context ctx, int page, boolean dark) {
            int big = dark ? 0xFF16181D : 0xFFFFFFFF, small = dark ? 0xCC16181D : 0xCCFFFFFF;
            RemoteViews rv;
            if (page == PAGE_CLOCK) {
                rv = new RemoteViews(ctx.getPackageName(), R.layout.item_stack_clock);
            } else if (page == PAGE_BATTERY) {
                rv = new RemoteViews(ctx.getPackageName(), R.layout.item_stack_battery);
                Intent bat = ctx.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                int level = 0;
                boolean charging = false;
                if (bat != null) {
                    int scale = Math.max(bat.getIntExtra(BatteryManager.EXTRA_SCALE, 100), 1);
                    level = Math.round(100f * bat.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) / scale);
                    int st = bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                    charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
                }
                rv.setTextViewText(R.id.s_big, level + "%");
                rv.setTextViewText(R.id.s_small, Localization.get(charging ? "bat_charging" : "bat_discharging"));
            } else if (page == PAGE_CALENDAR) {
                rv = new RemoteViews(ctx.getPackageName(), R.layout.item_stack_calendar);
                rv.setTextColor(R.id.s_month, small);
            } else if (page == PAGE_MONITOR) {
                rv = new RemoteViews(ctx.getPackageName(), R.layout.item_stack_text);
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                ctx.getSystemService(ActivityManager.class).getMemoryInfo(mi);
                int ram = mi.totalMem > 0 ? Math.round(100f * (mi.totalMem - mi.availMem) / mi.totalMem) : 0;
                StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
                long total = sf.getTotalBytes(), used = total - sf.getAvailableBytes();
                double gib = 1024.0 * 1024 * 1024;
                long up = SystemClock.elapsedRealtime();
                long days = up / 86400000L, hours = (up % 86400000L) / 3600000L, mins = (up % 3600000L) / 60000L;
                rv.setTextViewText(R.id.s_big, ram + "%");
                rv.setTextViewText(R.id.s_small, "RAM");
                rv.setTextViewText(R.id.s_month, Localization.get("mon_storage") + " " + Math.round(used / gib) + " / "
                        + Math.round(total / gib) + " " + Localization.get("mon_gb"));
                rv.setTextColor(R.id.s_month, small);
            } else {
                rv = new RemoteViews(ctx.getPackageName(), R.layout.item_stack_text);
                String t = "--", cond = Localization.get("wx_nodata"), place = ctx.getSharedPreferences(
                        ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE).getString(ConfigConstants.KEY_OOS7_PLACE, "Ташкент");
                try {
                    String json = ctx.getSharedPreferences(GlassWeatherWidget.PREFS, Context.MODE_PRIVATE).getString("json", null);
                    if (json != null) {
                        JSONObject cur = new JSONObject(json).getJSONObject("current");
                        t = GlassWeatherWidget.temp(cur.getDouble("temperature_2m"));
                        cond = Localization.get(GlassWeatherWidget.condKey(cur.getInt("weather_code")));
                    }
                } catch (Throwable ignored) {}
                rv.setTextViewText(R.id.s_big, t);
                rv.setTextViewText(R.id.s_small, cond);
                rv.setTextViewText(R.id.s_month, place);
                rv.setTextColor(R.id.s_month, small);
            }
            rv.setTextColor(R.id.s_big, big);
            rv.setTextColor(R.id.s_small, small);
            return rv;
    }

}
