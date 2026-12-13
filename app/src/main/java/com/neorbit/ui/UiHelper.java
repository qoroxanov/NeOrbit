package com.neorbit.ui;

import com.neorbit.ui.glass.GlassSlider;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.neorbit.R;
import com.neorbit.ui.glass.LiquidSwitch;
import com.neorbit.ui.glass.LiquidTextButton;

public class UiHelper {

    private static int themed(Context context, int attr) {
        android.util.TypedValue value = new android.util.TypedValue();
        context.getTheme().resolveAttribute(attr, value, true);
        return value.data;
    }

    /** The interface color chosen in Settings. */
    public static int accent(Context context) {
        return themed(context, androidx.appcompat.R.attr.colorPrimary);
    }

    public static int onAccent(Context context) {
        return themed(context, com.google.android.material.R.attr.colorOnPrimary);
    }

    public static int panel(Context context) {
        return themed(context, R.attr.neoPanel);
    }

    /** Material "emphasized decelerate": quick start, long soft landing. */
    public static final android.view.animation.Interpolator EASE =
            new android.view.animation.PathInterpolator(0.05f, 0.7f, 0.1f, 1f);

    /** The view sinks a little while it is held. */
    public static void pressable(View view) {
        android.animation.StateListAnimator states = new android.animation.StateListAnimator();
        for (boolean pressed : new boolean[]{true, false}) {
            float to = pressed ? 0.96f : 1f;
            android.animation.ObjectAnimator a = android.animation.ObjectAnimator.ofPropertyValuesHolder(view,
                    android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, to),
                    android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, to));
            a.setDuration(pressed ? 90 : 220);
            states.addState(pressed ? new int[]{android.R.attr.state_pressed} : new int[0], a);
        }
        view.setStateListAnimator(states);
    }

    public static int dp(Context context, float value) {
        float density = context.getResources().getDisplayMetrics().density;
        return (int) (value * density + 0.5f);
    }

    /** Shows a system AlertDialog restyled to the app: a rounded dark surface, readable text and brand-coloured buttons. */
    public static android.app.AlertDialog showStyled(android.app.AlertDialog.Builder builder) {
        android.app.AlertDialog d = builder.create();
        d.show();
        styleDialog(d);
        return d;
    }

    public static void styleDialog(android.app.AlertDialog d) {
        try {
            Context c = d.getContext();
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setColor(c.getResources().getColor(R.color.bg_surface_card, null));
            bg.setCornerRadius(dp(c, 28));
            d.getWindow().setBackgroundDrawable(bg);
            int primary = c.getResources().getColor(R.color.text_primary, null);
            int accent = com.neorbit.ui.UiHelper.accent(c);
            TextView msg = d.findViewById(android.R.id.message);
            if (msg != null) msg.setTextColor(c.getResources().getColor(R.color.text_secondary, null));
            int titleId = c.getResources().getIdentifier("alertTitle", "id", "android");
            TextView title = titleId != 0 ? (TextView) d.findViewById(titleId) : null;
            if (title != null) title.setTextColor(primary);
            for (int which : new int[]{android.app.AlertDialog.BUTTON_POSITIVE, android.app.AlertDialog.BUTTON_NEGATIVE, android.app.AlertDialog.BUTTON_NEUTRAL}) {
                android.widget.Button b = d.getButton(which);
                if (b != null) b.setTextColor(accent);
            }
        } catch (Throwable ignored) { }
    }

    public static int orb() { return R.drawable.bg_glass_orb; }

    public static int hero() { return R.drawable.bg_orbit_hero; }

    public static int inset() { return R.drawable.bg_card_inset; }

    public static LinearLayout createCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(context, 14));
        card.setElevation(dp(context, 2));
        card.setLayoutParams(lp);
        return card;
    }

    public static LinearLayout createInsetCard(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card_inset);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        card.setLayoutParams(lp);
        return card;
    }

    public static void addSectionHeader(Context context, LinearLayout parent, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextSize(13);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(com.neorbit.ui.UiHelper.accent(context));
        tv.setLetterSpacing(0.08f);
        tv.setPadding(dp(context, 4), dp(context, 12), 0, dp(context, 8));
        parent.addView(tv);
    }

    /** Glass confirmation before an action that restarts something; runs it at once without an Activity. */
    public static void confirmRestart(Context context, String messageKey, Runnable action) {
        if (!(context instanceof android.app.Activity)) { action.run(); return; }
        new com.neorbit.ui.glass.GlassDialog(context)
                .setTitle(Localization.get("restart_confirm_title"))
                .setMessage(Localization.get(messageKey))
                .setPositiveButton(Localization.get("restart_confirm_btn"), (d, w) -> action.run())
                .setNegativeButton(Localization.get("btn_cancel"), null)
                .show();
    }

    public static void addDivider(Context context, LinearLayout parent) {
        View divider = new View(context);
        divider.setBackgroundColor(context.getResources().getColor(R.color.divider_color, null));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 1));
        lp.setMargins(dp(context, 16), 0, dp(context, 16), 0);
        parent.addView(divider, lp);
    }

    public static LiquidSwitch createSwitchRow(Context context, LinearLayout card, String title, String subTitle,
                                         boolean initialChecked, CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 16), dp(context, 13), dp(context, 16), dp(context, 13));

        LinearLayout textLayout = new LinearLayout(context);
        textLayout.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        textLayout.addView(tvTitle);

        if (subTitle != null && !subTitle.isEmpty()) {
            TextView tvSub = new TextView(context);
            tvSub.setText(subTitle);
            tvSub.setTextSize(12);
            tvSub.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvSub.setPadding(0, dp(context, 2), 0, 0);
            textLayout.addView(tvSub);
        }

        row.addView(textLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LiquidSwitch sw = new LiquidSwitch(context);
        sw.setChecked(initialChecked);
        sw.setContentDescription(title);
        if (listener != null) {
            sw.setOnCheckedChangeListener(isChecked -> listener.onCheckedChanged(null, isChecked));
        }
        row.addView(sw);

        card.addView(row);
        return sw;
    }

    /**
     * Material module card: rounded MaterialCardView with icon, title, description and either a
     * MaterialSwitch (modules list) or a chevron (navigation). Single source of truth for the
     * repeated module rows that used to be hand-duplicated in XML.
     */
    public static com.google.android.material.card.MaterialCardView createModuleCard(
            Context context, int iconRes, String title, String desc,
            boolean showSwitch, boolean switchChecked, boolean switchEnabled, boolean beta,
            View.OnClickListener onRowClick, CompoundButton.OnCheckedChangeListener onSwitchChange) {

        com.google.android.material.card.MaterialCardView card =
                new com.google.android.material.card.MaterialCardView(context);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, 0, 0, dp(context, 10));
        card.setLayoutParams(clp);
        card.setRadius(dp(context, 18));
        card.setCardElevation(dp(context, 2));
        card.setStrokeWidth(dp(context, 1));
        card.setStrokeColor(context.getColor(R.color.card_stroke));
        card.setCardBackgroundColor(context.getColor(R.color.surface_card));
        card.setClipToOutline(true);
        if (onRowClick != null) {
            card.setClickable(true);
            card.setFocusable(true);
            card.setRippleColor(context.getResources().getColorStateList(R.color.accent_mint_ripple, null));
            card.setOnClickListener(onRowClick);
            pressable(card);
        }

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 16), dp(context, 15), dp(context, 16), dp(context, 15));
        row.setBackgroundResource(R.drawable.bg_glass_module);

        android.widget.FrameLayout iconFrame = new android.widget.FrameLayout(context);
        iconFrame.setBackgroundResource(orb());
        android.widget.ImageView iv = new android.widget.ImageView(context);
        iv.setImageResource(iconRes);
        iv.setColorFilter(com.neorbit.ui.UiHelper.accent(context));
        android.widget.FrameLayout.LayoutParams iconParams = new android.widget.FrameLayout.LayoutParams(
                dp(context, 25), dp(context, 25), Gravity.CENTER);
        iconFrame.addView(iv, iconParams);
        row.addView(iconFrame, new LinearLayout.LayoutParams(dp(context, 54), dp(context, 54)));

        LinearLayout textLayout = new LinearLayout(context);
        textLayout.setOrientation(LinearLayout.VERTICAL);
        textLayout.setPadding(dp(context, 14), 0, dp(context, 8), 0);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        textLayout.addView(tvTitle);

        if (desc != null && !desc.isEmpty()) {
            TextView tvDesc = new TextView(context);
            tvDesc.setText(desc);
            tvDesc.setTextSize(12);
            tvDesc.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvDesc.setPadding(0, dp(context, 2), 0, 0);
            tvDesc.setMaxLines(2);
            tvDesc.setEllipsize(android.text.TextUtils.TruncateAt.END);
            textLayout.addView(tvDesc);
        }

        row.addView(textLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (showSwitch) {
            LiquidSwitch sw = new LiquidSwitch(context);
            sw.setChecked(switchChecked);
            sw.setEnabled(switchEnabled);
            sw.setAlpha(switchEnabled ? 1f : 0.48f);
            sw.setContentDescription(title);
            sw.setOnCheckedChangeListener(isChecked -> {
                if (onSwitchChange != null) {
                    onSwitchChange.onCheckedChanged(null, isChecked);
                }
            });
            row.addView(sw);
        } else {
            TextView chevron = new TextView(context);
            chevron.setText("›");
            chevron.setTextSize(22);
            chevron.setTypeface(Typeface.DEFAULT_BOLD);
            chevron.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            row.addView(chevron);
        }

        card.addView(row);
        if (beta) {
            // corner tag: next to the title it squeezed long names (NeCustomization) onto two lines
            TextView tag = new TextView(context);
            tag.setText("BETA");
            tag.setTextSize(9);
            tag.setTypeface(Typeface.DEFAULT_BOLD);
            int amber = context.getResources().getColor(R.color.accent_amber, null);
            tag.setTextColor(amber);
            tag.setPadding(dp(context, 6), dp(context, 1), dp(context, 6), dp(context, 1));
            android.graphics.drawable.GradientDrawable tagBg = new android.graphics.drawable.GradientDrawable();
            tagBg.setCornerRadius(dp(context, 8));
            tagBg.setStroke(dp(context, 1), amber);
            tag.setBackground(tagBg);
            android.widget.FrameLayout.LayoutParams tagLp = new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
            tagLp.setMargins(0, dp(context, 10), dp(context, 14), 0);
            card.addView(tag, tagLp);
        }
        return card;
    }

    public static LiquidTextButton createGlassButton(Context context, String label) {
        LiquidTextButton button = new LiquidTextButton(context);
        button.setText(label);
        return button;
    }

    public static LiquidTextButton createPrimaryButton(Context context, String label) {
        LiquidTextButton button = createGlassButton(context, label);
        button.setTint(com.neorbit.ui.UiHelper.accent(context));
        button.setTextColor(com.neorbit.ui.UiHelper.onAccent(context));
        return button;
    }

    private static void bindStateTag(TextView tv, boolean on) {
        tv.setText(Localization.get(on ? "state_on" : "state_off"));
        tv.setTextColor((on ? accent(tv.getContext()) : tv.getContext().getColor(R.color.text_muted)));
    }

    public static LinearLayout createCategoryRow(Context context, LinearLayout parentCard, String iconEmoji,
                                                  String title, String subTitle, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
        row.setBackgroundResource(R.drawable.bg_drawer_item);
        row.setClickable(true);
        row.setFocusable(true);

        if (iconEmoji != null && !iconEmoji.isEmpty()) {
            TextView tvEmoji = new TextView(context);
            tvEmoji.setText(iconEmoji);
            tvEmoji.setTextSize(20);
            tvEmoji.setGravity(Gravity.CENTER);
            row.addView(tvEmoji, new LinearLayout.LayoutParams(dp(context, 34), dp(context, 34)));
        }

        LinearLayout textLayout = new LinearLayout(context);
        textLayout.setOrientation(LinearLayout.VERTICAL);
        textLayout.setPadding(dp(context, 10), 0, 0, 0);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        textLayout.addView(tvTitle);

        if (subTitle != null && !subTitle.isEmpty()) {
            TextView tvSub = new TextView(context);
            tvSub.setText(subTitle);
            tvSub.setTextSize(12);
            tvSub.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvSub.setPadding(0, dp(context, 2), 0, 0);
            textLayout.addView(tvSub);
        }

        row.addView(textLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvArrow = new TextView(context);
        tvArrow.setText("›");
        tvArrow.setTextSize(22);
        tvArrow.setTypeface(Typeface.DEFAULT_BOLD);
        tvArrow.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        row.addView(tvArrow);

        if (onClick != null) {
            row.setOnClickListener(onClick);
        }

        parentCard.addView(row);
        return row;
    }

    public static LinearLayout createCategoryRow(Context context, LinearLayout parentCard, int iconRes,
                                                  String title, String subTitle, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
        row.setBackgroundResource(R.drawable.bg_drawer_item);
        row.setClickable(true);
        row.setFocusable(true);

        if (iconRes != 0) {
            android.widget.ImageView iv = new android.widget.ImageView(context);
            iv.setImageResource(iconRes);
            iv.setColorFilter(context.getResources().getColor(R.color.text_primary, null));
            iv.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(context, 22), dp(context, 22));
            LinearLayout iconWrap = new LinearLayout(context);
            iconWrap.setGravity(Gravity.CENTER);
            iconWrap.setBackgroundResource(orb());
            iconWrap.addView(iv, ilp);
            row.addView(iconWrap, new LinearLayout.LayoutParams(dp(context, 40), dp(context, 40)));
        }

        LinearLayout textLayout = new LinearLayout(context);
        textLayout.setOrientation(LinearLayout.VERTICAL);
        textLayout.setPadding(dp(context, 10), 0, 0, 0);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        textLayout.addView(tvTitle);

        if (subTitle != null && !subTitle.isEmpty()) {
            TextView tvSub = new TextView(context);
            tvSub.setText(subTitle);
            tvSub.setTextSize(12);
            tvSub.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvSub.setPadding(0, dp(context, 2), 0, 0);
            textLayout.addView(tvSub);
        }

        row.addView(textLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvArrow = new TextView(context);
        tvArrow.setText("›");
        tvArrow.setTextSize(22);
        tvArrow.setTypeface(Typeface.DEFAULT_BOLD);
        tvArrow.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
        row.addView(tvArrow);

        if (onClick != null) {
            row.setOnClickListener(onClick);
        }

        parentCard.addView(row);
        return row;
    }

    public static LinearLayout createSelectableRow(Context context, LinearLayout parentCard, String title,
                                                    String subTitle, boolean isSelected, View.OnClickListener onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 14));
        row.setBackgroundResource(R.drawable.bg_drawer_item);
        row.setClickable(true);
        row.setFocusable(true);

        LinearLayout textLayout = new LinearLayout(context);
        textLayout.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(isSelected ? com.neorbit.ui.UiHelper.accent(context)
                                        : context.getResources().getColor(R.color.text_primary, null));
        textLayout.addView(tvTitle);

        if (subTitle != null && !subTitle.isEmpty()) {
            TextView tvSub = new TextView(context);
            tvSub.setText(subTitle);
            tvSub.setTextSize(12);
            tvSub.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvSub.setPadding(0, dp(context, 2), 0, 0);
            textLayout.addView(tvSub);
        }

        row.addView(textLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (isSelected) {
            TextView tvCheck = new TextView(context);
            tvCheck.setText("✓");
            tvCheck.setTextSize(18);
            tvCheck.setTypeface(Typeface.DEFAULT_BOLD);
            tvCheck.setTextColor(com.neorbit.ui.UiHelper.accent(context));
            row.addView(tvCheck);
        }

        if (onClick != null) {
            row.setOnClickListener(onClick);
        }

        parentCard.addView(row);
        return row;
    }

    public static View createBackButton(Context context, String label, Runnable onClick) {
        LiquidTextButton button = createGlassButton(context, "‹  " + label);
        button.setTextColor(com.neorbit.ui.UiHelper.accent(context));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(context, 8);
        button.setLayoutParams(lp);
        if (onClick != null) {
            button.setOnClickListener(v -> onClick.run());
        }
        return button;
    }

    public interface OnSliderChangeListener {
        void onProgressChanged(int value);
    }

    public static void createSliderRow(Context context, LinearLayout card, String title, String subTitle,
                                        int value, int min, int max, String unit, OnSliderChangeListener listener) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(context, 16), dp(context, 12), dp(context, 16), dp(context, 12));

        LinearLayout topLayout = new LinearLayout(context);
        topLayout.setOrientation(LinearLayout.HORIZONTAL);
        topLayout.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout textLayout = new LinearLayout(context);
        textLayout.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(context);
        tvTitle.setText(title);
        tvTitle.setTextSize(15);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setTextColor(context.getResources().getColor(R.color.text_primary, null));
        textLayout.addView(tvTitle);

        if (subTitle != null && !subTitle.isEmpty()) {
            TextView tvSub = new TextView(context);
            tvSub.setText(subTitle);
            tvSub.setTextSize(12);
            tvSub.setTextColor(context.getResources().getColor(R.color.text_secondary, null));
            tvSub.setPadding(0, dp(context, 2), 0, 0);
            textLayout.addView(tvSub);
        }

        topLayout.addView(textLayout, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvVal = new TextView(context);
        tvVal.setText(value + unit);
        tvVal.setTextSize(14);
        tvVal.setTypeface(Typeface.DEFAULT_BOLD);
        tvVal.setTextColor(com.neorbit.ui.UiHelper.accent(context));
        topLayout.addView(tvVal);

        row.addView(topLayout);

        GlassSlider slider = new GlassSlider(context);
        slider.setRange(min, max);
        slider.setProgress(value);
        slider.setContentDescription(title);
        slider.setOnSlide(actual -> {
            tvVal.setText(actual + unit);
            if (listener != null) listener.onProgressChanged(actual);
        });

        row.addView(slider);
        card.addView(row);
    }
}
