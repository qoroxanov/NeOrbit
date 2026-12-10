package com.neorbit.glass;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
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

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        mWidgetId = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        setResult(RESULT_CANCELED, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, mWidgetId));
        if (mWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return; }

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
}
