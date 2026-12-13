package com.neorbit.ui.screens;

import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.neorbit.MainActivity;
import com.neorbit.R;
import com.neorbit.ui.Localization;
import com.neorbit.ui.UiHelper;

/** The "Languages" section: one row per interface language, the flag on the left and a check on the right. */
public class LanguageScreen {

    public static void build(MainActivity activity, LinearLayout container, SharedPreferences prefs) {
        container.removeAllViews();
        UiHelper.addSectionHeader(activity, container, Localization.get("settings_lang_section"));
        LinearLayout card = UiHelper.createCard(activity);
        String current = Localization.getLanguage();
        for (int i = 0; i < Localization.LANGS.length; i++) {
            final String code = Localization.LANGS[i];
            if (i > 0) UiHelper.addDivider(activity, card);
            card.addView(row(activity, code, code.equals(current), false, v -> {
                if (code.equals(Localization.getLanguage())) return;
                prefs.edit().putString(SettingsScreen.PREF_LANG, code).apply();
                Localization.setLanguage(activity, code);
                SettingsScreen.applyLanguage(code);
                activity.onLanguageChanged();
            }));
        }
        container.addView(card);
    }

    /** A language row: flag, native name, then a check (selected) or a chevron (entry row in Settings). */
    public static LinearLayout row(MainActivity a, String code, boolean selected, boolean entry, android.view.View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiHelper.dp(a, 16), UiHelper.dp(a, 14), UiHelper.dp(a, 16), UiHelper.dp(a, 14));
        row.setBackgroundResource(R.drawable.bg_drawer_item);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(onClick);

        TextView flag = new TextView(a);
        flag.setText(Localization.flag(code));
        flag.setTextSize(24);
        row.addView(flag);

        TextView name = new TextView(a);
        name.setText(Localization.nativeName(code));
        name.setTextSize(15);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setTextColor(a.getResources().getColor(selected && !entry ? R.color.accent_mint : R.color.text_primary, null));
        name.setPadding(UiHelper.dp(a, 14), 0, 0, 0);
        row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        boolean check = selected && !entry;
        TextView end = new TextView(a);
        end.setText(check ? "✓" : "›");
        end.setTextSize(check ? 18 : 22);
        end.setTypeface(Typeface.DEFAULT_BOLD);
        end.setTextColor(a.getResources().getColor(check ? R.color.accent_mint : R.color.text_secondary, null));
        row.addView(end);
        return row;
    }
}
