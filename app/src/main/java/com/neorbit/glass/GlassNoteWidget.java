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

/**
 * Glass card quick note 4x2 with the shared card styling (see GlassClockWidget). A tap opens a small editor, the text is
 * kept per widget in the app prefs and shows on the card at once. Without a note the card shows a hint.
 */
public class GlassNoteWidget extends AppWidgetProvider {

    static final String PREFS = "glass_notes";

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
        for (int id : ids) e.remove("note_" + id);
        e.apply();
    }

    public static void refreshAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        for (int id : mgr.getAppWidgetIds(new ComponentName(ctx, GlassNoteWidget.class))) update(ctx, mgr, id);
    }

    public static void update(Context ctx, AppWidgetManager mgr, int id) {
        SharedPreferences cfg = ctx.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        float d = ctx.getResources().getDisplayMetrics().density;
        Bundle o = mgr.getAppWidgetOptions(id);
        float wDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 300), 200);
        float hDp = Math.max(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150), 100);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_glass_note);
        rv.setImageViewBitmap(R.id.card_anchors, GlassClockWidget.overlay(Math.round(wDp * d), Math.round(hDp * d)));

        String note = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("note_" + id, "");
        rv.setTextViewText(R.id.card_small, Localization.get("note_title"));
        rv.setTextViewText(R.id.card_big, note.isEmpty() ? Localization.get("note_hint") : note);

        // the tap opens the editor; the data makes the PendingIntent unique per widget
        Intent edit = new Intent(ctx, GlassNoteEditActivity.class)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .setData(Uri.parse("neorbit://note/" + id))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Intent custom = TapAction.custom(ctx, cfg, "note");
        PendingIntent pi = PendingIntent.getActivity(ctx, id, custom != null ? custom : edit, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        rv.setOnClickPendingIntent(R.id.card_anchors, pi);
        rv.setOnClickPendingIntent(R.id.card_root, pi);
        rv.setOnClickPendingIntent(R.id.card_big, pi);
        rv.setOnClickPendingIntent(R.id.card_small, pi);

        GlassClockWidget.styleCard(ctx, rv, cfg, wDp, hDp, new int[]{R.id.card_big, R.id.card_small});
        mgr.updateAppWidget(id, rv);
    }
}
