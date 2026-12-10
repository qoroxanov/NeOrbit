package com.neorbit.glass;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;

import com.neorbit.ui.Localization;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/** The editor of the glass countdown: the event title and the target date, saved for the widget that opened it. */
public class GlassCountdownEditActivity extends Activity {

    private String date;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final int id = getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return; }
        final SharedPreferences st = getSharedPreferences(GlassCountdownWidget.PREFS, Context.MODE_PRIVATE);
        date = st.getString("date_" + id, GlassCountdownWidget.defaultDate());
        float dens = getResources().getDisplayMetrics().density;

        final EditText title = new EditText(this);
        title.setText(st.getString("title_" + id, Localization.get("cd_default_title")));
        title.setHint(Localization.get("cd_title_hint"));
        title.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        title.setSingleLine(true);
        GradientDrawable field = new GradientDrawable();
        field.setColor(0x26FFFFFF);
        field.setCornerRadius(12 * dens);
        title.setBackground(field);
        title.setTextColor(0xFFEDEDF4);
        title.setHintTextColor(0x99EDEDF4);
        title.setPadding((int) (12 * dens), (int) (10 * dens), (int) (12 * dens), (int) (10 * dens));

        final Button pick = new Button(this);
        pick.setText(Localization.get("cd_date") + ": " + date);
        GradientDrawable pickBg = new GradientDrawable();
        pickBg.setColor(0x26FFFFFF);
        pickBg.setCornerRadius(12 * dens);
        pick.setBackground(pickBg);
        pick.setTextColor(0xFFEDEDF4);
        pick.setAllCaps(false);
        LinearLayout.LayoutParams pickLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pickLp.topMargin = (int) (10 * dens);
        pick.setLayoutParams(pickLp);
        pick.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            try { c.setTime(new SimpleDateFormat(GlassCountdownWidget.DATE_FORMAT, Locale.US).parse(date)); } catch (Throwable ignored) {}
            new DatePickerDialog(this, android.R.style.Theme_DeviceDefault_Dialog_Alert, (view, y, m, d) -> {
                date = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d);
                pick.setText(Localization.get("cd_date") + ": " + date);
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
        });

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * dens);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(title);
        box.addView(pick);

        AlertDialog dlg = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(Localization.get("cd_edit"))
                .setView(box)
                .setPositiveButton(Localization.get("note_save"), (d, w) -> {
                    st.edit().putString("title_" + id, title.getText().toString().trim()).putString("date_" + id, date).apply();
                    GlassCountdownWidget.update(this, AppWidgetManager.getInstance(this), id);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dlg.setOnDismissListener(d -> finish());
        dlg.show();
        com.neorbit.ui.UiHelper.styleDialog(dlg);
    }
}
