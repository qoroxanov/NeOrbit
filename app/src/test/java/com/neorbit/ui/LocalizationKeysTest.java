package com.neorbit.ui;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.Test;

/** A key put twice silently replaces the first text. */
public class LocalizationKeysTest {
    private static final Pattern PUT = Pattern.compile("\\b(\\w+)\\.put\\(\"([A-Za-z0-9_]+)\"");

    @Test
    public void noKeyIsDefinedTwice() throws Exception {
        File[] files = new File("src/main/java/com/neorbit/ui").listFiles((d, n) -> n.startsWith("Localization"));
        assertTrue(files != null && files.length > 0);
        List<String> twice = new ArrayList<>();
        for (File file : files) {
            Set<String> seen = new HashSet<>();
            Matcher m = PUT.matcher(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
            while (m.find()) {
                if (!seen.add(m.group(1) + "." + m.group(2))) twice.add(file.getName() + " " + m.group(1) + "." + m.group(2));
            }
        }
        assertEquals(new ArrayList<String>(), twice);
    }
}
