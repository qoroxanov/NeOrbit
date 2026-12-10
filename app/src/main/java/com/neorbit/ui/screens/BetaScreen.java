package com.neorbit.ui.screens;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.neorbit.ConfigConstants;
import com.neorbit.MainActivity;
import com.neorbit.R;
import com.neorbit.ui.Localization;
import com.neorbit.ui.UiHelper;

/** Beta features: things that are still rough and off by default. */
public final class BetaScreen {

    private BetaScreen() {}

    public static void build(MainActivity activity, LinearLayout container, SharedPreferences prefs, Runnable onSettingsChanged) {
        container.removeAllViews();
        Context context = activity;

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, UiHelper.dp(context, 18));

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.ic_grid);
        icon.setBackgroundResource(R.drawable.bg_circle_badge);
        icon.setPadding(UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10));
        header.addView(icon, new LinearLayout.LayoutParams(UiHelper.dp(context, 48), UiHelper.dp(context, 48)));

        LinearLayout headerText = new LinearLayout(context);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(UiHelper.dp(context, 14), 0, 0, 0);

        TextView title = new TextView(context);
        title.setText(Localization.get("beta_title"));
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        headerText.addView(title);

        TextView subtitle = new TextView(context);
        subtitle.setText(Localization.get("beta_subtitle"));
        subtitle.setTextSize(13);
        subtitle.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        subtitle.setPadding(0, UiHelper.dp(context, 2), 0, 0);
        headerText.addView(subtitle);

        header.addView(headerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(header);

        UiHelper.addSectionHeader(context, container, Localization.get("settings_beta_section"));
        LinearLayout card = UiHelper.createCard(context);
        UiHelper.createSwitchRow(context, card,
                Localization.get("beta_glass_title"),
                Localization.get("beta_glass_desc"),
                prefs.getBoolean(ConfigConstants.KEY_OOS7_GLASS, false),
                (btn, checked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_OOS7_GLASS, checked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });
        container.addView(card);

        LinearLayout iconsCard = UiHelper.createCard(context);
        UiHelper.createSwitchRow(context, iconsCard,
                Localization.get("beta_icons_title"),
                Localization.get("beta_icons_desc"),
                prefs.getBoolean(ConfigConstants.KEY_OOS7_GLASS_ICONS, false),
                (btn, checked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_OOS7_GLASS_ICONS, checked).apply();
                    // the widget stays out of the picker until the switch is on
                    context.getPackageManager().setComponentEnabledSetting(
                            new android.content.ComponentName(context, com.neorbit.glass.GlassIconWidget.class),
                            checked ? android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                    : android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            android.content.pm.PackageManager.DONT_KILL_APP);
                });
        container.addView(iconsCard);

        // Style: 0 follows the system texture-effects setting, 1..3 force STRONG / MEDIUM / PURE.
        LinearLayout styleCard = UiHelper.createCard(context);
        String[] keys = {"auto", "strong", "medium", "pure"};
        int cur = prefs.getInt(ConfigConstants.KEY_OOS7_GLASS_STYLE, 0);
        for (int i = 0; i < keys.length; i++) {
            final int style = i;
            if (i > 0) UiHelper.addDivider(context, styleCard);
            UiHelper.createSelectableRow(context, styleCard,
                    Localization.get("beta_glass_style_" + keys[i]),
                    Localization.get("beta_glass_style_" + keys[i] + "_d"),
                    cur == i, v -> {
                        prefs.edit().putInt(ConfigConstants.KEY_OOS7_GLASS_STYLE, style).apply();
                        if (onSettingsChanged != null) onSettingsChanged.run();
                        build(activity, container, prefs, onSettingsChanged);
                    });
        }
        container.addView(styleCard);

        TextView credit = new TextView(context);
        credit.setText(Localization.get("beta_glass_credit"));
        credit.setTextSize(12);
        credit.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        credit.setPadding(UiHelper.dp(context, 4), UiHelper.dp(context, 12), 0, 0);
        container.addView(credit);
    }
}
