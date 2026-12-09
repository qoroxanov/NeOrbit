package com.neorbit.ui.screens;

import com.neorbit.ui.glass.LiquidTextButton;
import android.content.Context;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;


import com.neorbit.R;
import com.neorbit.SoftRebootExecutor;
import com.neorbit.ui.Localization;
import com.neorbit.ui.UiHelper;

public class RootActionsScreen {

    public static void build(Context context, LinearLayout container) {
        container.removeAllViews();

        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, UiHelper.dp(context, 18));

        ImageView icon = new ImageView(context);
        icon.setImageResource(R.drawable.ic_terminal);
        icon.setBackgroundResource(R.drawable.bg_circle_badge);
        icon.setPadding(UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10), UiHelper.dp(context, 10));
        header.addView(icon, new LinearLayout.LayoutParams(UiHelper.dp(context, 48), UiHelper.dp(context, 48)));

        LinearLayout headerText = new LinearLayout(context);
        headerText.setOrientation(LinearLayout.VERTICAL);
        headerText.setPadding(UiHelper.dp(context, 14), 0, 0, 0);

        TextView title = new TextView(context);
        title.setText(Localization.get("actions_title"));
        title.setTextSize(20);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        headerText.addView(title);

        TextView subTitle = new TextView(context);
        subTitle.setText(Localization.get("actions_subtitle"));
        subTitle.setTextSize(12);
        subTitle.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        headerText.addView(subTitle);

        header.addView(headerText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        container.addView(header);

        UiHelper.addSectionHeader(context, container, Localization.get("actions_sec_reboot"));
        LinearLayout cardReboot = UiHelper.createCard(context);
        cardReboot.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));

        TextView tvRebootDesc = new TextView(context);
        tvRebootDesc.setText(Localization.get("actions_reboot_desc"));
        tvRebootDesc.setTextSize(13);
        tvRebootDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        tvRebootDesc.setLineSpacing(0, 1.2f);
        cardReboot.addView(tvRebootDesc);

        LiquidTextButton btnReboot = UiHelper.createPrimaryButton(context, Localization.get("actions_reboot_btn"));
        LinearLayout.LayoutParams btnLp1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp1.topMargin = UiHelper.dp(context, 14);
        btnReboot.setLayoutParams(btnLp1);
        btnReboot.setOnClickListener(v -> {
            new com.neorbit.ui.glass.GlassDialog(context)
                    .setTitle(Localization.get("actions_reboot_confirm_title"))
                    .setMessage(Localization.get("actions_reboot_confirm_msg"))
                    .setPositiveButton(Localization.get("actions_reboot_btn"), (dialog, which) -> SoftRebootExecutor.softReboot(context))
                    .setNegativeButton(Localization.get("btn_cancel"), null)
                    .show();
        });
        cardReboot.addView(btnReboot);
        container.addView(cardReboot);

        UiHelper.addSectionHeader(context, container, Localization.get("actions_sec_systemui"));
        LinearLayout cardSystemUI = UiHelper.createCard(context);
        cardSystemUI.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));

        TextView tvSysDesc = new TextView(context);
        tvSysDesc.setText(Localization.get("actions_systemui_desc"));
        tvSysDesc.setTextSize(13);
        tvSysDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        tvSysDesc.setLineSpacing(0, 1.2f);
        cardSystemUI.addView(tvSysDesc);

        LiquidTextButton btnSys = UiHelper.createGlassButton(context, Localization.get("actions_systemui_btn"));
        LinearLayout.LayoutParams btnLp2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp2.topMargin = UiHelper.dp(context, 14);
        btnSys.setLayoutParams(btnLp2);
        btnSys.setOnClickListener(v -> {
            UiHelper.confirmRestart(context, "restart_systemui_confirm_msg", () -> {
                SoftRebootExecutor.restartSystemUI(context);
                Toast.makeText(context, Localization.get("actions_systemui_toast"), Toast.LENGTH_SHORT).show();
            });
        });
        cardSystemUI.addView(btnSys);
        container.addView(cardSystemUI);

        UiHelper.addSectionHeader(context, container, Localization.get("actions_sec_music"));
        LinearLayout cardMusic = UiHelper.createCard(context);
        cardMusic.setPadding(UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16), UiHelper.dp(context, 16));

        TextView tvMusicDesc = new TextView(context);
        tvMusicDesc.setText(Localization.get("actions_music_desc"));
        tvMusicDesc.setTextSize(13);
        tvMusicDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        tvMusicDesc.setLineSpacing(0, 1.2f);
        cardMusic.addView(tvMusicDesc);

        LiquidTextButton btnMusic = UiHelper.createGlassButton(context, Localization.get("actions_music_btn"));
        LinearLayout.LayoutParams btnLp3 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btnLp3.topMargin = UiHelper.dp(context, 14);
        btnMusic.setLayoutParams(btnLp3);
        btnMusic.setOnClickListener(v -> {
            UiHelper.confirmRestart(context, "restart_music_confirm_msg", () -> {
                SoftRebootExecutor.restartProcess("com.vivo.musicwidgetmix", context);
                Toast.makeText(context, Localization.get("actions_music_toast"), Toast.LENGTH_SHORT).show();
            });
        });
        cardMusic.addView(btnMusic);
        container.addView(cardMusic);
    }
}
