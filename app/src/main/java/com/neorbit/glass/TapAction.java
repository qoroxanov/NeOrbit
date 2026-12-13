package com.neorbit.glass;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/**
 * What a glass widget opens on a tap, picked per widget kind in the Beta features screen: "default" keeps the widget's
 * own action, "neorbit" opens NeOrbit, "app:<package>" opens any installed app.
 */
public final class TapAction {

    public static final String PREFIX = "oos7_tap_";

    private TapAction() {}

    /** The chosen launch intent, or null to keep the widget's own default (also when the chosen app is gone). */
    public static Intent custom(Context ctx, SharedPreferences cfg, String widget) {
        String v = cfg.getString(PREFIX + widget, "default");
        if ("neorbit".equals(v)) return launch(ctx, ctx.getPackageName());
        if (v.startsWith("app:")) return launch(ctx, v.substring(4));
        return null;
    }

    private static Intent launch(Context ctx, String pkg) {
        Intent i = ctx.getPackageManager().getLaunchIntentForPackage(pkg);
        if (i != null) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return i;
    }
}
