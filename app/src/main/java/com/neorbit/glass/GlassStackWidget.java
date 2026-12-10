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

/**
 * Glass card stack 2x2: one card from the shared card styling with a stack inside that pages through the clock,
 * battery and calendar cards (the arrows). Mechanism by OriginOS Studio, see GlassSpec.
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
            page = (page + (ACTION_NEXT.equals(a) ? 1 : 2)) % 3;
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
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, GlassStackWidget.class));
        for (int id : ids) update(ctx, mgr, id);
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.stack_view);
    }

    public static void update(Context ctx, AppWidgetManager mgr, int id) {
        SharedPreferences cfg = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        float d = ctx.getResources().getDisplayMetrics().density;
        Bundle o = mgr.getAppWidgetOptions(id);
        float wDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 150), 100);
        float hDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150), 100);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_glass_stack);
        rv.setImageViewBitmap(R.id.card_anchors, GlassClockWidget.overlay(Math.round(wDp * d), Math.round(hDp * d)));

        Intent svc = new Intent(ctx, GlassStackService.class);
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        svc.setData(Uri.parse(svc.toUri(Intent.URI_INTENT_SCHEME)));
        rv.setRemoteAdapter(R.id.stack_view, svc);

        rv.setDisplayedChild(R.id.stack_view, ctx.getSharedPreferences("glass_stack", Context.MODE_PRIVATE).getInt("page_" + id, 0));
        // a tap on a page itself also flips to the next one (the template needs a mutable intent)
        rv.setPendingIntentTemplate(R.id.stack_view, PendingIntent.getBroadcast(ctx, id * 2 + 1000,
                new Intent(ACTION_NEXT).setClass(ctx, GlassStackWidget.class).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
                PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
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
