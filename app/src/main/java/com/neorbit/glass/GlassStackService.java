package com.neorbit.glass;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import com.neorbit.ConfigConstants;
import com.neorbit.R;
import com.neorbit.ui.Localization;

/** The pages of the glass stack widget: clock, battery and calendar cards, coloured by the shared card style. */
public class GlassStackService extends RemoteViewsService {

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext());
    }

    private static final class Factory implements RemoteViewsFactory {
        private final Context ctx;
        private boolean dark;

        Factory(Context ctx) { this.ctx = ctx; }

        @Override public void onCreate() { onDataSetChanged(); }

        @Override public void onDataSetChanged() {
            SharedPreferences cfg = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
            dark = GlassClockWidget.darkText(ctx, cfg);
        }

        @Override public void onDestroy() {}
        @Override public int getCount() { return 3; }

        @Override public RemoteViews getViewAt(int position) {
            int big = dark ? 0xFF16181D : 0xFFFFFFFF, small = dark ? 0xCC16181D : 0xCCFFFFFF;
            RemoteViews rv;
            if (position == 0) {
                rv = new RemoteViews(ctx.getPackageName(), R.layout.item_stack_clock);
            } else if (position == 1) {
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
            } else {
                rv = new RemoteViews(ctx.getPackageName(), R.layout.item_stack_calendar);
                rv.setTextColor(R.id.s_month, small);
            }
            rv.setOnClickFillInIntent(R.id.s_root, new Intent()); // a tap on the page flips it, see the widget template
            rv.setTextColor(R.id.s_big, big);
            rv.setTextColor(R.id.s_small, small);
            return rv;
        }

        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 3; }
        @Override public long getItemId(int position) { return position; }
        @Override public boolean hasStableIds() { return true; }
    }
}
