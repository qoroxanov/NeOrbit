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

    /** Self-check: java -ea -cp (classes) com.neorbit.xposed.hooks.Lrc */
    public static void main(String[] args) {
        TreeMap<Long, String> l = parse("[ar:x]\r\n[00:01.50] one\r\n[00:10.5][01:00.05]chorus\r\n[00:20.00]\r\nplain");
        assert l.size() == 4 : l;
        assert lineAt(l, 0).isEmpty();
        assert lineAt(l, 1500).equals("one");
        assert lineAt(l, 10_499).equals("one");
        assert lineAt(l, 10_500).equals("chorus");
        assert lineAt(l, 25_000).isEmpty();
        assert lineAt(l, 60_050).equals("chorus");
        assert parse("no stamps").isEmpty() && parse(null).isEmpty();
        System.out.println("Lrc OK");
    }
}
