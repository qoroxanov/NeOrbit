package com.neorbit.ui.screens;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import com.neorbit.MainActivity;
import com.neorbit.ModuleStatus;
import com.neorbit.R;
import com.neorbit.ui.Localization;
import com.neorbit.ui.UiHelper;
import com.neorbit.ui.glass.LiquidSwitch;

public class SettingsScreen {

    public static final String PREF_THEME = "pref_theme"; // Legacy preference, ignored: old builds forced "dark" into it.
    public static final String PREF_UI_THEME = "ui_theme"; // "system", "light", "dark"
    public static final String PREF_ACCENT = "ui_accent";   // "mono" or a key of ACCENTS
    private static final String[] ACCENTS = {"mono", "blue", "green", "orange", "pink", "violet"};
    private static final int[] ACCENT_STYLES = {R.style.Accent, R.style.Accent_Blue, R.style.Accent_Green,
            R.style.Accent_Orange, R.style.Accent_Pink, R.style.Accent_Violet};
    private static final int[] ACCENT_COLORS = {0, 0xFF3B5BFF, 0xFF0F9F6E, 0xFFE5651F, 0xFFD93A7C, 0xFF7C4DFF};

    public static int accentStyle(String key) {
        int i = java.util.Arrays.asList(ACCENTS).indexOf(key);
        return ACCENT_STYLES[Math.max(i, 0)];
    }

    public static final String PREF_LANG = "pref_lang";   // "ru", "en"

