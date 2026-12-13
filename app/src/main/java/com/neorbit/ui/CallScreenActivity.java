package com.neorbit.ui;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.telecom.TelecomManager;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * ColorOS-style call screen, first version: contact photo background, name, number, glass buttons.
 * Answer and decline go through TelecomManager. Speaker, mute, keypad and record need the call object that only
 * incallui holds, so they stay placeholders until the probe log shows which classes to hook.
 */
public class CallScreenActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String number = getIntent().getStringExtra("number");
        String name = null;
        Uri photo = null;
        if (number != null) {
            if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.READ_CONTACTS}, 1);
            } else {
                try (Cursor c = getContentResolver().query(
                        Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)),
                        new String[]{ContactsContract.PhoneLookup.DISPLAY_NAME, ContactsContract.PhoneLookup.PHOTO_URI},
                        null, null, null)) {
                    if (c != null && c.moveToFirst()) {
                        name = c.getString(0);
                        String p = c.getString(1);
                        if (p != null) photo = Uri.parse(p);
                    }
                } catch (Throwable ignored) {}
            }
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF15171C);
        if (photo != null) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageURI(photo);
            root.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        }
        View shade = new View(this);
        shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x66000000, 0x00000000, 0xCC000000}));
        root.addView(shade, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = dp(24);
        col.setPadding(pad, dp(96), pad, dp(56));
        col.addView(text(name != null ? name : (number != null ? number : "Входящий вызов"), 34, Color.WHITE));
        if (name != null) col.addView(text(number, 16, 0xCCFFFFFF));
        View spacer = new View(this);
        col.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.HORIZONTAL);
        grid.setGravity(Gravity.CENTER);
        grid.addView(button("Динамик", 0x33FFFFFF, null));
        grid.addView(button("Без звука", 0x33FFFFFF, null));
        grid.addView(button("Клавиатура", 0x33FFFFFF, null));
        col.addView(grid);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, dp(32), 0, 0);
        row.addView(button("Сбросить", 0xFFE5453B, () -> telecom(false)));
        row.addView(button("Ответить", 0xFF34C759, () -> telecom(true)));
        col.addView(row);
        root.addView(col, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    private void telecom(boolean answer) {
        try {
            TelecomManager tm = getSystemService(TelecomManager.class);
            if (answer) tm.acceptRingingCall(); else tm.endCall();
        } catch (Throwable t) {
            Toast.makeText(this, "Нет доступа к звонку: " + t.getMessage(), Toast.LENGTH_SHORT).show();
        }
        if (!answer) finish();
    }

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private View button(String label, int color, Runnable action) {
        TextView t = text(label, 13, Color.WHITE);
        t.setBackground(circle(color));
        int s = dp(72);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
        lp.setMargins(dp(12), dp(8), dp(12), dp(8));
        t.setLayoutParams(lp);
        t.setOnClickListener(v -> {
            if (action != null) action.run();
            else Toast.makeText(this, "Пока недоступно: ждём пробный лог incallui", Toast.LENGTH_SHORT).show();
        });
        return t;
    }

    private GradientDrawable circle(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
