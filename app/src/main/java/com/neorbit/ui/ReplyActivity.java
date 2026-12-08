package com.neorbit.ui;

import android.app.Activity;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Quick reply for a messenger message from the island, drawn as the island grown downwards.
 * The OriginOS island itself cannot take keyboard input.
 */
public class ReplyActivity extends Activity {

    private static final int ACCENT = 0xFF24A1DE;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent source = getIntent();
        PendingIntent reply = source.getParcelableExtra("reply");
        PendingIntent open = source.getParcelableExtra("open");
        RemoteInput input = source.getParcelableExtra("input");
        Icon avatar = source.getParcelableExtra("avatar");
        if (reply == null || input == null) {
            finish();
            return;
        }
        boolean russian = "ru".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());

        // Draw behind the status bar so the panel starts where the island is.
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
        }

        FrameLayout screen = new FrameLayout(this);
        screen.setBackgroundColor(0x33000000);
        screen.setOnClickListener(v -> finish());

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(rounded(Color.BLACK, 34));
        panel.setPadding(dp(16), dp(46), dp(16), dp(14)); // top space is where the island sits
        panel.setClickable(true); // taps inside must not close the window
        FrameLayout.LayoutParams panelParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP);
        panelParams.setMargins(dp(10), dp(8), dp(10), 0);
        screen.addView(panel, panelParams);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        if (open != null) {
            header.setContentDescription(russian ? "Открыть чат" : "Open chat");
            header.setOnClickListener(v -> {
                try {
                    open.send();
                } catch (PendingIntent.CanceledException ignored) {
                }
                finish();
            });
        }
        Drawable picture = avatar == null ? null : avatar.loadDrawable(this);
        if (picture != null) {
            ImageView image = new ImageView(this);
            image.setImageDrawable(picture);
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setOval(0, 0, view.getWidth(), view.getHeight());
                }
            });
            image.setClipToOutline(true);
            LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(dp(44), dp(44));
            imageParams.setMarginEnd(dp(12));
            header.addView(image, imageParams);
        }
        LinearLayout lines = new LinearLayout(this);
        lines.setOrientation(LinearLayout.VERTICAL);
        TextView sender = text(source.getCharSequenceExtra("sender"), 16, Color.WHITE);
        sender.setTypeface(sender.getTypeface(), android.graphics.Typeface.BOLD);
        sender.setSingleLine();
        sender.setEllipsize(TextUtils.TruncateAt.END);
        lines.addView(sender);
        TextView message = text(source.getCharSequenceExtra("text"), 15, 0xFFB8B8BD);
        message.setMaxLines(4);
        message.setEllipsize(TextUtils.TruncateAt.END);
        lines.addView(message);
        header.addView(lines, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        panel.addView(header);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        EditText field = new EditText(this);
        field.setHint(russian ? "Сообщение" : "Message");
        field.setTextColor(Color.WHITE);
        field.setHintTextColor(0xFF8E8E93);
        field.setTextSize(16);
        field.setMaxLines(4);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        field.setBackground(rounded(0xFF1C1C1E, 22));
        field.setPadding(dp(16), dp(10), dp(16), dp(10));
        row.addView(field, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        TextView send = text("↑", 22, Color.WHITE);
        send.setGravity(Gravity.CENTER);
        send.setBackground(rounded(ACCENT, 22));
        send.setContentDescription(russian ? "Отправить" : "Send");
        send.setOnClickListener(v -> {
            String typed = field.getText().toString().trim();
            if (typed.isEmpty()) return;
            Intent fill = new Intent();
            Bundle results = new Bundle();
            results.putCharSequence(input.getResultKey(), typed);
            RemoteInput.addResultsToIntent(new RemoteInput[]{input}, fill, results);
            try {
                reply.send(this, 0, fill);
                finish();
            } catch (PendingIntent.CanceledException e) {
                // Keep the window and the typed text.
                Toast.makeText(this, russian ? "Не отправлено, откройте чат" : "Not sent, open the chat",
                        Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout.LayoutParams sendParams = new LinearLayout.LayoutParams(dp(44), dp(44));
        sendParams.setMarginStart(dp(8));
        row.addView(send, sendParams);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(12);
        panel.addView(row, rowParams);

        setContentView(screen);

        // Grow out of the island.
        panel.setAlpha(0f);
        panel.post(() -> {
            panel.setPivotX(panel.getWidth() / 2f);
            panel.setPivotY(0f);
            panel.setScaleX(0.4f);
            panel.setScaleY(0.2f);
            panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(260)
                    .setInterpolator(new DecelerateInterpolator(1.6f)).start();
            field.requestFocus();
            InputMethodManager keyboard = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (keyboard != null) keyboard.showSoftInput(field, InputMethodManager.SHOW_IMPLICIT);
        });
    }

    private TextView text(CharSequence value, int sp, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(color);
        return view;
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radiusDp));
        return shape;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
}
