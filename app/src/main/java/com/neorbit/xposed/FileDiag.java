package com.neorbit.xposed;

import android.app.Application;
import android.content.Context;

import java.io.File;
import java.io.FileWriter;
import java.util.concurrent.ConcurrentHashMap;

/**
 * File logger for processes where OriginOS silences logd/logcat (e.g. SystemUI).
 * Writes rate-limited lines to neorigin_probe.log in the process files dir.
 */
public final class FileDiag {

    private FileDiag() {}

    /** Opt-in "Записывать лог" setting; dump() writes nothing while it is off. */
    public static volatile boolean sDebug = false;

    private static final ConcurrentHashMap<String, Integer> sCounts = new ConcurrentHashMap<>();
    private static volatile File sFile;

    private static File resolve() {
        File f = sFile;
        if (f != null) return f;
        try {
            Application app = android.app.AndroidAppHelper.currentApplication();
            Context ctx = (app != null) ? app.getApplicationContext() : null;
            if (ctx != null) {
                File dir = ctx.getFilesDir();
                if (dir == null) dir = ctx.getExternalFilesDir(null);
                if (dir != null) {
                    dir.mkdirs();
                    sFile = new File(dir, "neorigin_probe.log");
                }
            }
        } catch (Throwable ignored) {}
        return sFile;
    }

    /** Append a line, capped at ~`cap` writes per tag (first ones + every 50th). */
    public static void log(String tag, String msg, int cap) {
        try {
            int n = sCounts.merge(tag, 1, Integer::sum);
            if (n > cap && n % 50 != 0) return;
            File f = resolve();
            if (f == null) return;
            try (FileWriter w = new FileWriter(f, true)) {
                w.write(android.os.SystemClock.uptimeMillis() + " #" + n + " " + tag + " " + msg + "\n");
            }
        } catch (Throwable ignored) {}
    }

    /** Uncapped line, only while the user has switched the log on; also goes to the LSPosed log. Stops at 3 MB. */
    public static void dump(String tag, String msg) {
        if (!sDebug) return;
        try {
            de.robv.android.xposed.XposedBridge.log("NeOrbit-debug " + tag + " " + msg);
            File f = resolve();
            if (f == null || f.length() > 3_000_000L) return;
            try (FileWriter w = new FileWriter(f, true)) {
                w.write(System.currentTimeMillis() + " " + tag + " " + msg + "\n");
            }
        } catch (Throwable ignored) {}
    }

    public static void log(String tag, String msg) {
        log(tag, msg, 8);
    }
}
