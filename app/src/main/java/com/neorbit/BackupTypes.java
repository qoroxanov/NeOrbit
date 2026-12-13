package com.neorbit;

/** A settings file is hand-editable; a value of the wrong type would crash the app on every later start. */
final class BackupTypes {
    private BackupTypes() {}

    /** @param known the current or default value, null for an unknown key; @param tag b, i, l, f, ss or s */
    static boolean matches(Object known, String tag) {
        if (known == null) return true;
        if (known instanceof Boolean) return "b".equals(tag);
        if (known instanceof Integer) return "i".equals(tag);
        if (known instanceof Long) return "l".equals(tag);
        if (known instanceof Float) return "f".equals(tag);
        if (known instanceof java.util.Set) return "ss".equals(tag);
        return "s".equals(tag);
    }
}
