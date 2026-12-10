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

    public static final String PREF_THEME = "pref_theme"; // Legacy preference; the app now uses dark mode only.
    public static final String PREF_LANG = "pref_lang";   // "ru", "en"
    public static final String PREF_NAV_GLASS = "pref_nav_glass";
    public static final String PREF_UI_MATERIAL = "pref_ui_material"; // boolean, Material Design instead of Liquid Glass (default false)

    public static void build(MainActivity activity, LinearLayout container, SharedPreferences prefs, Runnable onAboutClick) {
        container.removeAllViews();

        boolean isActive = ModuleStatus.isCoreActive(activity);
        boolean isInstalled = ModuleStatus.isCoreInstalled(activity);
        String ver = ModuleStatus.getCoreVersion(activity);

        LinearLayout heroCard = UiHelper.createCard(activity);
        heroCard.setPadding(UiHelper.dp(activity, 20), UiHelper.dp(activity, 20), UiHelper.dp(activity, 20), UiHelper.dp(activity, 20));
        heroCard.setBackgroundResource(R.drawable.bg_orbit_hero);

        LinearLayout identityRow = new LinearLayout(activity);
        identityRow.setOrientation(LinearLayout.HORIZONTAL);
        identityRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView appLogo = new ImageView(activity);
        appLogo.setImageResource(R.drawable.ic_neorbit_badge);
        appLogo.setBackgroundResource(R.drawable.bg_brand_logo);
        appLogo.setClipToOutline(true);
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
        appSub.setText("OriginOS 7");
        appSub.setTextSize(13);
        appSub.setTextColor(activity.getResources().getColor(R.color.text_secondary, null));
        appSub.setPadding(0, UiHelper.dp(activity, 2), 0, 0);
        identityText.addView(appSub);
        identityRow.addView(identityText);
        heroCard.addView(identityRow);

        container.addView(heroCard);

        UiHelper.addSectionHeader(activity, container, Localization.get("settings_lang_section"));
        LinearLayout langCard = UiHelper.createCard(activity);
        langCard.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 14), UiHelper.dp(activity, 16), UiHelper.dp(activity, 14));

        RadioGroup rgLang = new RadioGroup(activity);
        rgLang.setOrientation(RadioGroup.VERTICAL);
        rgLang.setSaveEnabled(false);

        String currentLang = prefs.getString(PREF_LANG, Localization.LANG_RU);
        RadioButton rbRu = createRadio(activity, Localization.get("lang_ru"), Localization.LANG_RU);
        RadioButton rbEn = createRadio(activity, Localization.get("lang_en"), Localization.LANG_EN);
        RadioButton rbVi = createRadio(activity, Localization.get("lang_vi"), Localization.LANG_VI);

        rgLang.addView(rbRu);
        rgLang.addView(rbEn);
        rgLang.addView(rbVi);

        rgLang.clearCheck();
        if (Localization.LANG_EN.equals(currentLang)) {
            rgLang.check(rbEn.getId());
        } else if (Localization.LANG_VI.equals(currentLang)) {
            rgLang.check(rbVi.getId());
        } else {
            rgLang.check(rbRu.getId());
        }

        rgLang.setOnCheckedChangeListener((group, checkedId) -> {
            for (int i = 0; i < group.getChildCount(); i++) {
                View child = group.getChildAt(i);
                if (child instanceof RadioButton) {
                    ((RadioButton) child).setChecked(child.getId() == checkedId);
                }
            }
            RadioButton checked = group.findViewById(checkedId);
            if (checked != null && checked.getTag() != null) {
                String langVal = checked.getTag().toString();
                if (!langVal.equals(prefs.getString(PREF_LANG, Localization.LANG_RU))) {
                    prefs.edit().putString(PREF_LANG, langVal).apply();
                    prefs.edit().putInt("last_screen", 2).apply();
                    Localization.setLanguage(activity, langVal);
                    applyLanguage(langVal);
                    activity.onLanguageChanged();
                }
            }
        });
        langCard.addView(rgLang);
        container.addView(langCard);

        UiHelper.addSectionHeader(activity, container, Localization.get("settings_appearance_section"));
        LinearLayout glassCard = UiHelper.createCard(activity);
        LinearLayout glassRow = new LinearLayout(activity);
        glassRow.setOrientation(LinearLayout.HORIZONTAL);
        glassRow.setGravity(Gravity.CENTER_VERTICAL);
        glassRow.setPadding(UiHelper.dp(activity, 16), UiHelper.dp(activity, 14),
                UiHelper.dp(activity, 16), UiHelper.dp(activity, 14));
        LinearLayout glassText = new LinearLayout(activity);
        glassText.setOrientation(LinearLayout.VERTICAL);
        TextView glassTitle = new TextView(activity);
        glassTitle.setText(Localization.get("settings_nav_glass_title"));
        glassTitle.setTextColor(activity.getResources().getColor(R.color.text_primary, null));
        glassTitle.setTextSize(14);
        glassTitle.setTypeface(null, Typeface.BOLD);
        glassText.addView(glassTitle);
        TextView glassDesc = new TextView(activity);
        glassDesc.setText(Localization.get("settings_nav_glass_desc"));
        glassDesc.setTextColor(activity.getResources().getColor(R.color.text_secondary, null));
        glassDesc.setTextSize(12);
        glassText.addView(glassDesc);
        glassRow.addView(glassText, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LiquidSwitch glassSwitch = new LiquidSwitch(activity);
        glassSwitch.setChecked(prefs.getBoolean(PREF_NAV_GLASS, true));
        glassSwitch.setContentDescription(Localization.get("settings_nav_glass_title"));
        glassSwitch.setOnCheckedChangeListener(enabled -> {
            prefs.edit().putBoolean(PREF_NAV_GLASS, enabled).apply();
            activity.setNavigationGlassEnabled(enabled);
        });
        glassRow.addView(glassSwitch);
        glassRow.setOnClickListener(v -> glassSwitch.toggle());
        // Material Design replaces the glass look everywhere, so this switch has nothing to do while it is chosen
        if (prefs.getBoolean(PREF_UI_MATERIAL, false)) {
            glassSwitch.setEnabled(false);
            glassRow.setEnabled(false);
            glassRow.setOnClickListener(null);
            glassRow.setAlpha(0.45f);
        }
        glassCard.addView(glassRow);
        container.addView(glassCard);

        // The design choice: Liquid Glass or plain Material Design (buttons, sliders, cards, switches, bottom bar).
        UiHelper.addSectionHeader(activity, container, Localization.get("settings_design_section"));
        LinearLayout designCard = UiHelper.createCard(activity);
        final boolean material = prefs.getBoolean(PREF_UI_MATERIAL, false);
        UiHelper.createSelectableRow(activity, designCard, Localization.get("design_glass"), Localization.get("design_glass_d"),
                !material, v -> { if (material) setDesign(activity, prefs, false); });
        UiHelper.addDivider(activity, designCard);
        UiHelper.createSelectableRow(activity, designCard, Localization.get("design_material"), Localization.get("design_material_d"),
                material, v -> { if (!material) setDesign(activity, prefs, true); });
        container.addView(designCard);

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
            tvCoreStatus.setTextColor(activity.getResources().getColor(R.color.accent_mint, null));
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
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
    }

    public static void applyLanguage(String lang) {
        try {
            LocaleListCompat appLocales = LocaleListCompat.forLanguageTags(lang);
            AppCompatDelegate.setApplicationLocales(appLocales);
        } catch (Throwable ignored) {}
    }

    private static void setDesign(MainActivity activity, SharedPreferences prefs, boolean material) {
        prefs.edit().putBoolean(PREF_UI_MATERIAL, material).apply();
        com.neorbit.ui.glass.UiDesign.setMaterial(material);
        activity.recreate(); // cards are drawn at build time, so rebuild every screen with the new look
    }
}
