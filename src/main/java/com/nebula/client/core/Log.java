package com.nebula.client.core;

/**
 * The client's log, in the game's own log file through Stein Loader's logger.
 *
 * <p>The Loader prints {@code [nebula] message}, so every line is attributed
 * to the mod and appears in the game's log next to the Loader's own lines. A
 * message that carries values writes them into the text before it is handed over:
 * the Loader's logger takes one finished string, not a format pattern. No
 * log4j class is touched here — a library version is not a stable API of the
 * game client.</p>
 */
public final class Log {

    private static final dev.xavier.stein.loader.api.Log LOG =
            dev.xavier.stein.loader.api.Log.of(Brand.MOD_ID);

    private Log() {
    }

    public static void info(String message, Object... args) {
        String text = format(message, args);
        try {
            LOG.info(text);
        } catch (LinkageError noLoader) {
            // Headless checks run on a plain JVM without Stein Loader's Host.
            System.out.println("[nebula] " + text);
        }
    }

    public static void warn(String message, Object... args) {
        String text = format(message, args);
        try {
            LOG.warn(text);
        } catch (LinkageError noLoader) {
            System.out.println("[nebula] WARN " + text);
        }
    }

    public static void error(String message, Throwable error) {
        try {
            LOG.error(message, error);
        } catch (LinkageError noLoader) {
            System.out.println("[nebula] ERROR " + message + ": " + error);
            error.printStackTrace(System.out);
        }
    }

    /** Replaces each {@code {}} with the next argument, as the old logger did. */
    private static String format(String pattern, Object... args) {
        if (pattern == null || args == null || args.length == 0) {
            return String.valueOf(pattern);
        }
        StringBuilder out = new StringBuilder(pattern.length() + 32);
        int next = 0;
        int index = 0;
        while (index < pattern.length()) {
            int hole = pattern.indexOf("{}", index);
            if (hole < 0 || next >= args.length) {
                out.append(pattern, index, pattern.length());
                break;
            }
            out.append(pattern, index, hole).append(String.valueOf(args[next++]));
            index = hole + 2;
        }
        return out.toString();
    }
}
