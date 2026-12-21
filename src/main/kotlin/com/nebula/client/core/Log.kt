package com.nebula.client.core

/**
 * The client's log, in the game's own log file through Stein Loader's logger.
 *
 * The Loader prints `[nebula] message`, so every line is attributed to the
 * mod and appears in the game's log next to the Loader's own lines. A message
 * that carries values writes them into the text before it is handed over: the
 * Loader's logger takes one finished string, not a format pattern. No log4j
 * class is touched here — a library version is not a stable API of the game
 * client.
 */
object Log {

    private val LOG = dev.xavier.stein.loader.api.Log.of(Brand.MOD_ID)

    @JvmStatic
    fun info(message: String, vararg args: Any?) {
        val text = format(message, args)
        try {
            LOG.info(text)
        } catch (noLoader: LinkageError) {
            // Headless checks run on a plain JVM without Stein Loader's Host.
            System.out.println("[nebula] " + text)
        }
    }

    @JvmStatic
    fun warn(message: String, vararg args: Any?) {
        val text = format(message, args)
        try {
            LOG.warn(text)
        } catch (noLoader: LinkageError) {
            System.out.println("[nebula] WARN " + text)
        }
    }

    @JvmStatic
    fun error(message: String, error: Throwable) {
        try {
            LOG.error(message, error)
        } catch (noLoader: LinkageError) {
            System.out.println("[nebula] ERROR " + message + ": " + error)
            error.printStackTrace(System.out)
        }
    }

    /** Replaces each `{}` with the next argument, as the old logger did. */
    private fun format(pattern: String?, args: Array<out Any?>?): String {
        if (pattern == null || args == null || args.isEmpty()) {
            return pattern.toString()
        }
        val out = StringBuilder(pattern.length + 32)
        var next = 0
        var index = 0
        while (index < pattern.length) {
            val hole = pattern.indexOf("{}", index)
            if (hole < 0 || next >= args.size) {
                out.append(pattern, index, pattern.length)
                break
            }
            out.append(pattern, index, hole).append(args[next++].toString())
            index = hole + 2
        }
        return out.toString()
    }
}
