package com.neorbit.ui.screens;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.neorbit.ModuleStatus;
import com.neorbit.R;
import com.neorbit.ui.UiHelper;

public class AboutScreen {

    public static void build(Context context, LinearLayout container,
                             android.content.SharedPreferences prefs, Runnable onSettingsChanged) {
        container.removeAllViews();

        boolean isActive = ModuleStatus.isCoreActive(context);
        boolean isInstalled = ModuleStatus.isCoreInstalled(context);
        String coreVer = ModuleStatus.getCoreVersion(context);

        FrameLayout heroCard = new FrameLayout(context);
        heroCard.setClipToOutline(true);
        heroCard.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(android.view.View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), UiHelper.dp(context, 22));
            }
        });

        // Orbital gradient shared with the dashboard.
        GradientDrawable heroBg = new GradientDrawable();
        heroBg.setShape(GradientDrawable.RECTANGLE);
        heroBg.setCornerRadius(UiHelper.dp(context, 22));
        heroBg.setColors(new int[]{Color.parseColor("#241853"), Color.parseColor("#251D45")});
        heroBg.setOrientation(GradientDrawable.Orientation.TL_BR);
        heroBg.setStroke(UiHelper.dp(context, 1),
                context.getResources().getColor(R.color.accent_mint_stroke, null));
        heroCard.setBackground(heroBg);

        // Right side: NeOrbit logo badge
        ImageView noEmblemImg = new ImageView(context);
        noEmblemImg.setImageResource(R.drawable.ic_neorbit_mark);
        noEmblemImg.setClipToOutline(true);
        noEmblemImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
        noEmblemImg.setAdjustViewBounds(true);
        noEmblemImg.setAlpha(1.0f);

        FrameLayout.LayoutParams emblemLp = new FrameLayout.LayoutParams(
                UiHelper.dp(context, 130),
                UiHelper.dp(context, 130)
        );
        emblemLp.gravity = Gravity.CENTER_VERTICAL | Gravity.END;
        emblemLp.rightMargin = UiHelper.dp(context, 14);
        heroCard.addView(noEmblemImg, emblemLp);

        // Left side: Text & Info Content Container
        LinearLayout textContent = new LinearLayout(context);
        textContent.setOrientation(LinearLayout.VERTICAL);
        textContent.setPadding(
                UiHelper.dp(context, 22),
                UiHelper.dp(context, 22),
                UiHelper.dp(context, 140), // leave room for right emblem
                UiHelper.dp(context, 22)
        );

        // Title: NeOrbit
        TextView titleTv = new TextView(context);
        titleTv.setText("NeOrbit");
        titleTv.setTextSize(22);
        titleTv.setTextColor(Color.WHITE);
        titleTv.setTypeface(null, android.graphics.Typeface.BOLD);
        textContent.addView(titleTv);

        TextView versionTv = new TextView(context);
        String versionName = "1.0.0";
        try {
            versionName = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (Throwable ignored) {}
        versionTv.setText(String.format(com.neorbit.ui.Localization.get("about_version_format"), versionName));
        versionTv.setTextSize(13);
        versionTv.setTextColor(context.getResources().getColor(R.color.accent_mint, null));
        versionTv.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams verLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        verLp.topMargin = UiHelper.dp(context, 4);
        verLp.bottomMargin = UiHelper.dp(context, 8);
        textContent.addView(versionTv, verLp);

        // Subtitle: localized
        TextView subtitleTv = new TextView(context);
        subtitleTv.setText(com.neorbit.ui.Localization.get("about_hero_subtitle"));
        subtitleTv.setTextSize(12);
        subtitleTv.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        textContent.addView(subtitleTv);

        FrameLayout.LayoutParams contentLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        contentLp.gravity = Gravity.CENTER_VERTICAL | Gravity.START;
        heroCard.addView(textContent, contentLp);

        LinearLayout.LayoutParams heroCardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                UiHelper.dp(context, 205)
        );
        heroCardLp.bottomMargin = UiHelper.dp(context, 14);
        container.addView(heroCard, heroCardLp);

        UiHelper.addSectionHeader(context, container, com.neorbit.ui.Localization.get("about_sec_info"));
        LinearLayout detailsCard = UiHelper.createCard(context);

        // Author
        createRow(context, detailsCard, com.neorbit.ui.Localization.get("about_author_label"), "TG - Qoroxanov", context.getResources().getColor(R.color.accent_mint, null), null);
        UiHelper.addDivider(context, detailsCard);

        // GitHub
        createRow(context, detailsCard, com.neorbit.ui.Localization.get("about_github"), "github.com/qoroxanov/NeOrbit", context.getResources().getColor(R.color.text_secondary, null), () -> {
            openUrl(context, "https://github.com/qoroxanov/NeOrbit");
        });
        UiHelper.addDivider(context, detailsCard);

        // Telegram
        createRow(context, detailsCard, com.neorbit.ui.Localization.get("about_telegram"), "t.me/qoroxanov", context.getResources().getColor(R.color.text_secondary, null), () -> {
            openUrl(context, "https://t.me/qoroxanov");
        });
        UiHelper.addDivider(context, detailsCard);

        createRow(context, detailsCard, com.neorbit.ui.Localization.get("about_telegram_channel"), "t.me/neorbitos", context.getResources().getColor(R.color.text_secondary, null), () -> {
            openUrl(context, "https://t.me/neorbitos");
        });
        UiHelper.addDivider(context, detailsCard);

        // Credit to the base project (required by the NeOrigin license)
        createRow(context, detailsCard, com.neorbit.ui.Localization.get("about_based_on"), "NeOrigin · NeFaniZzz", context.getResources().getColor(R.color.text_secondary, null), () -> {
            openUrl(context, "https://github.com/NeFaniZzz/NeOrigin");
        });
        UiHelper.addDivider(context, detailsCard);

        // LSPosed module status
        String statusText;
        int statusColor;
        if (isActive) {
            statusText = com.neorbit.ui.Localization.get("about_core_active_val", coreVer);
            statusColor = context.getResources().getColor(R.color.accent_mint, null);
        } else {
            statusText = com.neorbit.ui.Localization.get("core_pending");
            statusColor = context.getResources().getColor(R.color.accent_amber, null);
        }
        createRow(context, detailsCard, com.neorbit.ui.Localization.get("about_core_status"),
                statusText, statusColor, null);

        UiHelper.addDivider(context, detailsCard);
        final com.neorbit.ui.glass.LiquidSwitch[] logSwitch = new com.neorbit.ui.glass.LiquidSwitch[1];
        logSwitch[0] = UiHelper.createSwitchRow(context, detailsCard, com.neorbit.ui.Localization.get("debug_log_title"),
                com.neorbit.ui.Localization.get("debug_log_sub"),
                prefs.getBoolean(com.neorbit.ConfigConstants.KEY_DEBUG_LOG, false),
                (btn, checked) -> {
                    if (checked && !prefs.getBoolean(com.neorbit.ConfigConstants.KEY_DEBUG_LOG, false)
                            && context instanceof android.app.Activity) {
                        new com.neorbit.ui.glass.GlassDialog(context)
                                .setTitle(com.neorbit.ui.Localization.get("debug_log_warn_title"))
                                .setMessage(com.neorbit.ui.Localization.get("debug_log_warn_msg"))
                                .setPositiveButton(com.neorbit.ui.Localization.get("debug_log_enable"), (d, w) -> {
                                    prefs.edit().putBoolean(com.neorbit.ConfigConstants.KEY_DEBUG_LOG, true).apply();
                                    if (onSettingsChanged != null) onSettingsChanged.run();
                                })
                                .setNegativeButton(com.neorbit.ui.Localization.get("btn_cancel"),
                                        (d, w) -> logSwitch[0].setChecked(false))
                                .show();
                        return;
                    }
                    prefs.edit().putBoolean(com.neorbit.ConfigConstants.KEY_DEBUG_LOG, checked).apply();
                    if (onSettingsChanged != null) onSettingsChanged.run();
                });
        UiHelper.addDivider(context, detailsCard);
        createRow(context, detailsCard, com.neorbit.ui.Localization.get("debug_log_send"), "",
                context.getResources().getColor(R.color.accent_mint, null), () -> shareLog(context));

        container.addView(detailsCard);

        addPeople(context, container, "about_sec_thanks",
                new String[]{"overrtech", "NeFaniZzz", "ProjectEVA02", "ChihHreka", "oosthemes", "iqoofurry", "a3xagon", "iqoo15rtech"});
        addPeople(context, container, "about_sec_testers", new String[]{"ChihHreka", "Aromat4chai"});

        // Live glass mechanism: spec by OriginOS Studio, used with the author's permission.
        UiHelper.addSectionHeader(context, container, com.neorbit.ui.Localization.get("about_sec_glass"));
        LinearLayout glassCard = UiHelper.createCard(context);
        createInfoRow(context, glassCard, "OriginOS Studio", com.neorbit.ui.Localization.get("about_glass_value"), null);
        UiHelper.addDivider(context, glassCard);
        createInfoRow(context, glassCard, "holy3holy", com.neorbit.ui.Localization.get("about_holy_value"),
                () -> openUrl(context, "https://github.com/Holy3holy-dev"));
        container.addView(glassCard);
    }

    private static void addPeople(Context context, LinearLayout container, String titleKey, String[] names) {
        UiHelper.addSectionHeader(context, container, com.neorbit.ui.Localization.get(titleKey));
        LinearLayout card = UiHelper.createCard(context);
        for (int i = 0; i < names.length; i++) {
            if (i > 0) UiHelper.addDivider(context, card);
            String n = names[i];
            createRow(context, card, n, "t.me/" + n, context.getResources().getColor(R.color.text_secondary, null),
                    () -> openUrl(context, "https://t.me/" + n));
        }
        container.addView(card);
    }

    /** Name on top and a wrapping description below it, for values that are too long to sit on one line. */
    private static void createInfoRow(Context context, LinearLayout parent, String label, String info, Runnable onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));
        TextView tvLabel = new TextView(context);
        tvLabel.setText(label);
        tvLabel.setTextSize(14);
        tvLabel.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        tvLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        row.addView(tvLabel);
        TextView tvInfo = new TextView(context);
        tvInfo.setText(info);
        tvInfo.setTextSize(12);
        tvInfo.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        tvInfo.setPadding(0, UiHelper.dp(context, 3), 0, 0);
        row.addView(tvInfo);
        if (onClick != null) {
            row.setOnClickListener(v -> onClick.run());
            row.setBackgroundResource(android.R.drawable.list_selector_background);
        }
        parent.addView(row);
    }

    private static void createRow(Context context, LinearLayout parent, String label, String value, int valueColor, Runnable onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 14), UiHelper.dp(context, 16), UiHelper.dp(context, 14));

        TextView tvLabel = new TextView(context);
        tvLabel.setText(label);
        tvLabel.setTextSize(14);
        tvLabel.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        tvLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        row.addView(tvLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvValue = new TextView(context);
        tvValue.setText(value);
        tvValue.setTextSize(13);
        tvValue.setTextColor(valueColor);
        row.addView(tvValue);

        if (onClick != null) {
            row.setOnClickListener(v -> onClick.run());
            row.setBackgroundResource(android.R.drawable.list_selector_background);
        }

        parent.addView(row);
    }

    // SystemUI's log is root-only, so copy it with su into our cache and share that.
    private static void shareLog(Context context) {
        final java.io.File dst = new java.io.File(context.getCacheDir(), "neorbit_log.txt");
        Toast.makeText(context, "Читаю лог…", Toast.LENGTH_SHORT).show();
        com.neorbit.ShellUtils.runRootCommandAsync(
                "id; D=" + dst.getAbsolutePath() + "; S=/data/user_de/0/com.android.systemui/files/neorigin_probe.log; "
                        + "M=/data/user/0/com.vivo.musicwidgetmix/files/neorigin_probe.log; "
                        // an app's su may see a private /data; try the global mount namespace first.
                        // The music widget process keeps its own log; it goes after a marker line.
                        + "( nsenter -t 1 -m -- cp $S $D || cp $S $D ) 2>&1; "
                        + "( echo '=== com.vivo.musicwidgetmix process ==='; nsenter -t 1 -m -- cat $M || cat $M ) >> $D 2>&1; "
                        + "for P in com.android.settings com.iqoo.powersaving com.vivo.systemuiplugin; do for B in user/0 user_de/0; do L=/data/$B/$P/files/neorigin_probe.log; "
                        + "( nsenter -t 1 -m -- test -f $L || test -f $L ) && ( echo \"=== $P ($B) ===\"; nsenter -t 1 -m -- cat $L || cat $L ) >> $D 2>&1; done; done; "
                        + "chmod 666 $D 2>&1; echo rc=$?", (ok, out) ->
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                    if (!dst.exists() || dst.length() == 0) {
                        Toast.makeText(context, "Не удалось прочитать лог (su ok=" + ok + ") " + out,
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    try {
                        android.content.ContentValues v = new android.content.ContentValues();
                        v.put(android.provider.MediaStore.Downloads.DISPLAY_NAME,
                                "neorbit_log_" + System.currentTimeMillis() + ".txt");
                        v.put(android.provider.MediaStore.Downloads.MIME_TYPE, "text/plain");
                        Uri uri = context.getContentResolver().insert(
                                android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                        try (java.io.OutputStream os = context.getContentResolver().openOutputStream(uri);
                             java.io.InputStream is = new java.io.FileInputStream(dst)) {
                            byte[] buf = new byte[65536];
                            int n;
                            while ((n = is.read(buf)) > 0) os.write(buf, 0, n);
                        }
                        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_STREAM, uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        context.startActivity(Intent.createChooser(send, "Отправить лог"));
                    } catch (Throwable t) {
                        Toast.makeText(context, "Не удалось отправить: " + t, Toast.LENGTH_LONG).show();
                    }
                }));
    }

    private static void openUrl(Context context, String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            context.startActivity(intent);
        } catch (Throwable t) {
            Toast.makeText(context, "Не удалось открыть ссылку", Toast.LENGTH_SHORT).show();
        }
    }
}
