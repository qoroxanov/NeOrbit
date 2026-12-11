package com.neorbit.xposed.hooks;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.content.res.Resources;
import android.widget.TextView;

import com.neorbit.ConfigConstants;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;

/** Visual-only: replaces the "Maximum battery capacity" percentage in the iQOO battery health screen. */
public class BatteryHealthHook {

    private static volatile String value;
    private static long lastLoad;

    public static void hook() {
        com.neorbit.xposed.FileDiag.dump("Bat-install", "powersaving hook installed");
        XposedHelpers.findAndHookMethod(TextView.class, "setText", CharSequence.class, TextView.BufferType.class, new XC_MethodHook() {
            @Override
            protected void beforeHookedMethod(MethodHookParam param) {
                TextView tv = (TextView) param.thisObject;
                int id = tv.getId();
                if ((id >>> 24) != 0x7f) return;
                try {
                    if (!"battery_screen_result_txt".equals(tv.getResources().getResourceEntryName(id))) return;
                } catch (Resources.NotFoundException e) {
                    return;
                }
                String v = load();
                com.neorbit.xposed.FileDiag.log("Bat-set", "battery_screen_result_txt -> " + v);
                if (v != null) param.args[0] = v;
            }
        });
    }

    private static synchronized String load() {
        long now = System.currentTimeMillis();
        if (now - lastLoad < 3000) return value;
        lastLoad = now;
        value = null;
        try {
            Application app = AndroidAppHelper.currentApplication();
            if (app == null) return null;
            InputStream is = app.getContentResolver().openInputStream(ConfigConstants.URI_BANNER_TEXTS);
            if (is == null) return null;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(is, "UTF-8"))) {
                String line;
                while ((line = r.readLine()) != null) {
                    String[] p = line.trim().split("==", 2);
                    if (p.length == 2 && "health".equalsIgnoreCase(p[0].trim()) && !p[1].trim().isEmpty()) {
                        String v = p[1].trim();
                        value = v.matches("\\d+") ? v + "%" : v;
                    }
                }
            }
        } catch (Throwable ignored) {}
        return value;
    }
}
