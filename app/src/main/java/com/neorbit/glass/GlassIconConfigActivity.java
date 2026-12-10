package com.neorbit.glass;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Picks the app for a new live glass icon widget. */
public class GlassIconConfigActivity extends Activity {

    private int mWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;
    private boolean mAuto;      // this widget was filled from the batch queue, no picker
    private boolean mAutoNext;  // and more apps are waiting in the queue

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mWidgetId = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        setResult(RESULT_CANCELED, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, mWidgetId));
        if (mWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return; }

        // Batch add: a queue of packages is waiting, so take the first one without asking, like OriginOS Studio does.
        SharedPreferences q = getSharedPreferences(GlassIconWidget.PREFS, Context.MODE_PRIVATE);
        String queue = q.getString("queue", "");
        if (!queue.isEmpty() && System.currentTimeMillis() - q.getLong("queue_ts", 0) < 5 * 60 * 1000L) {
            int comma = queue.indexOf(',');
            String pkg = comma < 0 ? queue : queue.substring(0, comma);
            String rest = comma < 0 ? "" : queue.substring(comma + 1);
            q.edit().putString("pkg_" + mWidgetId, pkg).putString("queue", rest).putLong("queue_ts", System.currentTimeMillis()).apply();
            GlassIconWidget.update(this, AppWidgetManager.getInstance(this), mWidgetId);
            setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, mWidgetId));
            mAuto = true;
            mAutoNext = !rest.isEmpty();
            String left = rest.isEmpty() ? "0" : String.valueOf(rest.split(",").length);
            android.widget.Toast.makeText(this, String.format(com.neorbit.ui.Localization.get("mass_next"), left), android.widget.Toast.LENGTH_SHORT).show();
            setContentView(new View(this)); // an empty window; Vivo wants the proxy to see a result, so finish only in onResume
            return;
        }

        PackageManager pm = getPackageManager();
        List<ResolveInfo> apps = pm.queryIntentActivities(
                new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
        Collections.sort(apps, (x, y) -> x.loadLabel(pm).toString().compareToIgnoreCase(y.loadLabel(pm).toString()));
        final List<ResolveInfo> list = new ArrayList<>(apps);

        ListView lv = new ListView(this);
        final float d = getResources().getDisplayMetrics().density;
        lv.setAdapter(new BaseAdapter() {
            public int getCount() { return list.size(); }
            public Object getItem(int i) { return list.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View v, ViewGroup parent) {
                TextView t = v instanceof TextView ? (TextView) v : new TextView(GlassIconConfigActivity.this);
                ResolveInfo ri = list.get(i);
                Drawable icon = ri.loadIcon(pm);
                int s = (int) (40 * d);
                icon.setBounds(0, 0, s, s);
                t.setCompoundDrawables(icon, null, null, null);
                t.setCompoundDrawablePadding((int) (14 * d));
                t.setPadding((int) (20 * d), (int) (10 * d), (int) (20 * d), (int) (10 * d));
                t.setTextSize(16);
                t.setText(ri.loadLabel(pm));
                return t;
            }
        });
        lv.setOnItemClickListener((p, v, pos, id) -> {
            String pkg = list.get(pos).activityInfo.packageName;
            getSharedPreferences(GlassIconWidget.PREFS, Context.MODE_PRIVATE).edit().putString("pkg_" + mWidgetId, pkg).apply();
            GlassIconWidget.update(this, AppWidgetManager.getInstance(this), mWidgetId);
            setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, mWidgetId));
            finish();
        });
        setContentView(lv);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!mAuto) return;
        mAuto = false;
        finish();
        overridePendingTransition(0, 0);
        // The next card must open only AFTER this screen is closed: started at once, it cancels the widget the launcher is
        // still adding. The Studio guide waits 550-750 ms after the config activity closes, so do the same.
        if (mAutoNext) {
            final android.content.Context app = getApplicationContext();
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                    () -> OriginJump.start(app, GlassIconWidget.class), 700);
        }
    }
}
