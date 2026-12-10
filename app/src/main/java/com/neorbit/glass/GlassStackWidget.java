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

/**
 * Glass card stack 2x2: one card from the shared card styling with a stack inside that pages through the clock,
 * battery and calendar cards (arrows, or a tap on the page). Mechanism by OriginOS Studio, see GlassSpec.
 */
public class GlassStackWidget extends AppWidgetProvider {

    private static final String ACTION_NEXT = "com.neorbit.glass.STACK_NEXT";
    private static final String ACTION_PREV = "com.neorbit.glass.STACK_PREV";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String a = intent.getAction();
        int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        if ((ACTION_NEXT.equals(a) || ACTION_PREV.equals(a)) && id != AppWidgetManager.INVALID_APPWIDGET_ID) {
            // The page lives in our own prefs and every update re-applies it, a partial showNext was ignored by the launcher.
            SharedPreferences st = ctx.getSharedPreferences("glass_stack", Context.MODE_PRIVATE);
            int page = st.getInt("page_" + id, 0);
            int count = GlassStackService.pages(ctx).length;
            page = (page + (ACTION_NEXT.equals(a) ? 1 : count - 1)) % count;
            st.edit().putInt("page_" + id, page).apply();
            update(ctx, AppWidgetManager.getInstance(ctx), id);
        }
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) update(ctx, mgr, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle options) {
        update(ctx, mgr, id);
    }

    /** Re-render every placed stack after the card style changed. */
    public static void refreshAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        for (int id : mgr.getAppWidgetIds(new ComponentName(ctx, GlassStackWidget.class))) update(ctx, mgr, id);
    }

    public static void update(Context ctx, AppWidgetManager mgr, int id) {
        SharedPreferences cfg = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        float d = ctx.getResources().getDisplayMetrics().density;
        Bundle o = mgr.getAppWidgetOptions(id);
        float wDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 150), 100);
        float hDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150), 100);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_glass_stack);
        rv.setImageViewBitmap(R.id.card_anchors, GlassClockWidget.overlay(Math.round(wDp * d), Math.round(hDp * d)));

        // The pages are children of a ViewFlipper. Each one flips to the next on a tap, like the right arrow.
        rv.removeAllViews(R.id.stack_view);
        boolean dark = GlassClockWidget.darkText(ctx, cfg);
        PendingIntent next = arrow(ctx, id, ACTION_NEXT);
        Intent custom = TapAction.custom(ctx, cfg, "stack"); // a chosen action replaces the flip on a tap; the arrows still flip
        PendingIntent pageTap = custom != null ? PendingIntent.getActivity(ctx, id + 5000, custom,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT) : next;
        int[] pages = GlassStackService.pages(ctx);
        for (int page : pages) {
            RemoteViews pv = GlassStackService.buildPage(ctx, page, dark);
            pv.setOnClickPendingIntent(R.id.s_root, pageTap);
            rv.addView(R.id.stack_view, pv);
        }
        rv.setDisplayedChild(R.id.stack_view, ctx.getSharedPreferences("glass_stack", Context.MODE_PRIVATE).getInt("page_" + id, 0) % pages.length);
        rv.setOnClickPendingIntent(R.id.stack_next, arrow(ctx, id, ACTION_NEXT));
        rv.setOnClickPendingIntent(R.id.stack_prev, arrow(ctx, id, ACTION_PREV));

        // card background / glass, arrow colours: the same rule as the other glass cards
        GlassClockWidget.styleCard(ctx, rv, cfg, wDp, hDp, new int[]{R.id.stack_prev, R.id.stack_next});
        mgr.updateAppWidget(id, rv);
    }

    private static PendingIntent arrow(Context ctx, int id, String action) {
        Intent i = new Intent(action).setClass(ctx, GlassStackWidget.class)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        return PendingIntent.getBroadcast(ctx, id * 2 + (ACTION_NEXT.equals(action) ? 1 : 0), i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