    public static void build(MainActivity activity, LinearLayout container, SharedPreferences prefs, Runnable onAboutClick) {
        container.removeAllViews();

        boolean isActive = ModuleStatus.isCoreActive(activity);
        boolean isInstalled = ModuleStatus.isCoreInstalled(activity);
        String ver = ModuleStatus.getCoreVersion(activity);

        LinearLayout heroCard = UiHelper.createCard(activity);
        heroCard.setPadding(UiHelper.dp(activity, 20), UiHelper.dp(activity, 20), UiHelper.dp(activity, 20), UiHelper.dp(activity, 20));
        heroCard.setBackgroundResource(UiHelper.hero());

        LinearLayout identityRow = new LinearLayout(activity);
        identityRow.setOrientation(LinearLayout.HORIZONTAL);
        identityRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView appLogo = new ImageView(activity);
        appLogo.setImageResource(R.drawable.ic_neorbit_mark);
        appLogo.setContentDescription(Localization.get("app_name"));
        identityRow.addView(appLogo, new LinearLayout.LayoutParams(
                UiHelper.dp(activity, 54), UiHelper.dp(activity, 54)));
        LinearLayout identityText = new LinearLayout(activity);
        identityText.setOrientation(LinearLayout.VERTICAL);
        identityText.setPadding(UiHelper.dp(activity, 14), 0, 0, 0);
        TextView appTitle = new TextView(activity);
        appTitle.setText(Localization.get("app_name"));
        appTitle.setTextSize(22);
        appTitle.setTypeface(null, Typeface.BOLD);
        appTitle.setTextColor(activity.getResources().getColor(R.color.text_primary, null));
        identityText.addView(appTitle);

        TextView appSub = new TextView(activity);
        appSub.setText(osName());
        appSub.setTextSize(13);
        appSub.setTextColor(activity.getResources().getColor(R.color.text_secondary, null));
        appSub.setPadding(0, UiHelper.dp(activity, 2), 0, 0);
        identityText.addView(appSub);
        identityRow.addView(identityText);
        heroCard.addView(identityRow);

        container.addView(heroCard);

        UiHelper.addSectionHeader(activity, container, Localization.get("settings_lang_section"));
        LinearLayout langCard = UiHelper.createCard(activity);

        langCard.setPadding(0, 0, 0, 0);
        langCard.addView(LanguageScreen.row(activity, Localization.getLanguage(), true, true, v -> activity.showScreen(16)));
        container.addView(langCard);

        addCustomization(activity, container, prefs);

        UiHelper.addSectionHeader(activity, container, Localization.get("settings_system_section"));
        LinearLayout sysCard = UiHelper.createCard(activity);

        // Core status row
        LinearLayout rowCore = new LinearLayout(activity);
        rowCore.setOrientation(LinearLayout.HORIZONTAL);
        rowCore.setGravity(Gravity.CENTER_VERTICAL);
        rowCore.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 14), UiHelper.dp(activity, 16), UiHelper.dp(activity, 14));

        TextView tvCoreTitle = new TextView(activity);
        tvCoreTitle.setText(Localization.get("settings_core_title"));
        tvCoreTitle.setTextColor(activity.getResources().getColor(R.color.text_primary, null));
        tvCoreTitle.setTextSize(14);
        tvCoreTitle.setTypeface(null, Typeface.BOLD);
        rowCore.addView(tvCoreTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvCoreStatus = new TextView(activity);
        if (isActive) {
            tvCoreStatus.setText(Localization.get("core_active", ver));
            tvCoreStatus.setTextColor(com.neorbit.ui.UiHelper.accent(activity));
        } else if (isInstalled) {
            tvCoreStatus.setText(Localization.get("core_pending") + " (" + ver + ")");
            tvCoreStatus.setTextColor(activity.getResources().getColor(R.color.accent_amber, null));
        } else {
            tvCoreStatus.setText(Localization.get("core_not_installed"));
            tvCoreStatus.setTextColor(activity.getResources().getColor(R.color.accent_red, null));
        }
        tvCoreStatus.setTextSize(13);
        rowCore.addView(tvCoreStatus);

        sysCard.addView(rowCore);
        UiHelper.addDivider(activity, sysCard);

        // About row
        LinearLayout rowAbout = new LinearLayout(activity);
        rowAbout.setOrientation(LinearLayout.HORIZONTAL);
        rowAbout.setGravity(Gravity.CENTER_VERTICAL);
        rowAbout.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 14), UiHelper.dp(activity, 16), UiHelper.dp(activity, 14));
        rowAbout.setClickable(true);
        rowAbout.setFocusable(true);
        rowAbout.setOnClickListener(v -> {
            if (onAboutClick != null) onAboutClick.run();
        });

        TextView tvAboutTitle = new TextView(activity);
        tvAboutTitle.setText(Localization.get("settings_about_title"));
        tvAboutTitle.setTextColor(activity.getResources().getColor(R.color.text_primary, null));
        tvAboutTitle.setTextSize(14);
        tvAboutTitle.setTypeface(null, Typeface.BOLD);
        rowAbout.addView(tvAboutTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView ivChevron = new ImageView(activity);
        ivChevron.setImageResource(R.drawable.ic_chevron_right);
        rowAbout.addView(ivChevron, new LinearLayout.LayoutParams(UiHelper.dp(activity, 20), UiHelper.dp(activity, 20)));

        sysCard.addView(rowAbout);
        container.addView(sysCard);

        UiHelper.addSectionHeader(activity, container, Localization.get("settings_backup_section"));
        LinearLayout backupCard = UiHelper.createCard(activity);

        LinearLayout rowExport = createActionRow(activity, Localization.get("backup_export_title"),
                Localization.get("backup_export_desc"), v -> activity.exportSettings());
        backupCard.addView(rowExport);
        UiHelper.addDivider(activity, backupCard);

        LinearLayout rowImport = createActionRow(activity, Localization.get("backup_import_title"),
                Localization.get("backup_import_desc"), v -> activity.importSettings());
        backupCard.addView(rowImport);

        container.addView(backupCard);
    }

    private static LinearLayout createActionRow(Context context, String title, String desc, android.view.View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));
        row.setBackgroundResource(R.drawable.bg_drawer_item);
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(onClick);

        LinearLayout textCol = new LinearLayout(context);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        tvTitle.setTextSize(14);
        tvTitle.setTypeface(null, Typeface.BOLD);
        textCol.addView(tvTitle);

        if (desc != null && !desc.isEmpty()) {
            TextView tvDesc = new TextView(context);
            tvDesc.setText(desc);
            tvDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvDesc.setTextSize(12);
            tvDesc.setPadding(0, UiHelper.dp(context, 2), 0, 0);
            textCol.addView(tvDesc);
        }

        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView iv = new ImageView(context);
        iv.setImageResource(R.drawable.ic_chevron_right);
        row.addView(iv, new LinearLayout.LayoutParams(UiHelper.dp(context, 20), UiHelper.dp(context, 20)));

        return row;
    }

    private static RadioButton createRadio(Context context, String label, String tag) {
        RadioButton rb = new RadioButton(context);
        rb.setId(View.generateViewId());
        rb.setSaveEnabled(false);
        rb.setText(label);
        rb.setTag(tag);
        rb.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        rb.setTextSize(14);
        rb.setPadding(UiHelper.dp(context, 8), UiHelper.dp(context, 10), 0, UiHelper.dp(context, 10));
        return rb;
    }

    public static void applyTheme(String theme) {
        AppCompatDelegate.setDefaultNightMode("light".equals(theme) ? AppCompatDelegate.MODE_NIGHT_NO
                : "dark".equals(theme) ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    public static void applyLanguage(String lang) {
        try {
            LocaleListCompat appLocales = LocaleListCompat.forLanguageTags(lang);
            AppCompatDelegate.setApplicationLocales(appLocales);
        } catch (Throwable ignored) {}
    }

    private static void addCustomization(MainActivity activity, LinearLayout container, SharedPreferences prefs) {
        UiHelper.addSectionHeader(activity, container, Localization.get("settings_custom_section").toUpperCase());
        LinearLayout card = UiHelper.createCard(activity);
        String theme = prefs.getString(PREF_UI_THEME, "system");
        for (String key : new String[]{"system", "light", "dark"}) {
            UiHelper.createSelectableRow(activity, card, Localization.get("theme_" + key), null, key.equals(theme), v -> {
                prefs.edit().putString(PREF_UI_THEME, key).apply();
                applyTheme(key); // recreates the activity when the look changes
                build(activity, container, prefs, () -> activity.showScreen(8));
            });
        }
        UiHelper.addDivider(activity, card);

        TextView label = new TextView(activity);
        label.setText(Localization.get("settings_accent"));
        label.setTextSize(15);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextColor(activity.getColor(R.color.text_primary));
        label.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 14), UiHelper.dp(activity, 16), 0);
        card.addView(label);

        LinearLayout dots = new LinearLayout(activity);
        dots.setPadding(UiHelper.dp(activity, 8), UiHelper.dp(activity, 8), UiHelper.dp(activity, 8), UiHelper.dp(activity, 12));
        String accent = prefs.getString(PREF_ACCENT, "mono");
        for (int i = 0; i < ACCENTS.length; i++) {
            final String key = ACCENTS[i];
            TextView dot = new TextView(activity);
            dot.setGravity(Gravity.CENTER);
            dot.setText(key.equals(accent) ? "\u2713" : "");
            dot.setTextSize(18);
            dot.setTextColor(i == 0 ? activity.getColor(R.color.bg_main) : 0xFFFFFFFF);
            android.graphics.drawable.GradientDrawable circle = new android.graphics.drawable.GradientDrawable();
            circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            circle.setColor(i == 0 ? activity.getColor(R.color.text_primary) : ACCENT_COLORS[i]);
            dot.setBackground(circle);
            dot.setContentDescription(Localization.get("accent_" + key));
            dot.setSelected(key.equals(accent));
            dot.setOnClickListener(v -> {
                prefs.edit().putString(PREF_ACCENT, key).apply();
                activity.recreate();
            });
            android.widget.FrameLayout cell = new android.widget.FrameLayout(activity);
            cell.addView(dot, new android.widget.FrameLayout.LayoutParams(
                    UiHelper.dp(activity, 40), UiHelper.dp(activity, 40), Gravity.CENTER));
            dots.addView(cell, new LinearLayout.LayoutParams(0, UiHelper.dp(activity, 48), 1f));
        }
        card.addView(dots);
        container.addView(card);
    }

    /** The vendor skin the phone reports, or plain Android. */
    static String osName() {
        try {
            java.lang.reflect.Method get = Class.forName("android.os.SystemProperties").getMethod("get", String.class);
            String origin = (String) get.invoke(null, "ro.vivo.os.build.display.id");
            if (!origin.isEmpty()) return origin;
            String color = (String) get.invoke(null, "ro.build.version.oplusrom");
            if (!color.isEmpty()) return "ColorOS " + color.replaceFirst("^V", "");
        } catch (Throwable ignored) { }
        return "Android " + android.os.Build.VERSION.RELEASE;
    }
}
