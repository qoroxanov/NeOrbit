package com.neorbit.theme;

import static org.junit.Assert.*;

import org.junit.Test;

public class ThemeNamesTest {
    @Test
    public void idCannotLeaveItsQuotes() {
        assertEquals("1rm-rfsdcard", ThemeNames.safeId("1'; rm -rf /sdcard; '", "0"));
        assertEquals("abc_1-2", ThemeNames.safeId("abc_1-2", "0"));
        assertEquals("0", ThemeNames.safeId("';$()", "0"));
        assertEquals("0", ThemeNames.safeId(null, "0"));
    }

    @Test
    public void fontNameKeepsOnlyPlainCharacters() {
        assertEquals("My Font-1.ttf", ThemeNames.safeFileName("My Font-1.ttf"));
        assertEquals("a___id_.ttf", ThemeNames.safeFileName("a';$id`.ttf"));
    }

    @Test
    public void entriesStayInsideTheFolder() {
        assertTrue(ThemeNames.safeEntry("icons/a..b.png"));
        assertFalse(ThemeNames.safeEntry("../shared_prefs/x.xml"));
        assertFalse(ThemeNames.safeEntry("icons/../../x"));
        assertFalse(ThemeNames.safeEntry("/data/x"));
    }
}
