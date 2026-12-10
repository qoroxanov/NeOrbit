package com.neorbit.glass;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;

import com.neorbit.ui.Localization;

/** The small editor of the glass quick note: a dialog over a transparent window, saves to the widget's note. */
public class GlassNoteEditActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final int id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return; }
        final SharedPreferences prefs = getSharedPreferences(GlassNoteWidget.PREFS, Context.MODE_PRIVATE);

        final EditText et = new EditText(this);
        et.setText(prefs.getString("note_" + id, ""));
        et.setHint(Localization.get("note_hint"));
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        et.setMinLines(4);
        et.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        et.setSelection(et.getText().length());
        float dens = getResources().getDisplayMetrics().density;
        android.graphics.drawable.GradientDrawable field = new android.graphics.drawable.GradientDrawable();
        field.setColor(0x26FFFFFF);
        field.setCornerRadius(12 * dens);
        et.setBackground(field);
        et.setTextColor(0xFFEDEDF4);
        et.setHintTextColor(0x99EDEDF4);
        et.setPadding((int) (12 * dens), (int) (10 * dens), (int) (12 * dens), (int) (10 * dens));
        FrameLayout box = new FrameLayout(this);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(et);

        AlertDialog dlg = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert) // modern dialog look, the window itself is a transparent holder
                .setTitle(Localization.get("note_title"))
                .setView(box)
                .setPositiveButton(Localization.get("note_save"), (d, w) -> save(prefs, id, et.getText().toString().trim()))
                .setNeutralButton(Localization.get("note_clear"), (d, w) -> save(prefs, id, ""))
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dlg.setOnDismissListener(d -> finish());
        dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        dlg.show();
        com.neorbit.ui.UiHelper.styleDialog(dlg);
    }

    private void save(SharedPreferences prefs, int id, String text) {
        prefs.edit().putString("note_" + id, text).apply();
        GlassNoteWidget.update(this, AppWidgetManager.getInstance(this), id);
    }
}
