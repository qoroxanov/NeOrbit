package com.neorbit;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;

public class ShellUtils {

    public interface Callback {
        void onComplete(boolean success, String output);
    }

    /** A root shell whose error stream is discarded: an unread pipe fills up and freezes the process. */
    private static Process startRootShell(String command) throws java.io.IOException {
        Process process = new ProcessBuilder("su").redirectError(new java.io.File("/dev/null")).start();
        DataOutputStream os = new DataOutputStream(process.getOutputStream());
        os.writeBytes(command + "\nexit\n");
        os.close();
        return process;
    }

    private static String readOutput(Process process) throws java.io.IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) sb.append(line).append("\n");
        }
        return sb.toString().trim();
    }

    /** Blocks until the command ends: keep it off the UI thread. */
    public static boolean runRootCommand(String command) {
        try {
            Process process = startRootShell(command);
            readOutput(process);
            return process.waitFor() == 0;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void runRootCommandAsync(final String command, final Callback callback) {
        new Thread(() -> {
            try {
                Process process = startRootShell(command);
                String output = readOutput(process);
                int code = process.waitFor();
                if (callback != null) callback.onComplete(code == 0, output);
            } catch (Throwable t) {
                if (callback != null) callback.onComplete(false, t.getMessage());
            }
        }).start();
    }

    public static String getSetting(String namespace, String key) {
        try {
            Process process = Runtime.getRuntime().exec(new String[]{"settings", "get", namespace, key});
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String res = reader.readLine();
            process.waitFor();
            return res != null ? res.trim() : "";
        } catch (Throwable t) {
            return "";
        }
    }
}
