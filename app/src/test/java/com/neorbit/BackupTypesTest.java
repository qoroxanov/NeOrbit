package com.neorbit;

import static org.junit.Assert.*;

import org.junit.Test;

public class BackupTypesTest {
    @Test
    public void wrongTypeIsRefused() {
        assertFalse(BackupTypes.matches(true, "s"));
        assertFalse(BackupTypes.matches(5, "b"));
        assertFalse(BackupTypes.matches("x", "i"));
        assertTrue(BackupTypes.matches(true, "b"));
        assertTrue(BackupTypes.matches(new java.util.HashSet<String>(), "ss"));
        assertTrue(BackupTypes.matches(null, "i"));
    }
}
