package com.neorbit.xposed.hooks;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import com.neorbit.ConfigConstants;
import com.neorbit.xposed.ConfigReader;
import com.neorbit.xposed.FileDiag;

import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * com.android.incallui: always logs every Activity and its view tree to FileDiag (the vivo class names are unknown),
 * and, when the switch is on, opens CallScreenActivity over the system call screen. The system screen is never
 * replaced, so if our activity fails the user still sees the native one.
 */
public final class CallScreenHook {

    private CallScreenHook() {}

    public static void hook(XC_LoadPackage.LoadPackageParam lpparam) {
        XposedHelpers.findAndHookMethod(Activity.class, "onResume", new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                final Activity a = (Activity) param.thisObject;
                if (a.getClass().getName().startsWith("com.neorbit")) return;
                Intent i = a.getIntent();
                FileDiag.log("CallProbe", "resume " + a.getClass().getName() + " intent=" + i
                        + " extras=" + (i != null ? i.getExtras() : null), 30);
                // Layout is not inflated-and-laid-out yet in onResume, so dump after a beat.
                a.getWindow().getDecorView().postDelayed(() -> {
                    StringBuilder sb = new StringBuilder();
                    dump(a.getWindow().getDecorView(), 0, sb);
                    FileDiag.log("CallProbeTree", a.getClass().getSimpleName() + "\n" + sb, 6);
                }, 800);
                try { open(a); } catch (Throwable t) { FileDiag.log("CallProbe", "open failed " + t, 10); }
            }
        });
    }

    private static void open(Activity a) {
        Bundle cfg = ConfigReader.getConfig(a);
        if (cfg == null || !cfg.getBoolean(ConfigConstants.KEY_COLOROS_CALLSCREEN, false)) return;
        Intent in = new Intent().setClassName("com.neorbit", "com.neorbit.ui.CallScreenActivity")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        Intent src = a.getIntent();
        Uri d = src != null ? src.getData() : null;
        if (d != null && "tel".equals(d.getScheme())) in.putExtra("number", d.getSchemeSpecificPart());
        a.startActivity(in);
    }

    private static void dump(View v, int depth, StringBuilder sb) {
        if (depth > 12 || sb.length() > 6000) return;
        String id = "";
        try { if (v.getId() != View.NO_ID) id = " " + v.getResources().getResourceEntryName(v.getId()); } catch (Throwable ignored) {}
        String text = v instanceof android.widget.TextView ? " \"" + ((android.widget.TextView) v).getText() + "\"" : "";
        sb.append("  ".repeat(depth)).append(v.getClass().getName()).append(id).append(text)
                .append(" vis=").append(v.getVisibility()).append('\n');
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int k = 0; k < g.getChildCount(); k++) dump(g.getChildAt(k), depth + 1, sb);
        }
    }
}
