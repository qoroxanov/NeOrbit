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
        // Keep the widget components in step with their switches, so a widget added in a later build shows up too.
        syncWidget(activity, com.neorbit.glass.GlassIconWidget.class, prefs.getBoolean(ConfigConstants.KEY_OOS7_GLASS_ICONS, false));
        boolean cardsOn = prefs.getBoolean(ConfigConstants.KEY_OOS7_GLASS_CARDS, false);
        syncWidget(activity, com.neorbit.glass.GlassClockWidget.class, cardsOn);
        syncWidget(activity, com.neorbit.glass.GlassBatteryWidget.class, cardsOn);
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

        // Glass icon options, like OriginOS Studio: glyph colour, shape, tile size, label, and an add button.
        UiHelper.addSectionHeader(context, container, Localization.get("beta_icons_opts"));
        addChoice(context, container, prefs, onSettingsChanged, ConfigConstants.KEY_OOS7_ICON_COLOR, 0,
                new String[]{"beta_icon_color_asis", "beta_icon_color_white", "beta_icon_color_wall"}, activity);
        addChoice(context, container, prefs, onSettingsChanged, ConfigConstants.KEY_OOS7_ICON_SHAPE, 0,
                new String[]{"beta_icon_shape_circle", "beta_icon_shape_squircle", "beta_icon_shape_square"}, activity);
        LinearLayout sizeCard = UiHelper.createCard(context);
        int curSize = prefs.getInt(ConfigConstants.KEY_OOS7_ICON_SIZE, 60);
        int[] sizes = {54, 58, 60, 64, 68};
        for (int i = 0; i < sizes.length; i++) {
            final int sz = sizes[i];
            if (i > 0) UiHelper.addDivider(context, sizeCard);
            UiHelper.createSelectableRow(context, sizeCard, sz + " dp", i == 2 ? Localization.get("beta_icon_size_default") : "",
                    curSize == sz, v -> {
                        prefs.edit().putInt(ConfigConstants.KEY_OOS7_ICON_SIZE, sz).apply();
                        com.neorbit.glass.GlassIconWidget.refreshAll(context);
                        build(activity, container, prefs, onSettingsChanged);
                    });
        }
        container.addView(sizeCard);
        LinearLayout labelCard = UiHelper.createCard(context);
        UiHelper.createSwitchRow(context, labelCard, Localization.get("beta_icon_label"), Localization.get("beta_icon_label_d"),
                prefs.getBoolean(ConfigConstants.KEY_OOS7_ICON_LABEL, false), (btn, checked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_OOS7_ICON_LABEL, checked).apply();
                    com.neorbit.glass.GlassIconWidget.refreshAll(context);
                });
        container.addView(labelCard);
        com.neorbit.ui.glass.LiquidTextButton addBtn = UiHelper.createPrimaryButton(context, Localization.get("beta_icon_add"));
        addBtn.setOnClickListener(v -> {
            android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(context);
            if (!prefs.getBoolean(ConfigConstants.KEY_OOS7_GLASS_ICONS, false)) {
                android.widget.Toast.makeText(context, Localization.get("beta_icon_enable_first"), android.widget.Toast.LENGTH_LONG).show();
            } else {
                boolean sent = false;
                try {
                    sent = m.isRequestPinAppWidgetSupported() && m.requestPinAppWidget(
                            new android.content.ComponentName(context, com.neorbit.glass.GlassIconWidget.class), null, null);
                } catch (Throwable ignored) {}
                if (sent) {
                    // the launcher shows the confirmation on the home screen, so bring it forward
                    android.widget.Toast.makeText(context, Localization.get("beta_icon_pin_requested"), android.widget.Toast.LENGTH_LONG).show();
                    goHome(context);
                } else {
                    new android.app.AlertDialog.Builder(context)
                            .setTitle(Localization.get("beta_icon_manual_title"))
                            .setMessage(Localization.get("beta_icon_manual_body"))
                            .setPositiveButton(Localization.get("beta_icon_go_home"), (d, w) -> goHome(context))
                            .setNegativeButton(android.R.string.cancel, null)
                            .show();
                }
            }
        });
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 52));
        addLp.topMargin = UiHelper.dp(context, 12);
        container.addView(addBtn, addLp);

        // Glass card widgets: switch (turns the widget on in the picker) and the card style.
        LinearLayout cardsCard = UiHelper.createCard(context);
        UiHelper.createSwitchRow(context, cardsCard,
                Localization.get("beta_cards_title"),
                Localization.get("beta_cards_desc"),
                prefs.getBoolean(ConfigConstants.KEY_OOS7_GLASS_CARDS, false),
                (btn, checked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_OOS7_GLASS_CARDS, checked).apply();
                    Class<?>[] cardWidgets = {com.neorbit.glass.GlassClockWidget.class, com.neorbit.glass.GlassBatteryWidget.class};
                    for (Class<?> w : cardWidgets) {
                        context.getPackageManager().setComponentEnabledSetting(
                                new android.content.ComponentName(context, w),
                                checked ? android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                        : android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                android.content.pm.PackageManager.DONT_KILL_APP);
                    }
                });
        container.addView(cardsCard);
        UiHelper.addSectionHeader(context, container, Localization.get("beta_card_style_hdr"));
        LinearLayout cardStyleCard = UiHelper.createCard(context);
        String[] cardKeys = {"beta_card_glass", "beta_card_plain", "beta_card_accent", "beta_card_none"};
        int curCard = prefs.getInt(ConfigConstants.KEY_OOS7_CARD_STYLE, 0);
        for (int i = 0; i < cardKeys.length; i++) {
            final int cs = i;
            if (i > 0) UiHelper.addDivider(context, cardStyleCard);
            UiHelper.createSelectableRow(context, cardStyleCard, Localization.get(cardKeys[i]), "", curCard == i, v -> {
                prefs.edit().putInt(ConfigConstants.KEY_OOS7_CARD_STYLE, cs).apply();
                com.neorbit.glass.GlassClockWidget.refreshAll(context);
                com.neorbit.glass.GlassBatteryWidget.refreshAll(context);
                build(activity, container, prefs, onSettingsChanged);
            });
        }
        container.addView(cardStyleCard);
        UiHelper.addSectionHeader(context, container, Localization.get("beta_clock_tap_hdr"));
        LinearLayout tapCard = UiHelper.createCard(context);
        String[] tapKeys = {"beta_clock_tap_clock", "beta_clock_tap_neorbit"};
        int curTap = prefs.getInt(ConfigConstants.KEY_OOS7_CLOCK_TAP, 0);
        for (int i = 0; i < tapKeys.length; i++) {
            final int tp = i;
            if (i > 0) UiHelper.addDivider(context, tapCard);
            UiHelper.createSelectableRow(context, tapCard, Localization.get(tapKeys[i]), "", curTap == i, v -> {
                prefs.edit().putInt(ConfigConstants.KEY_OOS7_CLOCK_TAP, tp).apply();
                com.neorbit.glass.GlassClockWidget.refreshAll(context);
                build(activity, container, prefs, onSettingsChanged);
            });
        }
        container.addView(tapCard);
        UiHelper.addSectionHeader(context, container, Localization.get("beta_battery_tap_hdr"));
        LinearLayout batTapCard = UiHelper.createCard(context);
        String[] batKeys = {"beta_battery_tap_settings", "beta_clock_tap_neorbit"};
        int curBat = prefs.getInt(ConfigConstants.KEY_OOS7_BATTERY_TAP, 0);
        for (int i = 0; i < batKeys.length; i++) {
            final int bt = i;
            if (i > 0) UiHelper.addDivider(context, batTapCard);
            UiHelper.createSelectableRow(context, batTapCard, Localization.get(batKeys[i]), "", curBat == i, v -> {
                prefs.edit().putInt(ConfigConstants.KEY_OOS7_BATTERY_TAP, bt).apply();
                com.neorbit.glass.GlassBatteryWidget.refreshAll(context);
                build(activity, container, prefs, onSettingsChanged);
            });
        }
        container.addView(batTapCard);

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

    // One card of mutually exclusive rows for an int preference; changing it re-renders the placed glass icons.
    private static void addChoice(Context context, LinearLayout container, SharedPreferences prefs, Runnable changed,
                                  String key, int def, String[] labelKeys, MainActivity activity) {
        LinearLayout card = UiHelper.createCard(context);
        int cur = prefs.getInt(key, def);
        for (int i = 0; i < labelKeys.length; i++) {
            final int val = i;
            if (i > 0) UiHelper.addDivider(context, card);
            UiHelper.createSelectableRow(context, card, Localization.get(labelKeys[i]), "", cur == i, v -> {
                prefs.edit().putInt(key, val).apply();
                com.neorbit.glass.GlassIconWidget.refreshAll(context);
                build(activity, container, prefs, changed);
            });
        }
        container.addView(card);
    }

    private static void goHome(Context context) {
        context.startActivity(new android.content.Intent(android.content.Intent.ACTION_MAIN)
                .addCategory(android.content.Intent.CATEGORY_HOME)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private static void syncWidget(Context context, Class<?> widget, boolean on) {
        context.getPackageManager().setComponentEnabledSetting(new android.content.ComponentName(context, widget),
                on ? android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                   : android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                android.content.pm.PackageManager.DONT_KILL_APP);
    }
}
