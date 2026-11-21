package com.nebula.client.core;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** The client's log, in the game's own log file. */
public final class Log {

    private static final Logger LOGGER = LogManager.getLogger(Brand.SHORT_NAME);

    private Log() {
    }

    public static void info(String message, Object... args) {
        LOGGER.info(message, args);
    }

    public static void warn(String message, Object... args) {
        LOGGER.warn(message, args);
    }

    public static void error(String message, Throwable error) {
        LOGGER.error(message, error);
    }
}
