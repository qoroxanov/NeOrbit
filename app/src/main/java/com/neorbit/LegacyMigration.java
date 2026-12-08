package com.neorbit;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/** Imports data from an installed NeOrigin before the old app is removed. */
final class LegacyMigration {
    private static final String OLD_AUTHORITY = "com.nefanizzz.neorigin.provider";
    private static final String DONE_KEY = "neorigin_migration_done";

    private LegacyMigration() {}

    static boolean migrate(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(ConfigConstants.PREFS_NAME, Context.MODE_PRIVATE);
        if (prefs.getBoolean(DONE_KEY, false)) return false;

        Bundle old;
        try {
            old = context.getContentResolver().call(
                    Uri.parse("content://" + OLD_AUTHORITY + "/settings"), "get", null, null);
        } catch (Throwable ignored) {
            return false;
        }
        if (old == null) return false;

        SharedPreferences.Editor editor = prefs.edit();
        for (String key : old.keySet()) {
            if (key.startsWith("core_") || "last_screen".equals(key) || DONE_KEY.equals(key)
                    || ConfigConstants.KEY_SYSTEM_FONT_PATH.equals(key)
                    || ConfigConstants.KEY_SYSTEM_FONT_HISTORY.equals(key) || prefs.contains(key)) continue;
            Object value = old.get(key);
            if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
            else if (value instanceof Integer) editor.putInt(key, (Integer) value);
            else if (value instanceof Long) editor.putLong(key, (Long) value);
            else if (value instanceof Float) editor.putFloat(key, (Float) value);
            else if (value instanceof String) editor.putString(key, (String) value);
            else if (value instanceof ArrayList) {
                Set<String> values = new HashSet<>();
                for (Object item : (ArrayList<?>) value) if (item instanceof String) values.add((String) item);
                editor.putStringSet(key, values);
            }
        }

        copyFile(context, "banner", new File(context.getFilesDir(), ConfigConstants.FILE_BANNER));
        copyFile(context, "texts", new File(context.getFilesDir(), ConfigConstants.FILE_BANNER_TEXTS));
        copyFile(context, "island_bg", new File(context.getFilesDir(), ConfigConstants.FILE_ISLAND_BG));
        copyFile(context, "app_bg", new File(context.getFilesDir(), ConfigConstants.FILE_APP_BG));

        if (!prefs.contains(ConfigConstants.KEY_SYSTEM_FONT_PATH)) {
            File font = new File(new File(context.getFilesDir(), "fonts"), "migrated_font.ttf");
            if (copyFile(context, "font", font)) {
                editor.putString(ConfigConstants.KEY_SYSTEM_FONT_PATH, font.getAbsolutePath());
                try {
                    JSONObject item = new JSONObject();
                    item.put("name", old.getString(ConfigConstants.KEY_SYSTEM_FONT_NAME, "Imported font"));
                    item.put("path", font.getAbsolutePath());
                    item.put("timestamp", System.currentTimeMillis());
                    editor.putString(ConfigConstants.KEY_SYSTEM_FONT_HISTORY,
                            new JSONArray().put(item).toString());
                } catch (Throwable ignored) {}
            } else {
                editor.putBoolean(ConfigConstants.KEY_SYSTEM_FONT_ENABLED, false);
            }
        }

        editor.putBoolean(DONE_KEY, true);
        return editor.commit();
    }

    private static boolean copyFile(Context context, String segment, File dst) {
        if (dst.exists()) return true;
        File dir = dst.getParentFile();
        if (dir == null || (!dir.exists() && !dir.mkdirs())) return false;
        File tmp = new File(dir, dst.getName() + ".migration_tmp");
        try (InputStream in = context.getContentResolver().openInputStream(
                Uri.parse("content://" + OLD_AUTHORITY + "/" + segment));
             FileOutputStream out = new FileOutputStream(tmp)) {
            if (in == null) return false;
            byte[] buf = new byte[8192];
            int count;
            while ((count = in.read(buf)) != -1) out.write(buf, 0, count);
            out.getFD().sync();
            if (tmp.length() == 0) return false;
            return tmp.renameTo(dst);
        } catch (Throwable ignored) {
            return false;
        } finally {
            if (tmp.exists()) tmp.delete();
        }
    }
}
