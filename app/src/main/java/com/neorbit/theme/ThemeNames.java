package com.neorbit.theme;

/** Names taken from a theme file. They end up in root shell scripts and file paths, so nothing is trusted. */
final class ThemeNames {
    private ThemeNames() {}

    /** Theme id: goes between quotes in a root script. Falls back when nothing usable is left. */
    static String safeId(String id, String fallback) {
        String clean = id == null ? "" : id.replaceAll("[^A-Za-z0-9_-]", "");
        return clean.isEmpty() ? fallback : clean;
    }

    /** Font file name: no quotes, slashes or shell characters. */
    static String safeFileName(String name) {
        return name.replaceAll("[^A-Za-z0-9._ -]", "_");
    }

    /** A zip entry that stays inside the folder it is unpacked into. */
    static boolean safeEntry(String name) {
        if (name.startsWith("/")) return false;
        for (String part : name.split("/")) {
            if (part.equals("..")) return false;
        }
        return true;
    }
}
