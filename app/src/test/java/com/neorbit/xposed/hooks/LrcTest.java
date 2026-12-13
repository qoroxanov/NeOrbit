package com.neorbit.xposed.hooks;

import static org.junit.Assert.*;

import java.util.TreeMap;
import org.junit.Test;

public class LrcTest {
    @Test
    public void parsesStampsAndPicksTheSungLine() {
        TreeMap<Long, String> l = Lrc.parse("[ar:x]\r\n[00:01.50] one\r\n[00:10.5][01:00.05]chorus\r\n[00:20.00]\r\nplain");
        assertEquals(4, l.size());
        assertEquals("", Lrc.lineAt(l, 0));
        assertEquals("one", Lrc.lineAt(l, 10_499));
        assertEquals("chorus", Lrc.lineAt(l, 10_500));
        assertEquals("", Lrc.lineAt(l, 25_000));
        assertTrue(Lrc.parse(null).isEmpty());
    }
}
