package com.neorbit.ui.screens;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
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
        syncWidget(activity, com.neorbit.glass.GlassCalendarWidget.class, cardsOn);
        syncWidget(activity, com.neorbit.glass.GlassStackWidget.class, cardsOn);
        syncWidget(activity, com.neorbit.glass.GlassClockDateWidget.class, cardsOn);
        syncWidget(activity, com.neorbit.glass.GlassClockSunWidget.class, cardsOn);
        syncWidget(activity, com.neorbit.glass.GlassMonitorWidget.class, cardsOn);
        syncWidget(activity, com.neorbit.glass.GlassWeatherWidget.class, cardsOn);
        syncWidget(activity, com.neorbit.glass.GlassNoteWidget.class, cardsOn);
        syncWidget(activity, com.neorbit.glass.GlassCountdownWidget.class, cardsOn);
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

        addGallery(activity, context, container, prefs);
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

        LinearLayout realCard = UiHelper.createCard(context);
        UiHelper.createSwitchRow(context, realCard, Localization.get("real_icons_title"), Localization.get("real_icons_desc"),
                prefs.getBoolean(ConfigConstants.KEY_OOS7_REAL_ICONS, false), (btn, checked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_OOS7_REAL_ICONS, checked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });
        container.addView(realCard);

        LinearLayout widgetCard = UiHelper.createCard(context);
        UiHelper.createSwitchRow(context, widgetCard, Localization.get("glass_widgets_title"), Localization.get("glass_widgets_desc"),
                prefs.getBoolean(ConfigConstants.KEY_OOS7_GLASS_WIDGETS, false), (btn, checked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_OOS7_GLASS_WIDGETS, checked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });
        container.addView(widgetCard);

        addTintSection(activity, context, container, prefs, onSettingsChanged);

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
        com.neorbit.ui.glass.LiquidTextButton massBtn = UiHelper.createPrimaryButton(context, Localization.get("mass_add"));
        massBtn.setOnClickListener(v -> massAdd(context, prefs));
        LinearLayout.LayoutParams massLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 48));
        massLp.topMargin = UiHelper.dp(context, 10);
        container.addView(massBtn, massLp);

        // Glass card widgets: switch (turns the widget on in the picker) and the card style.
        LinearLayout cardsCard = UiHelper.createCard(context);
        UiHelper.createSwitchRow(context, cardsCard,
                Localization.get("beta_cards_title"),
                Localization.get("beta_cards_desc"),
                prefs.getBoolean(ConfigConstants.KEY_OOS7_GLASS_CARDS, false),
                (btn, checked) -> {
                    prefs.edit().putBoolean(ConfigConstants.KEY_OOS7_GLASS_CARDS, checked).apply();
                    Class<?>[] cardWidgets = {com.neorbit.glass.GlassClockWidget.class, com.neorbit.glass.GlassBatteryWidget.class,
                            com.neorbit.glass.GlassCalendarWidget.class, com.neorbit.glass.GlassStackWidget.class,
                            com.neorbit.glass.GlassClockDateWidget.class, com.neorbit.glass.GlassClockSunWidget.class,
                            com.neorbit.glass.GlassMonitorWidget.class, com.neorbit.glass.GlassWeatherWidget.class,
                            com.neorbit.glass.GlassNoteWidget.class, com.neorbit.glass.GlassCountdownWidget.class};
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
                com.neorbit.glass.GlassCalendarWidget.refreshAll(context);
                com.neorbit.glass.GlassStackWidget.refreshAll(context);
                com.neorbit.glass.GlassClockDateWidget.refreshAll(context);
                com.neorbit.glass.GlassClockSunWidget.refreshAll(context);
                com.neorbit.glass.GlassMonitorWidget.refreshAll(context);
                com.neorbit.glass.GlassWeatherWidget.refreshAll(context);
                com.neorbit.glass.GlassNoteWidget.refreshAll(context);
                com.neorbit.glass.GlassCountdownWidget.refreshAll(context);
                build(activity, container, prefs, onSettingsChanged);
            });
        }
        container.addView(cardStyleCard);
        addTapSection(activity, context, container, prefs);
        UiHelper.addSectionHeader(context, container, Localization.get("beta_sun_hdr"));
        LinearLayout sunCard = UiHelper.createCard(context);
        sunCard.setOrientation(LinearLayout.VERTICAL);
        sunCard.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 12), UiHelper.dp(context, 16), UiHelper.dp(context, 14));
        TextView sunDesc = new TextView(context);
        sunDesc.setText(Localization.get("beta_sun_desc"));
        sunDesc.setTextSize(12);
        sunDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        sunCard.addView(sunDesc);
        final android.widget.EditText latEt = coordField(context, Localization.get("beta_sun_lat"), prefs.getFloat(ConfigConstants.KEY_OOS7_LAT, 41.2995f));
        final android.widget.EditText lonEt = coordField(context, Localization.get("beta_sun_lon"), prefs.getFloat(ConfigConstants.KEY_OOS7_LON, 69.2401f));
        final android.widget.EditText nameEt = coordField(context, Localization.get("beta_sun_name"), 0f);
        nameEt.setInputType(android.text.InputType.TYPE_CLASS_TEXT);
        nameEt.setText(prefs.getString(ConfigConstants.KEY_OOS7_PLACE, "Ташкент"));
        sunCard.addView(nameEt);
        sunCard.addView(latEt);
        sunCard.addView(lonEt);
        com.neorbit.ui.glass.LiquidTextButton sunSave = UiHelper.createPrimaryButton(context, Localization.get("beta_sun_save"));
        sunSave.setOnClickListener(v -> {
            try {
                float la = Float.parseFloat(latEt.getText().toString().trim().replace(',', '.'));
                float lo = Float.parseFloat(lonEt.getText().toString().trim().replace(',', '.'));
                if (Math.abs(la) > 90 || Math.abs(lo) > 180) throw new NumberFormatException();
                prefs.edit().putFloat(ConfigConstants.KEY_OOS7_LAT, la).putFloat(ConfigConstants.KEY_OOS7_LON, lo)
                        .putString(ConfigConstants.KEY_OOS7_PLACE, nameEt.getText().toString().trim()).apply();
                com.neorbit.glass.GlassWeatherWidget.invalidate(context);
                com.neorbit.glass.GlassWeatherWidget.refreshAll(context);
                com.neorbit.glass.GlassClockSunWidget.refreshAll(context);
                android.widget.Toast.makeText(context, Localization.get("beta_sun_saved"), android.widget.Toast.LENGTH_SHORT).show();
            } catch (NumberFormatException e) {
                android.widget.Toast.makeText(context, Localization.get("beta_sun_bad"), android.widget.Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout.LayoutParams ssLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 46));
        ssLp.topMargin = UiHelper.dp(context, 10);
        sunCard.addView(sunSave, ssLp);
        container.addView(sunCard);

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
        credit.setText(Localization.get("beta_glass_credit") + "\n" + Localization.get("beta_glass_credit_dev"));
        // the author's GitHub page, one tap away
        credit.setOnClickListener(v -> {
            try {
                context.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://github.com/Holy3holy-dev")));
            } catch (Exception ignored) { }
        });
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

    // ---- widget gallery: one block per widget with a preview picture and an Add button ----

    private static void addGallery(MainActivity activity, Context context, LinearLayout container, SharedPreferences prefs) {
        UiHelper.addSectionHeader(context, container, Localization.get("beta_gallery_hdr"));
        // Like the OriginOS Studio list: a full-width stack block, then a two-column grid of tiles with a preview,
        // the name, the size and a "+" button.
        Object[][] stack = {{"beta_w_stack_title", "beta_w_stack_desc", 4, "4", com.neorbit.glass.GlassStackWidget.class, ConfigConstants.KEY_OOS7_GLASS_CARDS}};
        addGalleryBlock(context, container, prefs, stack[0]);
        Object[][] tiles = {
                {"beta_w_icon_title", "1×1", 0, "1×1", com.neorbit.glass.GlassIconWidget.class, ConfigConstants.KEY_OOS7_GLASS_ICONS},
                {"beta_w_clock_title", "2×1", 1, "2×1", com.neorbit.glass.GlassClockWidget.class, ConfigConstants.KEY_OOS7_GLASS_CARDS},
                {"beta_w_battery_title", "2×1", 2, "2×1", com.neorbit.glass.GlassBatteryWidget.class, ConfigConstants.KEY_OOS7_GLASS_CARDS},
                {"beta_w_calendar_title", "2×2", 3, "2×2", com.neorbit.glass.GlassCalendarWidget.class, ConfigConstants.KEY_OOS7_GLASS_CARDS},
                {"beta_w_clockdate_title", "4×2", 5, "4×2", com.neorbit.glass.GlassClockDateWidget.class, ConfigConstants.KEY_OOS7_GLASS_CARDS},
                {"beta_w_clocksun_title", "4×1", 6, "4×1", com.neorbit.glass.GlassClockSunWidget.class, ConfigConstants.KEY_OOS7_GLASS_CARDS},
                {"beta_w_monitor_title", "4×2", 7, "4×2", com.neorbit.glass.GlassMonitorWidget.class, ConfigConstants.KEY_OOS7_GLASS_CARDS},
                {"beta_w_weather_title", "4×2", 8, "4×2", com.neorbit.glass.GlassWeatherWidget.class, ConfigConstants.KEY_OOS7_GLASS_CARDS},
                {"beta_w_note_title", "4×2", 9, "4×2", com.neorbit.glass.GlassNoteWidget.class, ConfigConstants.KEY_OOS7_GLASS_CARDS},
                {"beta_w_countdown_title", "2×2", 10, "2×2", com.neorbit.glass.GlassCountdownWidget.class, ConfigConstants.KEY_OOS7_GLASS_CARDS},
        };
        for (int i = 0; i < tiles.length; i += 2) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.topMargin = UiHelper.dp(context, 10);
            for (int j = i; j < Math.min(i + 2, tiles.length); j++) {
                LinearLayout tile = galleryTile(context, prefs, tiles[j]);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                tlp.setMarginStart(j % 2 == 1 ? UiHelper.dp(context, 10) : 0);
                row.addView(tile, tlp);
            }
            container.addView(row, rlp);
        }
    }

    /** The full-width stack block: preview, description and the "To desktop" button. */
    private static void addGalleryBlock(Context context, LinearLayout container, SharedPreferences prefs, Object[] it) {
        LinearLayout card = UiHelper.createCard(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));
        TextView title = new TextView(context);
        title.setText(Localization.get((String) it[0]));
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        card.addView(title);
        ImageView preview = new ImageView(context);
        preview.setImageBitmap(preview(context, (Integer) it[2], 320));
        preview.setAdjustViewBounds(true);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 120));
        plp.topMargin = UiHelper.dp(context, 10);
        card.addView(preview, plp);
        TextView desc = new TextView(context);
        desc.setText(Localization.get((String) it[1]));
        desc.setTextSize(12);
        desc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        desc.setPadding(0, UiHelper.dp(context, 8), 0, 0);
        card.addView(desc);
        com.neorbit.ui.glass.LiquidTextButton add = UiHelper.createPrimaryButton(context, Localization.get("beta_w_to_desktop"));
        final Class<?> widget = (Class<?>) it[4];
        final String key = (String) it[5];
        add.setOnClickListener(v -> pinWidget(context, prefs, widget, key, "NeOrbit glass stack"));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 48));
        alp.topMargin = UiHelper.dp(context, 12);
        card.addView(add, alp);
        com.neorbit.ui.glass.LiquidTextButton comp = UiHelper.createGlassButton(context, Localization.get("stack_comp"));
        comp.setOnClickListener(v -> chooseStackPages(context, prefs));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 44));
        clp.topMargin = UiHelper.dp(context, 8);
        card.addView(comp, clp);
        container.addView(card);
    }

    /** The "Composition" dialog of the stack: which pages the stack flips through, at least one. */
    private static void chooseStackPages(Context context, SharedPreferences prefs) {
        final String[] names = {Localization.get("stack_p_clock"), Localization.get("stack_p_battery"), Localization.get("stack_p_calendar"),
                Localization.get("stack_p_monitor"), Localization.get("stack_p_weather")};
        final int cur = prefs.getInt(ConfigConstants.KEY_OOS7_STACK_PAGES, 7) & 31;
        final boolean[] on = new boolean[5];
        for (int i = 0; i < 5; i++) on[i] = (cur & (1 << i)) != 0;
        UiHelper.showStyled(new android.app.AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(Localization.get("stack_comp"))
                .setMultiChoiceItems(names, on, (d, which, checked) -> on[which] = checked)
                .setPositiveButton(Localization.get("note_save"), (d, w) -> {
                    int mask = 0;
                    for (int i = 0; i < 5; i++) if (on[i]) mask |= 1 << i;
                    if (mask == 0) {
                        android.widget.Toast.makeText(context, Localization.get("stack_comp_min"), android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    prefs.edit().putInt(ConfigConstants.KEY_OOS7_STACK_PAGES, mask).apply();
                    com.neorbit.glass.GlassStackWidget.refreshAll(context);
                })
                .setNegativeButton(android.R.string.cancel, null)
                );
    }

    /** A grid tile: picture, size badge, name and a round "+" that adds the widget. */
    private static LinearLayout galleryTile(Context context, SharedPreferences prefs, Object[] it) {
        LinearLayout tile = UiHelper.createCard(context);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 12));
        ImageView preview = new ImageView(context);
        preview.setImageBitmap(preview(context, (Integer) it[2], 170));
        preview.setAdjustViewBounds(true);
        tile.addView(preview, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiHelper.dp(context, 96)));
        LinearLayout bottom = new LinearLayout(context);
        bottom.setOrientation(LinearLayout.HORIZONTAL);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout names = new LinearLayout(context);
        names.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(context);
        name.setText(Localization.get((String) it[0]).replaceAll("\\s*\\d×\\d$", ""));
        name.setTextSize(14);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        names.addView(name);
        TextView size = new TextView(context);
        size.setText((String) it[3]);
        size.setTextSize(11);
        size.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        names.addView(size);
        bottom.addView(names, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView plus = new TextView(context);
        plus.setText("+");
        plus.setTextSize(22);
        plus.setGravity(Gravity.CENTER);
        plus.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        plus.setBackgroundResource(R.drawable.bg_circle_badge);
        final Class<?> widget = (Class<?>) it[4];
        final String key = (String) it[5];
        final String label = "NeOrbit " + (widget == com.neorbit.glass.GlassIconWidget.class ? "glass icon"
                : widget == com.neorbit.glass.GlassClockWidget.class ? "glass clock"
                : widget == com.neorbit.glass.GlassBatteryWidget.class ? "glass battery"
                : widget == com.neorbit.glass.GlassClockDateWidget.class ? "glass clock and date"
                : widget == com.neorbit.glass.GlassClockSunWidget.class ? "glass clock and sunrise"
                : widget == com.neorbit.glass.GlassMonitorWidget.class ? "glass system monitor"
                : widget == com.neorbit.glass.GlassWeatherWidget.class ? "glass weather"
                : widget == com.neorbit.glass.GlassNoteWidget.class ? "glass quick note"
                : widget == com.neorbit.glass.GlassCountdownWidget.class ? "glass countdown" : "glass calendar");
        View.OnClickListener add = v -> pinWidget(context, prefs, widget, key, label);
        plus.setOnClickListener(add);
        tile.setOnClickListener(add);
        bottom.addView(plus, new LinearLayout.LayoutParams(UiHelper.dp(context, 36), UiHelper.dp(context, 36)));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = UiHelper.dp(context, 8);
        tile.addView(bottom, blp);
        return tile;
    }

    /**
     * Turns the widget on and shows how to put it on the home screen. The vivo launcher accepts a pin request but never
     * shows its confirmation, so the guide dialog is the reliable path, with a shortcut to the home screen.
     */
    private static void pinWidget(Context context, SharedPreferences prefs, Class<?> widget, String key, String label) {
        prefs.edit().putBoolean(key, true).apply(); // adding a widget implies the feature is on
        syncWidget(context, widget, true);
        // One tap, like OriginOS Studio: the launcher's own widget card (needs the normal-level JUMP_ORIGIN permission).
        if (com.neorbit.glass.OriginJump.start(context, widget)) {
            android.widget.Toast.makeText(context, Localization.get("beta_icon_pin_requested"), android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        // Ask the launcher to pin it. On this vivo launcher the request is accepted but the widget is not added for a
        // normal app, so the guide dialog below always follows; where pinning does work, the launcher acts on its own.
        try {
            android.appwidget.AppWidgetManager m = android.appwidget.AppWidgetManager.getInstance(context);
            if (m.isRequestPinAppWidgetSupported()) {
                android.app.PendingIntent done = android.app.PendingIntent.getBroadcast(context, 7,
                        new android.content.Intent("com.neorbit.PIN_DONE").setPackage(context.getPackageName()),
                        android.app.PendingIntent.FLAG_MUTABLE | android.app.PendingIntent.FLAG_UPDATE_CURRENT);
                m.requestPinAppWidget(new android.content.ComponentName(context, widget), null, done);
            }
        } catch (Throwable ignored) {}
        UiHelper.showStyled(new android.app.AlertDialog.Builder(context)
                .setTitle(Localization.get("beta_icon_manual_title"))
                .setMessage(Localization.get("beta_icon_manual_body") + "\n\n" + label)
                .setPositiveButton(Localization.get("beta_icon_go_home"), (d, w) -> goHome(context))
                .setNegativeButton(android.R.string.cancel, null)
                );
    }

    /** A drawn picture of the widget on a wallpaper-like backdrop: 0 glass icons, 1 clock card, 2 battery card. */
    private static Bitmap preview(Context context, int kind, int widthDp) {
        float d = context.getResources().getDisplayMetrics().density;
        int w = Math.round(widthDp * d), h = Math.round(120 * d);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new android.graphics.LinearGradient(0, 0, w, h, 0xFF3361CC, 0xFF91ABE6, android.graphics.Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(0, 0, w, h), 16 * d, 16 * d, p);
        p.setShader(null);

        Paint glass = new Paint(Paint.ANTI_ALIAS_FLAG);
        glass.setColor(0x55FFFFFF);
        Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(1.5f * d);
        edge.setColor(0xAAFFFFFF);
        Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        text.setColor(Color.WHITE);
        text.setTypeface(Typeface.DEFAULT_BOLD);

        if (kind == 0) {
            float r = Math.min(30 * d, w * 0.11f), cy = h / 2f;
            android.graphics.drawable.Drawable icon = null;
            try { icon = context.getPackageManager().getApplicationIcon(context.getPackageName()); } catch (Throwable ignored) {}
            for (int i = 0; i < 3; i++) {
                float cx = w * (0.25f + 0.25f * i);
                c.drawCircle(cx, cy, r, glass);
                c.drawCircle(cx, cy, r, edge);
                if (icon != null) {
                    icon.setBounds(Math.round(cx - r * 0.6f), Math.round(cy - r * 0.6f), Math.round(cx + r * 0.6f), Math.round(cy + r * 0.6f));
                    icon.draw(c);
                }
            }
        } else if (kind == 10) {
            RectF card = new RectF(w * 0.30f, h * 0.06f, w * 0.70f, h * 0.94f);
            c.drawRoundRect(card, 22 * d, 22 * d, glass);
            c.drawRoundRect(card, 22 * d, 22 * d, edge);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(Math.min(12 * d, w * 0.06f));
            text.setAlpha(210);
            c.drawText(Localization.get("cd_default_title"), card.centerX(), card.top + 24 * d, text);
            text.setAlpha(255);
            text.setTypeface(Typeface.DEFAULT_BOLD);
            text.setTextSize(Math.min(42 * d, w * 0.2f));
            c.drawText("22", card.centerX(), card.top + 66 * d, text);
            text.setTypeface(Typeface.DEFAULT);
            text.setTextSize(Math.min(12 * d, w * 0.06f));
            c.drawText(Localization.get("cd_day2") + " " + Localization.get("cd_left"), card.centerX(), card.top + 84 * d, text);
        } else if (kind == 9) {
            RectF card = new RectF(w * 0.06f, h * 0.10f, w * 0.94f, h * 0.90f);
            c.drawRoundRect(card, 22 * d, 22 * d, glass);
            c.drawRoundRect(card, 22 * d, 22 * d, edge);
            text.setTextSize(Math.min(12 * d, w * 0.055f));
            text.setAlpha(210);
            c.drawText(Localization.get("note_title"), card.left + 14 * d, card.top + 24 * d, text);
            text.setAlpha(255);
            text.setTypeface(Typeface.DEFAULT);
            text.setTextSize(Math.min(14 * d, w * 0.06f));
            c.drawText(Localization.get("note_sample1"), card.left + 14 * d, card.top + 48 * d, text);
            c.drawText(Localization.get("note_sample2"), card.left + 14 * d, card.top + 68 * d, text);
        } else if (kind == 8) {
            RectF card = new RectF(w * 0.06f, h * 0.10f, w * 0.94f, h * 0.90f);
            c.drawRoundRect(card, 22 * d, 22 * d, glass);
            c.drawRoundRect(card, 22 * d, 22 * d, edge);
            text.setTextSize(Math.min(30 * d, w * 0.15f));
            c.drawText("+5°", card.left + 12 * d, card.top + 40 * d, text);
            text.setTypeface(Typeface.DEFAULT);
            text.setTextSize(Math.min(11 * d, w * 0.05f));
            text.setAlpha(210);
            c.drawText(Localization.get("wx_cloud"), card.left + 12 * d, card.top + 56 * d, text);
            Paint em = new Paint(Paint.ANTI_ALIAS_FLAG);
            em.setTextSize(Math.min(30 * d, w * 0.14f));
            c.drawText("⛅", card.right - 14 * d - em.getTextSize(), card.top + 40 * d, em);
            em.setTextSize(Math.min(13 * d, w * 0.06f));
            for (int i = 0; i < 4; i++) c.drawText("☁️", card.left + 12 * d + i * (card.width() - 24 * d) / 4f, card.bottom - 12 * d, em);
        } else if (kind == 7) {
            RectF card = new RectF(w * 0.06f, h * 0.14f, w * 0.94f, h * 0.86f);
            c.drawRoundRect(card, 22 * d, 22 * d, glass);
            c.drawRoundRect(card, 22 * d, 22 * d, edge);
            float rr = Math.min(20 * d, w * 0.085f);
            Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(4 * d);
            ring.setStrokeCap(Paint.Cap.ROUND);
            int[] tint = {0xFF4DD0B8, 0xFFFFC94D};
            float[] sweep = {266, 126};
            for (int i = 0; i < 2; i++) {
                float cx = card.left + rr + 14 * d + i * (2 * rr + 10 * d), cy = card.centerY();
                ring.setColor(0x55FFFFFF);
                c.drawArc(new RectF(cx - rr, cy - rr, cx + rr, cy + rr), 0, 360, false, ring);
                ring.setColor(tint[i]);
                c.drawArc(new RectF(cx - rr, cy - rr, cx + rr, cy + rr), -90, sweep[i], false, ring);
            }
            text.setTextSize(Math.min(14 * d, w * 0.06f));
            float tx = card.left + 4 * rr + 40 * d;
            c.drawText("63% · 35.6°C", tx, card.centerY() - 4 * d, text);
            text.setTypeface(Typeface.DEFAULT);
            text.setTextSize(Math.min(11 * d, w * 0.05f));
            text.setAlpha(210);
            c.drawText("10d 4h", tx, card.centerY() + 14 * d, text);
        } else if (kind == 6) {
            RectF card = new RectF(w * 0.06f, h * 0.30f, w * 0.94f, h * 0.70f);
            c.drawRoundRect(card, 20 * d, 20 * d, glass);
            c.drawRoundRect(card, 20 * d, 20 * d, edge);
            text.setTextSize(Math.min(24 * d, w * 0.15f));
            c.drawText("15:21", card.left + 10 * d, card.centerY() + 8 * d, text);
            float ar = Math.min(18 * d, w * 0.10f), ax = card.right - ar - 12 * d, ay = card.bottom - 10 * d;
            edge.setStrokeWidth(1.5f * d);
            c.drawArc(new RectF(ax - ar, ay - ar, ax + ar, ay + ar), 180, 180, false, edge);
            Paint sun = new Paint(Paint.ANTI_ALIAS_FLAG);
            sun.setColor(0xFFFFC94D);
            c.drawCircle(ax + ar * 0.5f, ay - ar * 0.86f, 3.5f * d, sun);
        } else if (kind == 5) {
            RectF card = new RectF(w * 0.06f, h * 0.14f, w * 0.94f, h * 0.86f);
            c.drawRoundRect(card, 22 * d, 22 * d, glass);
            c.drawRoundRect(card, 22 * d, 22 * d, edge);
            text.setTextSize(Math.min(34 * d, w * 0.2f));
            c.drawText("15:21", card.left + 12 * d, card.centerY() + 2 * d, text);
            text.setTypeface(Typeface.DEFAULT);
            text.setTextSize(Math.min(11 * d, w * 0.07f));
            text.setAlpha(210);
            c.drawText(new java.text.SimpleDateFormat("EEEE, d MMMM", java.util.Locale.getDefault()).format(new java.util.Date()),
                    card.left + 12 * d, card.centerY() + 22 * d, text);
            float br = Math.min(20 * d, w * 0.11f);
            c.drawCircle(card.right - br - 10 * d, card.centerY(), br, glass);
            c.drawCircle(card.right - br - 10 * d, card.centerY(), br, edge);
        } else if (kind == 4) {
            for (int i = 2; i >= 0; i--) {
                float off = i * 9 * d;
                RectF card = new RectF(w * 0.30f + off, h * 0.10f + off, w * 0.70f + off, h * 0.84f + off);
                glass.setAlpha(i == 0 ? 90 : 55);
                c.drawRoundRect(card, 20 * d, 20 * d, glass);
                c.drawRoundRect(card, 20 * d, 20 * d, edge);
            }
            text.setTextSize(24 * d);
            c.drawText("15:21", w * 0.30f + 12 * d, h * 0.10f + 52 * d, text);
            text.setTypeface(Typeface.DEFAULT);
            text.setTextSize(13 * d);
            text.setAlpha(210);
            c.drawText("‹   ›", w * 0.30f + 14 * d, h * 0.84f - 6 * d, text);
        } else if (kind == 3) {
            RectF card = new RectF(w * 0.30f, h * 0.06f, w * 0.70f, h * 0.94f);
            c.drawRoundRect(card, 22 * d, 22 * d, glass);
            c.drawRoundRect(card, 22 * d, 22 * d, edge);
            java.util.Date now = new java.util.Date();
            text.setTextSize(44 * d);
            c.drawText(new java.text.SimpleDateFormat("d", java.util.Locale.getDefault()).format(now), card.left + 16 * d, card.top + 50 * d, text);
            text.setTypeface(Typeface.DEFAULT);
            text.setTextSize(13 * d);
            text.setAlpha(210);
            c.drawText(new java.text.SimpleDateFormat("EEEE", java.util.Locale.getDefault()).format(now), card.left + 16 * d, card.top + 70 * d, text);
            c.drawText(new java.text.SimpleDateFormat("LLLL", java.util.Locale.getDefault()).format(now), card.left + 16 * d, card.top + 88 * d, text);
        } else {
            RectF card = new RectF(w * 0.12f, h * 0.18f, w * 0.88f, h * 0.82f);
            c.drawRoundRect(card, 22 * d, 22 * d, glass);
            c.drawRoundRect(card, 22 * d, 22 * d, edge);
            text.setTextSize(34 * d);
            c.drawText(kind == 1 ? "15:21" : "63%", card.left + 18 * d, card.centerY() + 6 * d, text);
            text.setTypeface(Typeface.DEFAULT);
            text.setTextSize(13 * d);
            text.setAlpha(210);
            c.drawText(kind == 1 ? new java.text.SimpleDateFormat("d MMMM", java.util.Locale.getDefault()).format(new java.util.Date()) : Localization.get("bat_discharging"), card.left + 18 * d, card.centerY() + 28 * d, text);
        }
        return bmp;
    }

    private static android.widget.EditText coordField(Context context, String hint, float value) {
        android.widget.EditText et = new android.widget.EditText(context);
        et.setHint(hint);
        et.setText(String.valueOf(value));
        et.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
        et.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        et.setHintTextColor(context.getResources().getColor(R.color.text_secondary, null));
        et.setSingleLine(true);
        return et;
    }

    // ---- what a widget opens on a tap: default, NeOrbit or any app, chosen per widget kind ----

    private static void addTapSection(MainActivity activity, Context context, LinearLayout container, SharedPreferences prefs) {
        UiHelper.addSectionHeader(context, container, Localization.get("tap_hdr"));
        LinearLayout card = UiHelper.createCard(context);
        String[][] kinds = {
                {"clock", "beta_w_clock_title"}, {"clockdate", "beta_w_clockdate_title"}, {"clocksun", "beta_w_clocksun_title"},
                {"battery", "beta_w_battery_title"}, {"calendar", "beta_w_calendar_title"}, {"monitor", "beta_w_monitor_title"},
                {"weather", "beta_w_weather_title"}, {"note", "beta_w_note_title"}, {"countdown", "beta_w_countdown_title"},
                {"stack", "beta_w_stack_title"}};
        for (int i = 0; i < kinds.length; i++) {
            final String key = kinds[i][0];
            if (i > 0) UiHelper.addDivider(context, card);
            UiHelper.createSelectableRow(context, card, Localization.get(kinds[i][1]), tapLabel(context, prefs.getString(TapPrefix + key, "default")),
                    false, v -> chooseTap(activity, context, container, prefs, key));
        }
        container.addView(card);
    }

    private static final String TapPrefix = com.neorbit.glass.TapAction.PREFIX;

    private static String tapLabel(Context context, String v) {
        if ("neorbit".equals(v)) return Localization.get("tap_neorbit");
        if (v.startsWith("app:")) {
            try {
                android.content.pm.PackageManager pm = context.getPackageManager();
                return pm.getApplicationLabel(pm.getApplicationInfo(v.substring(4), 0)).toString();
            } catch (Throwable t) {
                return Localization.get("tap_default");
            }
        }
        return Localization.get("tap_default");
    }

    private static void chooseTap(MainActivity activity, Context context, LinearLayout container, SharedPreferences prefs, String key) {
        final String[] items = {Localization.get("tap_default"), Localization.get("tap_neorbit"), Localization.get("tap_pick")};
        UiHelper.showStyled(new android.app.AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(Localization.get("tap_choose"))
                .setItems(items, (d, which) -> {
                    if (which == 2) { pickApp(activity, context, container, prefs, key); return; }
                    saveTap(activity, context, container, prefs, key, which == 1 ? "neorbit" : "default");
                })
                .setNegativeButton(android.R.string.cancel, null)
                );
    }

    private static void pickApp(MainActivity activity, Context context, LinearLayout container, SharedPreferences prefs, String key) {
        final android.content.pm.PackageManager pm = context.getPackageManager();
        final java.util.List<android.content.pm.ResolveInfo> apps = pm.queryIntentActivities(
                new android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER), 0);
        java.util.Collections.sort(apps, (x, y) -> x.loadLabel(pm).toString().compareToIgnoreCase(y.loadLabel(pm).toString()));
        final float dens = context.getResources().getDisplayMetrics().density;
        android.widget.ListAdapter adapter = new android.widget.BaseAdapter() {
            public int getCount() { return apps.size(); }
            public Object getItem(int i) { return apps.get(i); }
            public long getItemId(int i) { return i; }
            public android.view.View getView(int i, android.view.View v, ViewGroup parent) {
                TextView t = v instanceof TextView ? (TextView) v : new TextView(context);
                android.content.pm.ResolveInfo ri = apps.get(i);
                android.graphics.drawable.Drawable icon = ri.loadIcon(pm);
                int s = (int) (36 * dens);
                icon.setBounds(0, 0, s, s);
                t.setCompoundDrawables(icon, null, null, null);
                t.setCompoundDrawablePadding((int) (14 * dens));
                t.setPadding((int) (20 * dens), (int) (8 * dens), (int) (20 * dens), (int) (8 * dens));
                t.setTextSize(16);
                t.setTextColor(0xFFEDEDF4);
                t.setText(ri.loadLabel(pm));
                return t;
            }
        };
        UiHelper.showStyled(new android.app.AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(Localization.get("tap_pick"))
                .setAdapter(adapter, (d, which) -> saveTap(activity, context, container, prefs, key,
                        "app:" + apps.get(which).activityInfo.packageName))
                .setNegativeButton(android.R.string.cancel, null)
                );
    }

    private static void saveTap(MainActivity activity, Context context, LinearLayout container, SharedPreferences prefs, String key, String value) {
        prefs.edit().putString(TapPrefix + key, value).apply();
        com.neorbit.glass.GlassClockWidget.refreshAll(context);
        com.neorbit.glass.GlassClockDateWidget.refreshAll(context);
        com.neorbit.glass.GlassClockSunWidget.refreshAll(context);
        com.neorbit.glass.GlassBatteryWidget.refreshAll(context);
        com.neorbit.glass.GlassCalendarWidget.refreshAll(context);
        com.neorbit.glass.GlassMonitorWidget.refreshAll(context);
        com.neorbit.glass.GlassWeatherWidget.refreshAll(context);
        com.neorbit.glass.GlassNoteWidget.refreshAll(context);
        com.neorbit.glass.GlassCountdownWidget.refreshAll(context);
        com.neorbit.glass.GlassStackWidget.refreshAll(context);
        build(activity, container, prefs, null);
    }

    // Colour over the launcher's own icons and widgets (applied by the launcher hook, after a launcher restart).
    private static void addTintSection(MainActivity activity, Context context, LinearLayout container,
                                       SharedPreferences prefs, Runnable onSettingsChanged) {
        LinearLayout card = UiHelper.createCard(context);
        String[] keys = {ConfigConstants.KEY_OOS7_TINT_ICONS, ConfigConstants.KEY_OOS7_TINT_WIDGETS};
        String[] labels = {"tint_icons", "tint_widgets"};
        for (int i = 0; i < 2; i++) {
            final String key = keys[i];
            if (i > 0) UiHelper.addDivider(context, card);
            UiHelper.createSwitchRow(context, card, Localization.get(labels[i] + "_title"), Localization.get(labels[i] + "_desc"),
                    prefs.getBoolean(key, false), (btn, checked) -> {
                        prefs.edit().putBoolean(key, checked).apply();
                        if (onSettingsChanged != null) onSettingsChanged.run();
                        build(activity, container, prefs, onSettingsChanged);
                    });
        }
        container.addView(card);
        if (!prefs.getBoolean(keys[0], false) && !prefs.getBoolean(keys[1], false)) return;

        int[] colors = {0x4A5BFF, 0x9B6BFF, 0xFF5FA2, 0xFF5252, 0xFF9F43, 0x2FCB89};
        String[] names = {"tint_blue", "tint_violet", "tint_pink", "tint_red", "tint_orange", "tint_green"};
        int curColor = prefs.getInt(ConfigConstants.KEY_OOS7_TINT_COLOR, colors[0]);
        LinearLayout colorCard = UiHelper.createCard(context);
        for (int i = 0; i < colors.length; i++) {
            final int color = colors[i];
            if (i > 0) UiHelper.addDivider(context, colorCard);
            UiHelper.createSelectableRow(context, colorCard, Localization.get(names[i]), "", curColor == color, v -> {
                prefs.edit().putInt(ConfigConstants.KEY_OOS7_TINT_COLOR, color).apply();
                if (onSettingsChanged != null) onSettingsChanged.run();
                build(activity, container, prefs, onSettingsChanged);
            });
        }
        container.addView(colorCard);

        int curLevel = prefs.getInt(ConfigConstants.KEY_OOS7_TINT_LEVEL, 35);
        LinearLayout levelCard = UiHelper.createCard(context);
        for (int level : new int[]{20, 35, 50, 70}) {
            if (levelCard.getChildCount() > 0) UiHelper.addDivider(context, levelCard);
            UiHelper.createSelectableRow(context, levelCard, String.format(Localization.get("tint_level"), level), "", curLevel == level, v -> {
                prefs.edit().putInt(ConfigConstants.KEY_OOS7_TINT_LEVEL, level).apply();
                if (onSettingsChanged != null) onSettingsChanged.run();
                build(activity, container, prefs, onSettingsChanged);
            });
        }
        container.addView(levelCard);
    }

    // ---- batch add of app icons: pick the apps, the launcher card opens one by one, the config activity feeds the queue ----

    private static void massAdd(Context context, SharedPreferences prefs) {
        final android.content.pm.PackageManager pm = context.getPackageManager();
        final java.util.List<android.content.pm.ResolveInfo> apps = pm.queryIntentActivities(
                new android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER), 0);
        java.util.Collections.sort(apps, (x, y) -> x.loadLabel(pm).toString().compareToIgnoreCase(y.loadLabel(pm).toString()));
        final float dens = context.getResources().getDisplayMetrics().density;
        final android.widget.ListView lv = new android.widget.ListView(context);
        lv.setChoiceMode(android.widget.ListView.CHOICE_MODE_MULTIPLE);
        lv.setAdapter(new android.widget.BaseAdapter() {
            public int getCount() { return apps.size(); }
            public Object getItem(int i) { return apps.get(i); }
            public long getItemId(int i) { return i; }
            public android.view.View getView(int i, android.view.View v, ViewGroup parent) {
                android.widget.CheckedTextView t = v instanceof android.widget.CheckedTextView ? (android.widget.CheckedTextView) v
                        : (android.widget.CheckedTextView) android.view.LayoutInflater.from(context)
                                .inflate(android.R.layout.simple_list_item_multiple_choice, parent, false);
                android.content.pm.ResolveInfo ri = apps.get(i);
                android.graphics.drawable.Drawable icon = ri.loadIcon(pm);
                int s = (int) (34 * dens);
                icon.setBounds(0, 0, s, s);
                t.setCompoundDrawables(icon, null, null, null);
                t.setCompoundDrawablePadding((int) (12 * dens));
                t.setTextColor(0xFFEDEDF4);
                t.setCheckMarkTintList(android.content.res.ColorStateList.valueOf(com.neorbit.ui.UiHelper.accent(context)));
                t.setText(ri.loadLabel(pm));
                return t;
            }
        });
        UiHelper.showStyled(new android.app.AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle(Localization.get("mass_title"))
                .setView(lv)
                .setPositiveButton(Localization.get("mass_go"), (d, w) -> {
                    StringBuilder q = new StringBuilder();
                    android.util.SparseBooleanArray sel = lv.getCheckedItemPositions();
                    int n = 0;
                    for (int i = 0; i < apps.size(); i++) {
                        if (sel.get(i)) {
                            if (n++ > 0) q.append(',');
                            q.append(apps.get(i).activityInfo.packageName);
                        }
                    }
                    if (n == 0) {
                        android.widget.Toast.makeText(context, Localization.get("mass_none"), android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    prefs.edit().putBoolean(ConfigConstants.KEY_OOS7_GLASS_ICONS, true).apply();
                    syncWidget(context, com.neorbit.glass.GlassIconWidget.class, true);
                    context.getSharedPreferences("glass_icons", Context.MODE_PRIVATE).edit()
                            .putString("queue", q.toString()).putLong("queue_ts", System.currentTimeMillis()).apply();
                    if (com.neorbit.glass.OriginJump.start(context, com.neorbit.glass.GlassIconWidget.class)) {
                        android.widget.Toast.makeText(context, String.format(Localization.get("mass_started"), n), android.widget.Toast.LENGTH_LONG).show();
                    } else {
                        android.widget.Toast.makeText(context, Localization.get("beta_icon_manual_body"), android.widget.Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(android.R.string.cancel, null)
                );
    }
}
