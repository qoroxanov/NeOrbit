package com.neorbit.xposed.hooks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Synced lyrics in LRC format: "[mm:ss.xx] line". */
final class Lrc {
    private static final Pattern STAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]");

    /** Start time in ms to line text; empty if there are no timestamps. */
    static TreeMap<Long, String> parse(String lrc) {
        TreeMap<Long, String> lines = new TreeMap<>();
        if (lrc == null) return lines;
        for (String raw : lrc.split("\n")) {
            Matcher m = STAMP.matcher(raw);
            List<Long> times = new ArrayList<>();
            int end = 0;
            while (m.find() && m.start() == end) {
                String fraction = m.group(3) == null ? "" : m.group(3);
                times.add(Long.parseLong(m.group(1)) * 60_000 + Long.parseLong(m.group(2)) * 1000
                        + Long.parseLong((fraction + "000").substring(0, 3)));
                end = m.end();
            }
            for (Long time : times) lines.put(time, raw.substring(end).trim());
        }
        return lines;
    }

    /** The line sung at this position, or "" before the first line and in pauses. */
    static String lineAt(TreeMap<Long, String> lines, long positionMs) {
        Map.Entry<Long, String> entry = lines.floorEntry(positionMs);
        return entry == null ? "" : entry.getValue();
    }
}
